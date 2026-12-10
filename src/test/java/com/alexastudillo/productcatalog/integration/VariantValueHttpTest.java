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
class VariantValueHttpTest {
    private static final String A="00000000-0000-0000-0000-000000000001";
    private static final String B="00000000-0000-0000-0000-000000000002";
    @InjectMock MeasurementReferencePort measurement;
    @Inject PgPool pool;
    @BeforeEach void provider() {
        when(measurement.requireActiveUnit(anyString())).thenAnswer(call ->
                Uni.createFrom().item(new MeasurementReferencePort.UnitReference(call.getArgument(0),"COUNT")));
    }

    @Test void allTypesUseVariantScopeAndExactTypedColumns() {
        var item=item("VARIANT_VALUES");
        var text=config(item,"VT_TEXT","TEXT","VARIANT",false,false);
        var integer=config(item,"VT_INTEGER","INTEGER","VARIANT",false,false);
        var decimal=config(item,"VT_DECIMAL","DECIMAL","VARIANT",false,false);
        var bool=config(item,"VT_BOOLEAN","BOOLEAN","VARIANT",false,false);
        var date=config(item,"VT_DATE","DATE","VARIANT",false,false);
        var single=config(item,"VT_SINGLE","SINGLE_SELECT","VARIANT",false,false);
        var multi=config(item,"VT_MULTI","MULTI_SELECT","VARIANT",false,false);
        var itemAttr=config(item,"VT_ITEM","TEXT","ITEM",false,false);
        var variant=variant(item,"VT-SKU","[]");var route="/api/v1/variant-attribute-values/set/"+item+"/"+variant;
        var singleOption=option(A,single,"ONE");var one=option(A,multi,"ONE");var two=option(A,multi,"TWO");
        set(route,text,"TEXT","\"compatible\"").then().statusCode(200);
        set(route,integer,"INTEGER","0").then().statusCode(200).body("data.value.value",equalTo(0));
        set(route,decimal,"DECIMAL","-1234567890123456.12345678").then().statusCode(200).body(containsString("-1234567890123456.12345678"));
        set(route,bool,"BOOLEAN","false").then().statusCode(200).body("data.value.value",equalTo(false));
        set(route,date,"DATE","\"2026-03-01\"").then().statusCode(200);
        set(route,single,"SINGLE_SELECT",quote(singleOption)).then().statusCode(200);
        set(route,multi,"MULTI_SELECT",ids(one,two)).then().statusCode(200).body("data.value.value",containsInAnyOrder(one,two));
        set(route,itemAttr,"TEXT","\"wrong scope\"").then().statusCode(409);
        set("/api/v1/item-attribute-values/set/"+item,itemAttr,"TEXT","\"item only\"").then().statusCode(200);
        request(A).get("/api/v1/variant-attribute-values/list?itemId="+item+"&variantId="+variant).then().statusCode(200).body("data",hasSize(7));
        request(A).get("/api/v1/item-attribute-values/list?itemId="+item).then().statusCode(200).body("data",hasSize(1));
        assertEquals(0L,pool.preparedQuery("select count(*) as count from catalog_variant_attribute_values where variant_id=$1 and attribute_id=$2")
                .execute(Tuple.of(UUID.fromString(variant),UUID.fromString(multi))).await().atMost(Duration.ofSeconds(5)).iterator().next().getLong("count"));
        request(B).get("/api/v1/variant-attribute-values/list?itemId="+item+"&variantId="+variant).then().statusCode(404);
        var other=item("OTHER_VARIANT_ITEM");
        request(A).get("/api/v1/variant-attribute-values/list?itemId="+other+"&variantId="+variant).then().statusCode(404);
    }

    @Test void multiSelectionOwnershipAuditAndOptionalClearingAreDeterministic() {
        var item=item("VARIANT_MULTI");var attr=config(item,"VM_MULTI","MULTI_SELECT","VARIANT",false,false);
        var variant=variant(item,"VM-SKU","[]");var route="/api/v1/variant-attribute-values/set/"+item+"/"+variant;
        var one=option(A,attr,"ONE");var two=option(A,attr,"TWO");var three=option(A,attr,"THREE");
        var wrongAttr=attribute(A,"VM_WRONG","MULTI_SELECT");var wrong=option(A,wrongAttr,"WRONG");
        var foreignAttr=attribute(B,"VM_FOREIGN","MULTI_SELECT");var foreign=option(B,foreignAttr,"FOREIGN");
        var first=set(route,attr,"MULTI_SELECT",ids(one,two)).then().statusCode(200).extract().jsonPath();
        var retained=first.getList("data.selections",Map.class).stream().filter(row->row.get("optionId").equals(one)).findFirst().orElseThrow().get("createdAt");
        request(A).post("/api/v1/attribute-options/deactivate/"+attr+"/"+one).then().statusCode(200);
        set(route,attr,"MULTI_SELECT",ids(one,three)).then().statusCode(200)
                .body("data.selections.find { it.optionId == '"+one+"' }.createdAt",equalTo(retained));
        set(route,attr,"MULTI_SELECT",ids(three,one)).then().statusCode(200);
        set(route,attr,"MULTI_SELECT",ids(three,three)).then().statusCode(400);
        set(route,attr,"MULTI_SELECT",ids(three,wrong)).then().statusCode(404);
        set(route,attr,"MULTI_SELECT",ids(three,foreign)).then().statusCode(404);
        request(A).get("/api/v1/variant-attribute-values/list?itemId="+item+"&variantId="+variant).then().statusCode(200).body("data[0].value.value",containsInAnyOrder(one,three));
        assertEquals(2L,events(variant));
        set(route,attr,"MULTI_SELECT","[]").then().statusCode(200).body("data",nullValue());
        request(A).delete("/api/v1/variant-attribute-values/clear/"+item+"/"+variant+"/"+attr).then().statusCode(200);
        assertEquals(3L,events(variant));
        set(route,attr,"MULTI_SELECT",ids(one)).then().statusCode(409);
    }

    @Test void atomicBatchUsesFinalAxisIdentityAndRollsBackDuplicateCombination() {
        var item=item("VARIANT_BATCH");
        var color=config(item,"VB_COLOR","TEXT","VARIANT",true,true);var size=config(item,"VB_SIZE","TEXT","VARIANT",true,true);
        var note=config(item,"VB_NOTE","TEXT","VARIANT",false,false);
        var first=variant(item,"VB-1","["+entry(color,"TEXT",quote("red"))+","+entry(size,"TEXT",quote("small"))+"]");
        variant(item,"VB-2","["+entry(color,"TEXT",quote("blue"))+","+entry(size,"TEXT",quote("small"))+"]");
        var route="/api/v1/variant-attribute-values/set/"+item+"/"+first;var previousHash=hash(first);
        set(route,color,"TEXT",quote("blue")).then().statusCode(409);
        assertEquals(previousHash,hash(first));
        request(A).body(batch(entry(color,"TEXT",quote("blue")),entry(size,"TEXT",quote("large"))))
                .put("/api/v1/variant-attribute-values/batch-update/"+item+"/"+first).then().log().ifValidationFails().statusCode(200).body("data",hasSize(2));
        var finalHash=hash(first);assertNotEquals(previousHash,finalHash);
        request(A).body(batch(entry(size,"TEXT",quote("small")),entry(note,"TEXT",quote("must rollback"))))
                .put("/api/v1/variant-attribute-values/batch-update/"+item+"/"+first).then().statusCode(409);
        assertEquals(finalHash,hash(first));
        request(A).get("/api/v1/variant-attribute-values/list?itemId="+item+"&variantId="+first).then().statusCode(200).body("data",hasSize(2));
        assertEquals(1L,events(first));
        request(A).body(batch(entry(note,"TEXT",quote("description")))).put("/api/v1/variant-attribute-values/batch-update/"+item+"/"+first).then().statusCode(200);
        assertEquals(finalHash,hash(first));
        request(A).body(batch(entry(note,"TEXT",quote("description")))).put("/api/v1/variant-attribute-values/batch-update/"+item+"/"+first).then().statusCode(200);
        assertEquals(2L,events(first));
        request(A).delete("/api/v1/variant-attribute-values/clear/"+item+"/"+first+"/"+color).then().statusCode(409);
        request(A).body(batch("{\"attributeId\":\""+size+"\",\"value\":null}")).put("/api/v1/variant-attribute-values/batch-update/"+item+"/"+first).then().statusCode(409);
        request(A).body(batch(entry(note,"TEXT",quote("a")),entry(note,"TEXT",quote("b")))).put("/api/v1/variant-attribute-values/batch-update/"+item+"/"+first).then().statusCode(400);
        request(A).body(batch("{\"attributeId\":\""+note+"\"}")).put("/api/v1/variant-attribute-values/batch-update/"+item+"/"+first).then().statusCode(400);
        setVariantStatus(first,"ACTIVE");
        set(route,color,"TEXT",quote("green")).then().statusCode(409);
        set(route,color,"TEXT",quote("blue")).then().statusCode(200);
        set(route,note,"TEXT",quote("new description")).then().statusCode(200);
        assertEquals(finalHash,hash(first));
    }

    @Test void requiredAndArchivedGuardsAndNumericValidationApplyToVariants() {
        var item=item("VARIANT_REQUIRED");var required=config(item,"VR_REQUIRED","INTEGER","VARIANT",true,false);
        var optional=config(item,"VR_OPTIONAL","DECIMAL","VARIANT",false,false);
        var variant=variant(item,"VR-SKU","[]");var route="/api/v1/variant-attribute-values/set/"+item+"/"+variant;
        set(route,required,"INTEGER","0").then().statusCode(200);
        request(A).delete("/api/v1/variant-attribute-values/clear/"+item+"/"+variant+"/"+required).then().statusCode(200);
        set(route,required,"INTEGER","0").then().statusCode(200);
        set(route,optional,"DECIMAL","1.000000001").then().statusCode(400);
        set(route,optional,"DECIMAL","0.125").then().statusCode(200);
        setVariantStatus(variant,"ACTIVE");
        request(A).delete("/api/v1/variant-attribute-values/clear/"+item+"/"+variant+"/"+required).then().statusCode(409);
        request(A).body(batch("{\"attributeId\":\""+optional+"\",\"value\":null}")).put("/api/v1/variant-attribute-values/batch-update/"+item+"/"+variant).then().statusCode(200);
        setVariantStatus(variant,"ARCHIVED");
        set(route,required,"INTEGER","1").then().statusCode(409);
    }

    private String item(String code) { return request(A).body(Map.of("code",code,"name",code,"itemType","PHYSICAL_PRODUCT"))
            .post("/api/v1/catalog-items/create").then().statusCode(201).extract().path("data.id"); }
    private String attribute(String company,String code,String type) { return request(company).body(Map.of("code",code,"name",code,"dataType",type))
            .post("/api/v1/attribute-definitions/create").then().statusCode(201).extract().path("data.id"); }
    private String config(String item,String code,String type,String scope,boolean required,boolean axis) {
        var id=attribute(A,code,type);
        request(A).body(Map.of("scope",scope,"isRequired",required,"isVariantAxis",axis)).put("/api/v1/item-attribute-configurations/set/"+item+"/"+id)
                .then().statusCode(200);return id;
    }
    private String variant(String item,String sku,String axes) { return request(A).body("{\"itemId\":\""+item+"\",\"sku\":\""+sku+"\",\"unitOfMeasureCode\":\"EA\",\"axisValues\":"+axes+"}")
            .post("/api/v1/variants/create").then().statusCode(201).extract().path("data.id"); }
    private String option(String company,String attr,String code) { return request(company).body(Map.of("attributeId",attr,"code",code,"label",code)).post("/api/v1/attribute-options/create")
            .then().statusCode(201).extract().path("data.id"); }
    private io.restassured.response.Response set(String route,String attr,String type,String value) {
        return request(A).body("{\"type\":\"%s\",\"value\":%s}".formatted(type,value)).put(route+"/"+attr);
    }
    private String entry(String attr,String type,String value) {
        return "{\"attributeId\":\"%s\",\"value\":{\"type\":\"%s\",\"value\":%s}}".formatted(attr,type,value);
    }
    private String batch(String... entries) { return "{\"values\":["+String.join(",",entries)+"]}"; }
    private String quote(String value) { return "\""+value+"\""; }
    private String ids(String... values) { return "["+String.join(",",Arrays.stream(values).map(this::quote).toList())+"]"; }
    private String hash(String id) { return pool.preparedQuery("select combination_key from catalog_item_variants where id=$1")
            .execute(Tuple.of(UUID.fromString(id))).await().atMost(Duration.ofSeconds(5)).iterator().next().getString("combination_key"); }
    private long events(String id) { return pool.preparedQuery("select count(*) as count from outbox_events where aggregate_id=$1 and event_type='catalog.variant.attribute-values-changed.v1'")
            .execute(Tuple.of(UUID.fromString(id))).await().atMost(Duration.ofSeconds(5)).iterator().next().getLong("count"); }
    private void setVariantStatus(String id,String status) { pool.preparedQuery("update catalog_item_variants set status=cast($1 as catalog_status) where id=$2")
            .execute(Tuple.of(status,UUID.fromString(id))).await().atMost(Duration.ofSeconds(5)); }
    private RequestSpecification request(String company) { return given().header("Company-Id",company).header("Authorized-Company-Ids",company)
            .header("User-Id","variant-value-operator").header("Process-Id","00000000-0000-0000-0000-000000000003").contentType("application/json"); }
}
