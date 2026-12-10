package com.alexastudillo.productcatalog.integration;

import io.quarkus.test.junit.*;
import io.quarkus.test.common.QuarkusTestResource;
import io.restassured.specification.RequestSpecification;
import io.vertx.mutiny.pgclient.PgPool;
import io.vertx.mutiny.sqlclient.Tuple;
import jakarta.inject.Inject;
import org.junit.jupiter.api.*;
import java.math.BigDecimal;
import java.time.Duration;
import java.util.*;
import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;

@Tag("integration")
@QuarkusTest
@TestProfile(StoredOnlyOutboxTest.Profile.class)
@QuarkusTestResource(value=DatabaseOnlyInfrastructure.class,restrictToAnnotatedClass=true)
class ItemValueHttpTest {
    private static final String A="00000000-0000-0000-0000-000000000001";
    private static final String B="00000000-0000-0000-0000-000000000002";
    @Inject PgPool pool;

    @Test void allSevenTypedValuesRoundTripExactly() {
        var item=item("TYPED");var route=values(A,item);
        var text=config(item,"V_TEXT","TEXT","ITEM",false);
        var integer=config(item,"V_INTEGER","INTEGER","ITEM",false);
        var decimal=config(item,"V_DECIMAL","DECIMAL","ITEM",false);
        var bool=config(item,"V_BOOLEAN","BOOLEAN","ITEM",false);
        var date=config(item,"V_DATE","DATE","ITEM",false);
        var single=config(item,"V_SINGLE","SINGLE_SELECT","ITEM",false);
        var multi=config(item,"V_MULTI","MULTI_SELECT","ITEM",false);
        var singleOption=option(A,single,"SINGLE");var one=option(A,multi,"ONE");var two=option(A,multi,"TWO");
        set(route,text,"TEXT","\"Cotton\"").then().statusCode(200).body("data.value.value",equalTo("Cotton"));
        set(route,integer,"INTEGER","0").then().statusCode(200).body("data.value.value",equalTo(0));
        set(route,bool,"BOOLEAN","false").then().statusCode(200).body("data.value.value",equalTo(false));
        set(route,date,"DATE","\"2026-02-28\"").then().statusCode(200).body("data.value.value",equalTo("2026-02-28"));
        set(route,single,"SINGLE_SELECT","\""+singleOption+"\"").then().statusCode(200).body("data.value.value",equalTo(singleOption));
        set(route,multi,"MULTI_SELECT",jsonIds(one,two)).then().statusCode(200).body("data.value.value",containsInAnyOrder(one,two));
        set(route,decimal,"DECIMAL","1234567890123456.12345678").then().statusCode(200).body(containsString("1234567890123456.12345678"));
        var stored=pool.preparedQuery("select decimal_value from catalog_item_attribute_values where company_id=$1 and catalog_item_id=$2 and attribute_id=$3")
                .execute(Tuple.of(UUID.fromString(A),UUID.fromString(item),UUID.fromString(decimal))).await().atMost(Duration.ofSeconds(5)).iterator().next();
        assertEquals(new BigDecimal("1234567890123456.12345678"),stored.getBigDecimal("decimal_value"));
        request(A).get(route).then().statusCode(200).body("data",hasSize(7));
        request(B).get(values(B,item)).then().statusCode(404);
        var negative=set(route,decimal,"DECIMAL","-0.12345678").then().statusCode(200).extract().jsonPath();
        var stamp=negative.getString("data.audit.updatedAt");
        set(route,decimal,"DECIMAL","-0.123456780").then().statusCode(200).body("data.audit.updatedAt",equalTo(stamp));
        assertEquals(8,eventCount(item));
    }

    @Test void validatesExactTypesBoundsAndScope() {
        var item=item("VALUE_GUARDS");var route=values(A,item);
        var integer=config(item,"G_INTEGER","INTEGER","ITEM",false);
        var decimal=config(item,"G_DECIMAL","DECIMAL","ITEM",false);
        var date=config(item,"G_DATE","DATE","ITEM",false);
        var bool=config(item,"G_BOOLEAN","BOOLEAN","ITEM",false);
        var variant=config(item,"G_VARIANT","TEXT","VARIANT",false);
        set(route,integer,"INTEGER","9223372036854775808").then().statusCode(400);
        set(route,integer,"INTEGER","1.5").then().statusCode(400);
        set(route,integer,"INTEGER","\"1\"").then().statusCode(400);
        set(route,integer,"INTEGER","-9223372036854775808").then().statusCode(200);
        set(route,decimal,"DECIMAL","1.000000001").then().statusCode(400);
        set(route,decimal,"DECIMAL","10000000000000000").then().statusCode(400);
        set(route,date,"DATE","\"2026-02-30\"").then().statusCode(400);
        set(route,bool,"BOOLEAN","\"false\"").then().statusCode(400);
        set(route,bool,"BOOLEAN","null").then().statusCode(400);
        set(route,bool,"INTEGER","0").then().statusCode(400);
        set(route,variant,"TEXT","\"wrong scope\"").then().statusCode(409);
        var unconfigured=attribute(A,"G_UNCONFIGURED","TEXT");
        set(route,unconfigured,"TEXT","\"missing config\"").then().statusCode(404);
    }

    @Test void multiSelectionDeltasPreserveAuditAndRollbackInvalidReplacement() {
        var item=item("MULTI_DELTA");var route=values(A,item);
        var attr=config(item,"D_MULTI","MULTI_SELECT","ITEM",false);
        var one=option(A,attr,"ONE");var two=option(A,attr,"TWO");var three=option(A,attr,"THREE");
        var another=attribute(A,"D_OTHER","MULTI_SELECT");var wrong=option(A,another,"WRONG");
        var foreignDef=attribute(B,"D_FOREIGN","MULTI_SELECT");var foreign=option(B,foreignDef,"FOREIGN");
        var first=set(route,attr,"MULTI_SELECT",jsonIds(one,two)).then().statusCode(200).extract().jsonPath();
        var retained=first.getList("data.selections",Map.class).stream().filter(row->row.get("optionId").equals(one)).findFirst().orElseThrow().get("createdAt");
        request(A).post(attributes(A)+"/"+attr+"/options/"+one+"/deactivate").then().statusCode(200);
        set(route,attr,"MULTI_SELECT",jsonIds(one,three)).then().statusCode(200)
                .body("data.value.value",containsInAnyOrder(one,three))
                .body("data.selections.find { it.optionId == '"+one+"' }.createdAt",equalTo(retained));
        set(route,attr,"MULTI_SELECT",jsonIds(three,three)).then().statusCode(400);
        set(route,attr,"MULTI_SELECT",jsonIds(three,wrong)).then().statusCode(404);
        set(route,attr,"MULTI_SELECT",jsonIds(three,foreign)).then().statusCode(404);
        request(A).get(route).then().statusCode(200).body("data[0].value.value",containsInAnyOrder(one,three));
        assertEquals(2,eventCount(item));
        assertEquals(0L,scalarCount(item,attr));
        set(route,attr,"MULTI_SELECT","[]").then().statusCode(200).body("data",nullValue());
        request(A).get(route).then().statusCode(200).body("data",hasSize(0));
        set(route,attr,"MULTI_SELECT",jsonIds(one)).then().statusCode(409);
    }

    @Test void activeRequiredAndArchivedValuesAreProtected() {
        var item=item("ACTIVE_VALUE");var route=values(A,item);
        var attr=config(item,"A_REQUIRED","INTEGER","ITEM",true);
        set(route,attr,"INTEGER","0").then().statusCode(200);
        request(A).delete(route+"/"+attr).then().statusCode(200);
        set(route,attr,"INTEGER","0").then().statusCode(200);
        status(item,"ACTIVE");
        request(A).delete(route+"/"+attr).then().statusCode(409);
        request(A).post(attributes(A)+"/"+attr+"/deactivate").then().statusCode(200);
        request(A).get(route).then().statusCode(200).body("data[0].value.value",equalTo(0));
        set(route,attr,"INTEGER","1").then().statusCode(409);
        set(route,attr,"INTEGER","0").then().statusCode(200);
        status(item,"ARCHIVED");
        set(route,attr,"INTEGER","0").then().statusCode(409);
    }

    @Test void databaseAndApplicationRejectAmbiguousStorage() {
        var item=item("EXCLUSIVITY");var route=values(A,item);
        var attr=config(item,"EX_MULTI","MULTI_SELECT","ITEM",false);var option=option(A,attr,"OPTION");
        set(route,attr,"MULTI_SELECT",jsonIds(option)).then().statusCode(200);
        var args=Tuple.of(UUID.fromString(A),UUID.fromString(item),UUID.fromString(attr));
        var error=assertThrows(RuntimeException.class,()->pool.preparedQuery("""
            insert into catalog_item_attribute_values(company_id,catalog_item_id,attribute_id,text_value,boolean_value,created_at,created_by,updated_at,updated_by)
            values($1,$2,$3,'bad',true,now(),'fixture',now(),'fixture')
            """).execute(args).await().atMost(Duration.ofSeconds(5)));
        assertTrue(hasSqlState(error,"23514"));
        pool.preparedQuery("""
            insert into catalog_item_attribute_values(company_id,catalog_item_id,attribute_id,text_value,created_at,created_by,updated_at,updated_by)
            values($1,$2,$3,'corrupt',now(),'fixture',now(),'fixture')
            """).execute(args).await().atMost(Duration.ofSeconds(5));
        request(A).get(route).then().statusCode(409).body("code",equalTo("ATTRIBUTE_VALUE_STORAGE_CONFLICT"));
        set(route,attr,"MULTI_SELECT",jsonIds(option)).then().statusCode(409);
    }

    private boolean hasSqlState(Throwable error,String state) {
        for(var cause=error;cause!=null;cause=cause.getCause()) {
            if(cause instanceof io.vertx.pgclient.PgException pg && state.equals(pg.getSqlState())) return true;
        }
        return false;
    }
    private long scalarCount(String item,String attr) {
        return pool.preparedQuery("select count(*) as count from catalog_item_attribute_values where catalog_item_id=$1 and attribute_id=$2")
                .execute(Tuple.of(UUID.fromString(item),UUID.fromString(attr))).await().atMost(Duration.ofSeconds(5)).iterator().next().getLong("count");
    }
    private long eventCount(String item) {
        return pool.preparedQuery("select count(*) as count from outbox_events where aggregate_id=$1 and event_type='catalog.item.attribute-values-changed.v1'")
                .execute(Tuple.of(UUID.fromString(item))).await().atMost(Duration.ofSeconds(5)).iterator().next().getLong("count");
    }
    private void status(String item,String status) {
        pool.preparedQuery("update catalog_items set status=cast($1 as catalog_status) where id=$2")
                .execute(Tuple.of(status,UUID.fromString(item))).await().atMost(Duration.ofSeconds(5));
    }
    private io.restassured.response.Response set(String route,String attr,String type,String value) {
        return request(A).body("{\"type\":\"%s\",\"value\":%s}".formatted(type,value)).put(route+"/"+attr);
    }
    private String jsonIds(String... ids) { return "["+String.join(",",Arrays.stream(ids).map(s->"\""+s+"\"").toList())+"]"; }
    private String config(String item,String code,String type,String scope,boolean required) {
        var attr=attribute(A,code,type);
        request(A).body(Map.of("scope",scope,"isRequired",required)).put("/v1/companies/"+A+"/catalog-items/"+item+"/attributes/configurations/"+attr)
                .then().statusCode(200);return attr;
    }
    private String item(String code) {
        return request(A).body(Map.of("code",code,"name",code,"itemType","SERVICE")).post("/v1/companies/"+A+"/catalog-items")
                .then().statusCode(201).extract().path("data.id");
    }
    private String attribute(String company,String code,String type) {
        return request(company).body(Map.of("code",code,"name",code,"dataType",type)).post(attributes(company)).then().statusCode(201).extract().path("data.id");
    }
    private String option(String company,String attr,String code) {
        return request(company).body(Map.of("code",code,"label",code)).post(attributes(company)+"/"+attr+"/options").then().statusCode(201).extract().path("data.id");
    }
    private RequestSpecification request(String company) { return given().header("Authorized-Company-Ids",company)
            .header("User-Id","value-operator").header("Process-Id","00000000-0000-0000-0000-000000000003").contentType("application/json"); }
    private String attributes(String company) { return "/v1/companies/"+company+"/attribute-definitions"; }
    private String values(String company,String item) { return "/v1/companies/"+company+"/catalog-items/"+item+"/attributes/values"; }
}
