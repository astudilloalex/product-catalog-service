package com.alexastudillo.productcatalog.integration;

import com.alexastudillo.productcatalog.application.*;
import io.quarkus.test.InjectMock;
import io.quarkus.test.junit.*;
import io.quarkus.test.common.QuarkusTestResource;
import io.restassured.specification.RequestSpecification;
import io.smallrye.mutiny.Uni;
import io.vertx.mutiny.pgclient.PgPool;
import io.vertx.mutiny.sqlclient.Tuple;
import jakarta.inject.Inject;
import org.junit.jupiter.api.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

@Tag("integration")
@QuarkusTest
@TestProfile(StoredOnlyOutboxTest.Profile.class)
@QuarkusTestResource(value=DatabaseOnlyInfrastructure.class,restrictToAnnotatedClass=true)
class LifecycleHttpTest {
    private static final String A="00000000-0000-0000-0000-000000000001";
    @InjectMock MeasurementReferencePort measurement;
    @Inject PgPool pool;
    @BeforeEach void provider() { when(measurement.requireActiveUnit(anyString())).thenAnswer(call ->
            Uni.createFrom().item(new MeasurementReferencePort.UnitReference(call.getArgument(0),"COUNT"))); }

    @Test void stagedChildrenRequiredValuesAndLastActiveVariantInvariant() {
        var item=item("LIFECYCLE");var path=itemPath(item);
        var itemRequired=config(item,"L_ITEM","BOOLEAN","ITEM");var variantRequired=config(item,"L_VARIANT","INTEGER","VARIANT");
        request().post(path+"/deactivate").then().statusCode(409);
        request().post(path+"/activate").then().statusCode(409).body("code",equalTo("ITEM_REQUIRES_ACTIVE_VARIANT"));
        var first=variant(item,"L-FIRST","EA");
        var firstPath=path+"/variants/"+first;
        request().post(firstPath+"/activate").then().statusCode(409).body("code",equalTo("MISSING_REQUIRED_VARIANT_VALUE"));
        set(firstPath+"/attributes/values/"+variantRequired,"INTEGER","0");
        request().post(firstPath+"/activate").then().statusCode(200).body("data.status",equalTo("ACTIVE")).body("data.effectiveAvailable",equalTo(false));
        request().post(path+"/activate").then().statusCode(409).body("code",equalTo("MISSING_REQUIRED_ITEM_VALUE"));
        set(path+"/attributes/values/"+itemRequired,"BOOLEAN","false");
        request().post(path+"/activate").then().statusCode(200).body("data.status",equalTo("ACTIVE"));
        request().get(firstPath).then().statusCode(200).body("data.effectiveAvailable",equalTo(true));
        request().post(firstPath+"/deactivate").then().statusCode(409).body("code",equalTo("LAST_ACTIVE_VARIANT"));
        request().post(firstPath+"/archive").then().statusCode(409);
        request().delete(path+"/attributes/values/"+itemRequired).then().statusCode(409);
        request().delete(firstPath+"/attributes/values/"+variantRequired).then().statusCode(409);
        var second=variant(item,"L-SECOND","KGM");var secondPath=path+"/variants/"+second;
        set(secondPath+"/attributes/values/"+variantRequired,"INTEGER","1");
        request().post(secondPath+"/activate").then().statusCode(200).body("data.effectiveAvailable",equalTo(true));
        request().post(firstPath+"/deactivate").then().statusCode(200).body("data.effectiveAvailable",equalTo(false));
        request().post(secondPath+"/deactivate").then().statusCode(409);
        request().post(path+"/deactivate").then().statusCode(200).body("data.status",equalTo("INACTIVE"));
        request().get(secondPath).then().statusCode(200).body("data.status",equalTo("ACTIVE")).body("data.effectiveAvailable",equalTo(false));
        request().post(secondPath+"/deactivate").then().statusCode(200);
        request().post(path+"/activate").then().statusCode(409);
        request().post(secondPath+"/activate").then().statusCode(200).body("data.effectiveAvailable",equalTo(false));
        request().post(path+"/activate").then().statusCode(200);
        request().post(path+"/archive").then().statusCode(200).body("data.status",equalTo("ARCHIVED"));
        request().get(secondPath).then().statusCode(200).body("data.status",equalTo("ACTIVE")).body("data.effectiveAvailable",equalTo(false));
        request().post(secondPath+"/deactivate").then().statusCode(409);
        request().post(path+"/activate").then().statusCode(409);
        var stamp=request().get(path).then().statusCode(200).extract().jsonPath().getString("data.updatedAt");
        request().post(path+"/archive").then().statusCode(200).body("data.updatedAt",equalTo(stamp));
        assertEquals(4L,statusEvents(item,"catalog.item.status-changed.v1"));
    }

    @Test void activationRevalidatesUnitsAndIdentityButSameStateRetryDoesNotCallProvider() {
        var item=item("LIFECYCLE_PROVIDER");var path=itemPath(item);var variant=variant(item,"L-PROVIDER","EA");var vp=path+"/variants/"+variant;
        when(measurement.requireActiveUnit(anyString())).thenReturn(Uni.createFrom().failure(new CatalogException(CatalogException.Kind.UNAVAILABLE,"MEASUREMENT_UNAVAILABLE")));
        request().post(vp+"/activate").then().statusCode(503);
        request().get(vp).then().statusCode(200).body("data.status",equalTo("DRAFT"));
        provider();
        request().post(vp+"/activate").then().statusCode(200);
        request().post(path+"/activate").then().statusCode(200);
        when(measurement.requireActiveUnit(anyString())).thenReturn(Uni.createFrom().failure(new CatalogException(CatalogException.Kind.UNAVAILABLE,"MEASUREMENT_UNAVAILABLE")));
        var stamp=request().get(vp).then().statusCode(200).extract().jsonPath().getString("data.updatedAt");
        request().post(vp+"/activate").then().statusCode(200).body("data.updatedAt",equalTo(stamp));
        request().post(path+"/activate").then().statusCode(200);
        assertEquals(1L,statusEvents(variant,"catalog.variant.status-changed.v1"));
        provider();
        var another=item("BAD_IDENTITY");var bad=variant(another,"L-BAD","EA");
        pool.preparedQuery("update catalog_item_variants set combination_key=repeat('f',64) where id=$1")
                .execute(Tuple.of(UUID.fromString(bad))).await().atMost(Duration.ofSeconds(5));
        request().post(itemPath(another)+"/variants/"+bad+"/activate").then().statusCode(409).body("code",equalTo("INVALID_VARIANT_IDENTITY"));
    }

    @Test void activationVersusLastVariantDeactivationCannotCommitInvalidLiveItem() {
        var item=item("LIFECYCLE_RACE");var path=itemPath(item);var variant=variant(item,"L-RACE","EA");var vp=path+"/variants/"+variant;
        request().post(vp+"/activate").then().statusCode(200);
        var activate=CompletableFuture.supplyAsync(()->request().post(path+"/activate").statusCode());
        var deactivate=CompletableFuture.supplyAsync(()->request().post(vp+"/deactivate").statusCode());
        assertEquals(Set.of(200,409),Set.of(activate.join(),deactivate.join()));
        var status=request().get(path).then().statusCode(200).extract().<String>path("data.status");
        if(status.equals("ACTIVE")) request().get(vp).then().statusCode(200).body("data.status",equalTo("ACTIVE"));
    }

    @Test void activationVersusRequiredValueRemovalIsSerialized() {
        var item=item("LIFECYCLE_VALUE_RACE");var path=itemPath(item);var attr=config(item,"L_RACE_REQUIRED","TEXT","ITEM");
        var variant=variant(item,"L-VALUE-RACE","EA");request().post(path+"/variants/"+variant+"/activate").then().statusCode(200);
        var valuePath=path+"/attributes/values/"+attr;set(valuePath,"TEXT","\"required\"");
        var activate=CompletableFuture.supplyAsync(()->request().post(path+"/activate").statusCode());
        var clear=CompletableFuture.supplyAsync(()->request().delete(valuePath).statusCode());
        assertEquals(Set.of(200,409),Set.of(activate.join(),clear.join()));
        var status=request().get(path).then().statusCode(200).extract().<String>path("data.status");
        if(status.equals("ACTIVE")) request().get(path+"/attributes/values").then().statusCode(200).body("data",hasSize(1));
    }

    private String item(String code) { return request().body(Map.of("code",code,"name",code,"itemType","PHYSICAL_PRODUCT"))
            .post("/v1/companies/"+A+"/catalog-items").then().statusCode(201).extract().path("data.id"); }
    private String config(String item,String code,String type,String scope) {
        var attr=request().body(Map.of("code",code,"name",code,"dataType",type)).post("/v1/companies/"+A+"/attribute-definitions")
                .then().statusCode(201).extract().<String>path("data.id");
        request().body(Map.of("scope",scope,"isRequired",true)).put(itemPath(item)+"/attributes/configurations/"+attr).then().statusCode(200);return attr;
    }
    private String variant(String item,String sku,String unit) { return request().body(Map.of("sku",sku,"unitOfMeasureCode",unit))
            .post(itemPath(item)+"/variants").then().statusCode(201).extract().path("data.id"); }
    private void set(String path,String type,String value) { request().body("{\"type\":\"%s\",\"value\":%s}".formatted(type,value))
            .put(path).then().statusCode(200); }
    private long statusEvents(String id,String type) { return pool.preparedQuery("select count(*) as count from outbox_events where aggregate_id=$1 and event_type=$2")
            .execute(Tuple.of(UUID.fromString(id),type)).await().atMost(Duration.ofSeconds(5)).iterator().next().getLong("count"); }
    private String itemPath(String item) { return "/v1/companies/"+A+"/catalog-items/"+item; }
    private RequestSpecification request() { return given().header("Authorized-Company-Ids",A)
            .header("User-Id","lifecycle-operator").header("Process-Id","00000000-0000-0000-0000-000000000003").contentType("application/json"); }
}
