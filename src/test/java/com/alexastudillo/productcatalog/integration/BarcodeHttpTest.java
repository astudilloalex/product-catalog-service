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
import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

@Tag("integration")
@QuarkusTest
@TestProfile(StoredOnlyOutboxTest.Profile.class)
@QuarkusTestResource(value=DatabaseOnlyInfrastructure.class,restrictToAnnotatedClass=true)
class BarcodeHttpTest {
    private static final String A="00000000-0000-0000-0000-000000000001";
    private static final String B="00000000-0000-0000-0000-000000000002";
    @InjectMock MeasurementReferencePort measurement;
    @Inject PgPool pool;
    @BeforeEach void provider() {
        when(measurement.requireActiveUnit(anyString())).thenAnswer(call ->
                Uni.createFrom().item(new MeasurementReferencePort.UnitReference(call.getArgument(0),"COUNT")));
    }
    private record Parent(String company,String item,String variant) {}

    @Test void gtinSizesChecksumsAndCompanyUniqueness() {
        var parent=parent(A,"GTIN");var route=barcodes(parent);
        for(var entry:Map.of("96385074","00000096385074","036000291452","00036000291452","4006381333931","04006381333931","10012345678902","10012345678902").entrySet()) {
            request(A).body(Map.of("barcode",entry.getKey(),"barcodeType","GTIN")).post(route).then().log().ifValidationFails()
                    .statusCode(201).body("data.barcode",equalTo(entry.getValue())).body("data.isActive",equalTo(true));
            request(A).queryParam("barcode",entry.getKey()).queryParam("barcodeType","GTIN").get(lookup(A))
                    .then().statusCode(200).body("data.id",equalTo(parent.variant()));
        }
        request(A).body(Map.of("barcode","00036000291452","barcodeType","GTIN")).post(route).then().statusCode(409);
        request(A).body(Map.of("barcode","00036000291452","barcodeType","INTERNAL")).post(route).then().statusCode(409);
        for(var invalid:List.of("96385075","036000291453","4006381333932","10012345678903","12345")) {
            request(A).body(Map.of("barcode",invalid,"barcodeType","GTIN")).post(route).then().statusCode(400);
        }
        var other=parent(B,"GTIN");create(other,"036000291452","GTIN");
        request(B).queryParam("barcode","036000291452").get(lookup(B)).then().statusCode(200).body("data.id",equalTo(other.variant()));
        request(A).queryParam("barcode","036000291452").get(lookup(B)).then().statusCode(404);
        request(A).get(route).then().statusCode(200).body("data.total",equalTo(4));
    }

    @Test void ambiguityAndInactiveLookupAreExplicit() {
        var gtin=parent(A,"AMBIG_GTIN");var internal=parent(A,"AMBIG_INTERNAL");
        create(gtin,"012345678905","GTIN");
        var id=create(internal,"012345678905","INTERNAL");
        var route=barcodes(internal)+"/"+id;
        request(A).queryParam("barcode","012345678905").get(lookup(A)).then().statusCode(409).body("code",equalTo("AMBIGUOUS_BARCODE"));
        request(A).queryParam("barcode","012345678905").queryParam("barcodeType","GTIN").get(lookup(A))
                .then().statusCode(200).body("data.id",equalTo(gtin.variant()));
        request(A).queryParam("barcode","012345678905").queryParam("barcodeType","INTERNAL").get(lookup(A))
                .then().statusCode(200).body("data.id",equalTo(internal.variant()));
        request(A).body(Map.of("isActive",false)).patch(route).then().statusCode(200).body("data.isActive",equalTo(false));
        request(A).queryParam("barcode","012345678905").get(lookup(A)).then().statusCode(200).body("data.id",equalTo(gtin.variant()));
        request(A).queryParam("barcode","012345678905").queryParam("includeInactive",true).get(lookup(A)).then().statusCode(409);
        request(A).queryParam("barcode","012345678905").queryParam("barcodeType","INTERNAL").get(lookup(A)).then().statusCode(404);
        request(A).queryParam("barcode","012345678905").queryParam("barcodeType","INTERNAL").queryParam("includeInactive",true)
                .get(lookup(A)).then().statusCode(200).body("data.id",equalTo(internal.variant()));
        var stamp=request(A).get(route).then().statusCode(200).extract().jsonPath().getString("data.updatedAt");
        request(A).post(route+"/deactivate").then().statusCode(200).body("data.updatedAt",equalTo(stamp));
        assertEquals(2L,eventCount(id));
        request(A).body(Map.of("barcode","012345678905","barcodeType","INTERNAL")).post(barcodes(internal)).then().statusCode(409);
        request(A).post(route+"/activate").then().statusCode(200);
        request(A).body("{}").patch(route).then().statusCode(200);
        assertEquals(3L,eventCount(id));
    }

    @Test void immutableInternalCodesAndArchivedOwnershipGuards() {
        var parent=parent(A,"INTERNAL");var id=create(parent," Ab-001 ","INTERNAL");var route=barcodes(parent)+"/"+id;
        assertEquals(7,UUID.fromString(id).version());
        request(A).get(route).then().statusCode(200).body("data.barcode",equalTo("Ab-001"));
        request(A).queryParam("barcode","Ab-001").get(lookup(A)).then().statusCode(200).body("data.id",equalTo(parent.variant()));
        request(A).queryParam("barcode","ab-001").get(lookup(A)).then().statusCode(404);
        request(A).queryParam("barcode","Ab-001").queryParam("barcodeType","GTIN").get(lookup(A)).then().statusCode(400);
        request(A).queryParam("sku","INTERNAL-SKU").queryParam("barcode","Ab-001").get(lookup(A)).then().statusCode(400);
        request(A).body(Map.of("barcode","Changed")).patch(route).then().statusCode(400);
        var wrong=parent(A,"WRONG");
        request(A).get(barcodes(wrong)+"/"+id).then().statusCode(404);
        request(A).get("/v1/companies/"+A+"/catalog-items/"+wrong.item()+"/variants/"+parent.variant()+"/barcodes").then().statusCode(404);
        request(A).queryParam("barcodeType","INTERNAL").queryParam("isActive",true).get(barcodes(parent)).then().statusCode(200).body("data.total",equalTo(1));
        request(A).post(variantPath(parent)+"/archive").then().statusCode(200);
        request(A).body(Map.of("barcode","NEW","barcodeType","INTERNAL")).post(barcodes(parent)).then().statusCode(409);
        request(A).post(route+"/deactivate").then().statusCode(409);
        request(A).get(route).then().statusCode(200);
        request(A).queryParam("barcode","Ab-001").get(lookup(A)).then().statusCode(200)
                .body("data.status",equalTo("ARCHIVED")).body("data.effectiveAvailable",equalTo(false));
    }

    private Parent parent(String company,String code) {
        var item=request(company).body(Map.of("code",code,"name",code,"itemType","PHYSICAL_PRODUCT"))
                .post("/v1/companies/"+company+"/catalog-items").then().statusCode(201).extract().<String>path("data.id");
        var variant=request(company).body(Map.of("sku",code+"-SKU","unitOfMeasureCode","EA"))
                .post("/v1/companies/"+company+"/catalog-items/"+item+"/variants").then().statusCode(201).extract().<String>path("data.id");
        return new Parent(company,item,variant);
    }
    private String create(Parent parent,String barcode,String type) { return request(parent.company()).body(Map.of("barcode",barcode,"barcodeType",type))
            .post(barcodes(parent)).then().statusCode(201).extract().path("data.id"); }
    private String variantPath(Parent parent) { return "/v1/companies/"+parent.company()+"/catalog-items/"+parent.item()+"/variants/"+parent.variant(); }
    private String barcodes(Parent parent) { return variantPath(parent)+"/barcodes"; }
    private String lookup(String company) { return "/v1/companies/"+company+"/variants"; }
    private long eventCount(String id) { return pool.preparedQuery("select count(*) as count from outbox_events where aggregate_id=$1")
            .execute(Tuple.of(UUID.fromString(id))).await().atMost(Duration.ofSeconds(5)).iterator().next().getLong("count"); }
    private RequestSpecification request(String company) { return given().header("Authorized-Company-Ids",company)
            .header("User-Id","barcode-operator").header("Process-Id","00000000-0000-0000-0000-000000000003").contentType("application/json"); }
}
