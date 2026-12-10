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
        var item=item("LIFECYCLE");
        var itemRequired=config(item,"L_ITEM","BOOLEAN","ITEM");var variantRequired=config(item,"L_VARIANT","INTEGER","VARIANT");
        request().post("/api/v1/catalog-items/deactivate/"+item).then().statusCode(409);
        request().post("/api/v1/catalog-items/activate/"+item).then().statusCode(409).body("code",equalTo("ITEM_REQUIRES_ACTIVE_VARIANT"));
        var first=variant(item,"L-FIRST","EA");

        request().post("/api/v1/variants/activate/"+item+"/"+first).then().statusCode(409).body("code",equalTo("MISSING_REQUIRED_VARIANT_VALUE"));
        set("/api/v1/variant-attribute-values/set/"+item+"/"+first+"/"+variantRequired,"INTEGER","0");
        request().post("/api/v1/variants/activate/"+item+"/"+first).then().statusCode(200).body("data.status",equalTo("ACTIVE")).body("data.effectiveAvailable",equalTo(false));
        request().post("/api/v1/catalog-items/activate/"+item).then().statusCode(409).body("code",equalTo("MISSING_REQUIRED_ITEM_VALUE"));
        set("/api/v1/item-attribute-values/set/"+item+"/"+itemRequired,"BOOLEAN","false");
        request().post("/api/v1/catalog-items/activate/"+item).then().statusCode(200).body("data.status",equalTo("ACTIVE"));
        request().get("/api/v1/variants/get/"+item+"/"+first).then().statusCode(200).body("data.effectiveAvailable",equalTo(true));
        request().post("/api/v1/variants/deactivate/"+item+"/"+first).then().statusCode(409).body("code",equalTo("LAST_ACTIVE_VARIANT"));
        request().post("/api/v1/variants/archive/"+item+"/"+first).then().statusCode(409);
        request().delete("/api/v1/item-attribute-values/clear/"+item+"/"+itemRequired).then().statusCode(409);
        request().delete("/api/v1/variant-attribute-values/clear/"+item+"/"+first+"/"+variantRequired).then().statusCode(409);
        var second=variant(item,"L-SECOND","KGM");
        set("/api/v1/variant-attribute-values/set/"+item+"/"+second+"/"+variantRequired,"INTEGER","1");
        request().post("/api/v1/variants/activate/"+item+"/"+second).then().statusCode(200).body("data.effectiveAvailable",equalTo(true));
        request().post("/api/v1/variants/deactivate/"+item+"/"+first).then().statusCode(200).body("data.effectiveAvailable",equalTo(false));
        request().post("/api/v1/variants/deactivate/"+item+"/"+second).then().statusCode(409);
        request().post("/api/v1/catalog-items/deactivate/"+item).then().statusCode(200).body("data.status",equalTo("INACTIVE"));
        request().get("/api/v1/variants/get/"+item+"/"+second).then().statusCode(200).body("data.status",equalTo("ACTIVE")).body("data.effectiveAvailable",equalTo(false));
        request().post("/api/v1/variants/deactivate/"+item+"/"+second).then().statusCode(200);
        request().post("/api/v1/catalog-items/activate/"+item).then().statusCode(409);
        request().post("/api/v1/variants/activate/"+item+"/"+second).then().statusCode(200).body("data.effectiveAvailable",equalTo(false));
        request().post("/api/v1/catalog-items/activate/"+item).then().statusCode(200);
        request().post("/api/v1/catalog-items/archive/"+item).then().statusCode(200).body("data.status",equalTo("ARCHIVED"));
        request().get("/api/v1/variants/get/"+item+"/"+second).then().statusCode(200).body("data.status",equalTo("ACTIVE")).body("data.effectiveAvailable",equalTo(false));
        request().post("/api/v1/variants/deactivate/"+item+"/"+second).then().statusCode(409);
        request().post("/api/v1/catalog-items/activate/"+item).then().statusCode(409);
        var stamp=request().get("/api/v1/catalog-items/get/"+item).then().statusCode(200).extract().jsonPath().getString("data.updatedAt");
        request().post("/api/v1/catalog-items/archive/"+item).then().statusCode(200).body("data.updatedAt",equalTo(stamp));
        assertEquals(4L,statusEvents(item,"catalog.item.status-changed.v1"));
    }

    @Test void activationRevalidatesUnitsAndIdentityButSameStateRetryDoesNotCallProvider() {
        var item=item("LIFECYCLE_PROVIDER");var variant=variant(item,"L-PROVIDER","EA");
        when(measurement.requireActiveUnit(anyString())).thenReturn(Uni.createFrom().failure(new CatalogException(CatalogException.Kind.UNAVAILABLE,"MEASUREMENT_UNAVAILABLE")));
        request().post("/api/v1/variants/activate/"+item+"/"+variant).then().statusCode(503);
        request().get("/api/v1/variants/get/"+item+"/"+variant).then().statusCode(200).body("data.status",equalTo("DRAFT"));
        provider();
        request().post("/api/v1/variants/activate/"+item+"/"+variant).then().statusCode(200);
        request().post("/api/v1/catalog-items/activate/"+item).then().statusCode(200);
        when(measurement.requireActiveUnit(anyString())).thenReturn(Uni.createFrom().failure(new CatalogException(CatalogException.Kind.UNAVAILABLE,"MEASUREMENT_UNAVAILABLE")));
        var stamp=request().get("/api/v1/variants/get/"+item+"/"+variant).then().statusCode(200).extract().jsonPath().getString("data.updatedAt");
        request().post("/api/v1/variants/activate/"+item+"/"+variant).then().statusCode(200).body("data.updatedAt",equalTo(stamp));
        request().post("/api/v1/catalog-items/activate/"+item).then().statusCode(200);
        assertEquals(1L,statusEvents(variant,"catalog.variant.status-changed.v1"));
        provider();
        var another=item("BAD_IDENTITY");var bad=variant(another,"L-BAD","EA");
        pool.preparedQuery("update catalog_item_variants set combination_key=repeat('f',64) where id=$1")
                .execute(Tuple.of(UUID.fromString(bad))).await().atMost(Duration.ofSeconds(5));
        request().post("/api/v1/variants/activate/"+another+"/"+bad).then().statusCode(409).body("code",equalTo("INVALID_VARIANT_IDENTITY"));
    }

    @Test void activationVersusLastVariantDeactivationCannotCommitInvalidLiveItem() {
        var item=item("LIFECYCLE_RACE");var variant=variant(item,"L-RACE","EA");
        request().post("/api/v1/variants/activate/"+item+"/"+variant).then().statusCode(200);
        var activate=CompletableFuture.supplyAsync(()->request().post("/api/v1/catalog-items/activate/"+item).statusCode());
        var deactivate=CompletableFuture.supplyAsync(()->request().post("/api/v1/variants/deactivate/"+item+"/"+variant).statusCode());
        assertEquals(Set.of(200,409),Set.of(activate.join(),deactivate.join()));
        var status=request().get("/api/v1/catalog-items/get/"+item).then().statusCode(200).extract().<String>path("data.status");
        if(status.equals("ACTIVE")) request().get("/api/v1/variants/get/"+item+"/"+variant).then().statusCode(200).body("data.status",equalTo("ACTIVE"));
    }

    @Test void activationVersusRequiredValueRemovalIsSerialized() {
        var item=item("LIFECYCLE_VALUE_RACE");var attr=config(item,"L_RACE_REQUIRED","TEXT","ITEM");
        var variant=variant(item,"L-VALUE-RACE","EA");request().post("/api/v1/variants/activate/"+item+"/"+variant).then().statusCode(200);
        set("/api/v1/item-attribute-values/set/"+item+"/"+attr,"TEXT","\"required\"");
        var activate=CompletableFuture.supplyAsync(()->request().post("/api/v1/catalog-items/activate/"+item).statusCode());
        var clear=CompletableFuture.supplyAsync(()->request().delete("/api/v1/item-attribute-values/clear/"+item+"/"+attr).statusCode());
        assertEquals(Set.of(200,409),Set.of(activate.join(),clear.join()));
        var status=request().get("/api/v1/catalog-items/get/"+item).then().statusCode(200).extract().<String>path("data.status");
        if(status.equals("ACTIVE")) request().get("/api/v1/item-attribute-values/list?itemId="+item).then().statusCode(200).body("data",hasSize(1));
    }

    private String item(String code) { return request().body(Map.of("code",code,"name",code,"itemType","PHYSICAL_PRODUCT"))
            .post("/api/v1/catalog-items/create").then().statusCode(201).extract().path("data.id"); }
    private String config(String item,String code,String type,String scope) {
        var attr=request().body(Map.of("code",code,"name",code,"dataType",type)).post("/api/v1/attribute-definitions/create")
                .then().statusCode(201).extract().<String>path("data.id");
        request().body(Map.of("scope",scope,"isRequired",true)).put("/api/v1/item-attribute-configurations/set/"+item+"/"+attr).then().statusCode(200);return attr;
    }
    private String variant(String item,String sku,String unit) { return request().body(Map.of("itemId",item,"sku",sku,"unitOfMeasureCode",unit))
            .post("/api/v1/variants/create").then().statusCode(201).extract().path("data.id"); }
    private void set(String path,String type,String value) { request().body("{\"type\":\"%s\",\"value\":%s}".formatted(type,value))
            .put(path).then().statusCode(200); }
    private long statusEvents(String id,String type) { return pool.preparedQuery("select count(*) as count from outbox_events where aggregate_id=$1 and event_type=$2")
            .execute(Tuple.of(UUID.fromString(id),type)).await().atMost(Duration.ofSeconds(5)).iterator().next().getLong("count"); }
    private RequestSpecification request() { return given().header("Company-Id",A).header("Authorized-Company-Ids",A)
            .header("User-Id","lifecycle-operator").header("Process-Id","00000000-0000-0000-0000-000000000003").contentType("application/json"); }
}
