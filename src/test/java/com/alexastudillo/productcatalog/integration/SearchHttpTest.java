package com.alexastudillo.productcatalog.integration;

import com.alexastudillo.productcatalog.application.*;
import io.quarkus.test.InjectMock;
import io.quarkus.test.junit.*;
import io.quarkus.test.common.QuarkusTestResource;
import io.restassured.specification.RequestSpecification;
import io.smallrye.mutiny.Uni;
import org.junit.jupiter.api.*;
import java.util.*;
import java.math.BigDecimal;
import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

@Tag("integration")
@QuarkusTest
@TestProfile(StoredOnlyOutboxTest.Profile.class)
@QuarkusTestResource(value=DatabaseOnlyInfrastructure.class,restrictToAnnotatedClass=true)
class SearchHttpTest {
    private static final String A="00000000-0000-0000-0000-000000000001";
    private static final String B="00000000-0000-0000-0000-000000000002";
    private static final String C="00000000-0000-0000-0000-000000000003";
    @InjectMock MeasurementReferencePort measurement;
    @BeforeEach void provider() { when(measurement.requireActiveUnit(anyString())).thenAnswer(call ->
            Uni.createFrom().item(new MeasurementReferencePort.UnitReference(call.getArgument(0),"COUNT"))); }

    @Test void headerScopeAndSelectedCompanyAreEnforcedAndPaginationStable() {
        var one=item(A,"MULTI-A","Search Multi Same");var two=item(B,"MULTI-B","Search Multi Same");
        item(C,"MULTI-C","Search Multi Same");
        var filters=Map.<String,Object>of("name","Search Multi Same");
        var response=search(A+","+B,null,filters,0,1).then().log().ifValidationFails()
                .statusCode(200).body("data.total",equalTo(2)).extract().jsonPath();
        var first=response.getString("data.items[0].id");
        search(A+","+B,null,filters,0,1).then().statusCode(200).body("data.items[0].id",equalTo(first));
        var second=search(A+","+B,null,filters,1,1).then().statusCode(200)
                .extract().<String>path("data.items[0].id");
        assertEquals(Set.of(one,two),Set.of(first,second));
        search(A+","+B,A,filters,0,20).then().statusCode(200).body("data.items.id",contains(one));
        search(A+","+B,B,filters,0,20).then().statusCode(200).body("data.items.id",contains(two));
        search(A,B,Map.of(),0,20).then().statusCode(404);
        search(A+","+B,C,Map.of(),0,20).then().statusCode(404);
        search(A,Map.of("code","MULTI-B"),0,20).then().statusCode(200).body("data.total",equalTo(0));
        scoped(A+","+B).body(Map.of("companyIds",List.of(C))).post("/api/v1/catalog-items/search").then().statusCode(400);
        scoped(A+","+B).queryParam("companyId",C).body(Map.of()).post("/api/v1/catalog-items/search").then().statusCode(400);
    }

    @Test void manyToManyFiltersAndGroupsCountDistinctItemsPerCompany() {
        var one=item(A,"GROUP-1","Group Fixture One");var two=item(A,"GROUP-2","Group Fixture Two");var none=item(A,"GROUP-3","Group Fixture None");
        var foreign=item(B,"GROUP-4","Group Fixture Foreign");
        var x=master(A,"brands","X","Same Brand");var y=master(A,"brands","Y","Second Brand");
        var bx=master(B,"brands","X","Same Brand");
        var c1=master(A,"categories","C1","Category One");var c2=master(A,"categories","C2","Category Two");
        link(A,one,"brands",List.of(x,y));link(A,two,"brands",List.of(x));link(B,foreign,"brands",List.of(bx));
        link(A,one,"categories",List.of(c1,c2));link(A,two,"categories",List.of(c1));
        var filters=Map.of("name","Group Fixture","brandIds",List.of(x,y),"brandMatch","ANY");
        search(A,filters,0,20).then().statusCode(200).body("data.items.id",containsInAnyOrder(one,two));
        search(A,Map.of("name","Group Fixture","brandIds",List.of(x,y),"brandMatch","ALL"),0,20)
                .then().statusCode(200).body("data.items.id",contains(one)).body("data.items[0].brandIds",containsInAnyOrder(x,y));
        request(A).queryParam("categoryId",List.of(c1,c2)).queryParam("categoryMatch","ALL").get("/api/v1/catalog-items/list").then().statusCode(200)
                .body("data.items.id",contains(one));
        request(A).queryParam("categoryId",c1).queryParam("brandId",y).get("/api/v1/catalog-items/list").then().statusCode(200).body("data.items.id",contains(one));
        var groups=request(A).queryParam("name","Group Fixture").queryParam("groupBy","BRAND").get("/api/v1/catalog-items/group")
                .then().statusCode(200).body("data.distinctItemTotal",equalTo(3)).body("data.totalGroups",equalTo(3)).extract().jsonPath();
        assertEquals(1,groups.getInt("data.groups.find { it.groupId == null }.itemCount"));
        assertEquals(2,groups.getInt("data.groups.find { it.groupId == '"+x+"' }.itemCount"));
        assertEquals(1,groups.getInt("data.groups.find { it.groupId == '"+y+"' }.itemCount"));
        scoped(A+","+B).body(Map.of("filters",Map.of("name","Group Fixture"),"groupBy","BRAND"))
                .post("/api/v1/catalog-items/group").then().statusCode(200).body("data.distinctItemTotal",equalTo(4)).body("data.totalGroups",equalTo(4))
                .body("data.groups.find { it.companyId == '"+B+"' }.groupId",equalTo(bx));
        scoped(A+","+B).header("Company-Id",B).body(Map.of("filters",Map.of("name","Group Fixture"),"groupBy","BRAND"))
                .post("/api/v1/catalog-items/group").then().statusCode(200).body("data.distinctItemTotal",equalTo(1))
                .body("data.groups.companyId",contains(B));
        scoped(A+","+B).queryParam("groupBy","BRAND").get("/api/v1/catalog-items/group").then().statusCode(400);
        request(A).queryParam("name","Group Fixture").queryParam("groupBy","CATEGORY").get("/api/v1/catalog-items/group")
                .then().statusCode(200).body("data.distinctItemTotal",equalTo(3)).body("data.totalGroups",equalTo(3));
    }

    @Test void typedFiltersCorrelateToSameVariantAndIntegrateAvailabilityBarcodeAndMedia() {
        var item=item(A,"SEARCH-TYPED","Typed Fixture");
        var material=config(item,"S-MATERIAL","TEXT","ITEM");var color=config(item,"S-COLOR","TEXT","VARIANT");
        var size=config(item,"S-SIZE","INTEGER","VARIANT");var weight=config(item,"S-WEIGHT","DECIMAL","VARIANT");
        var options=config(item,"S-OPTIONS","MULTI_SELECT","VARIANT");
        var bool=config(item,"S-BOOL","BOOLEAN","ITEM");var date=config(item,"S-DATE","DATE","ITEM");
        var single=config(item,"S-SINGLE","SINGLE_SELECT","ITEM");var selected=option(single,"SELECTED");
        var one=option(options,"ONE");var two=option(options,"TWO");
        var v1=variant(item,"S-RED","EA");var v2=variant(item,"S-BLUE","KGM");
        value("/api/v1/item-attribute-values/set/"+item+"/"+material,"TEXT","cotton");
        value("/api/v1/item-attribute-values/set/"+item+"/"+bool,"BOOLEAN",false);
        value("/api/v1/item-attribute-values/set/"+item+"/"+date,"DATE","2026-01-01");
        value("/api/v1/item-attribute-values/set/"+item+"/"+single,"SINGLE_SELECT",selected);
        value("/api/v1/variant-attribute-values/set/"+item+"/"+v1+"/"+color,"TEXT","red");
        value("/api/v1/variant-attribute-values/set/"+item+"/"+v1+"/"+size,"INTEGER",1);
        value("/api/v1/variant-attribute-values/set/"+item+"/"+v1+"/"+weight,"DECIMAL",new BigDecimal("0.75"));
        value("/api/v1/variant-attribute-values/set/"+item+"/"+v1+"/"+options,"MULTI_SELECT",List.of(one,two));
        value("/api/v1/variant-attribute-values/set/"+item+"/"+v2+"/"+color,"TEXT","blue");
        value("/api/v1/variant-attribute-values/set/"+item+"/"+v2+"/"+size,"INTEGER",2);
        request(A).body(Map.of("itemId",item,"variantId",v1,"barcode","036000291452","barcodeType","GTIN")).post("/api/v1/variant-barcodes/create").then().statusCode(201);
        request(A).body(Map.of("itemId",item,"mediaReference","opaque:search-cover")).post("/api/v1/item-media/create").then().statusCode(201);
        var red=eq(color,"VARIANT","TEXT","red");var small=eq(size,"VARIANT","INTEGER",1);var large=eq(size,"VARIANT","INTEGER",2);
        search(A,Map.of("attributeFilters",List.of(red,large)),0,20).then().statusCode(200).body("data.total",equalTo(0));
        search(A,Map.of("attributeFilters",List.of(red,small)),0,20).then().statusCode(200).body("data.items.id",contains(item));
        search(A,Map.of("variantSku","S-BLUE","attributeFilters",List.of(red)),0,20).then().statusCode(200).body("data.total",equalTo(0));
        search(A,Map.of("barcode","036000291452","barcodeType","GTIN","attributeFilters",List.of(large)),0,20)
                .then().statusCode(200).body("data.total",equalTo(0));
        var range=Map.of("attributeId",weight,"scope","VARIANT","operator","RANGE","rangeType","DECIMAL","minimum",new BigDecimal("0.5"),"maximum",new BigDecimal("1.0"));
        var all=Map.of("attributeId",options,"scope","VARIANT","operator","ALL","value",Map.of("type","MULTI_SELECT","value",List.of(one,two)));
        search(A,Map.of("attributeFilters",List.of(eq(material,"ITEM","TEXT","cotton"),range,all)),0,20)
                .then().statusCode(200).body("data.items.id",contains(item)).body("data.items[0].mediaReference",equalTo("opaque:search-cover"));
        var integerRange=Map.of("attributeId",size,"scope","VARIANT","operator","RANGE","rangeType","INTEGER","minimum",0,"maximum",1);
        var any=Map.of("attributeId",options,"scope","VARIANT","operator","ANY","value",Map.of("type","MULTI_SELECT","value",List.of(one,new UUID(0,99).toString())));
        search(A,Map.of("attributeFilters",List.of(eq(bool,"ITEM","BOOLEAN",false),eq(date,"ITEM","DATE","2026-01-01"),
                eq(single,"ITEM","SINGLE_SELECT",selected),integerRange,any)),0,20).then().statusCode(200).body("data.items.id",contains(item));
        request(A).queryParam("attributeFilter","{\"attributeId\":\""+material+"\",\"scope\":\"ITEM\",\"operator\":\"EQ\",\"value\":{\"type\":\"TEXT\",\"value\":\"cotton\"}}")
                .get("/api/v1/catalog-items/list").then().statusCode(200).body("data.items.id",contains(item));
        request(A).post("/api/v1/variants/activate/"+item+"/"+v1).then().statusCode(200);request(A).post("/api/v1/catalog-items/activate/"+item).then().statusCode(200);
        search(A,Map.of("available",true,"attributeFilters",List.of(red)),0,20).then().statusCode(200)
                .body("data.items[0].effectiveAvailable",equalTo(true));
        search(A,Map.of("available",true,"attributeFilters",List.of(eq(color,"VARIANT","TEXT","blue"))),0,20)
                .then().statusCode(200).body("data.total",equalTo(0));
        search(A,Map.of("available",false,"variantSku","S-BLUE"),0,20).then().statusCode(200).body("data.items[0].effectiveAvailable",equalTo(false));
    }

    @Test void malformedOversizedAndLiteralTextFiltersAreSafe() {
        var item=item(A,"LITERAL","O'Reilly %_ literal");
        request(A).queryParam("name","O'Reilly %_").get("/api/v1/catalog-items/list").then().statusCode(200).body("data.items.id",contains(item));
        search(A+","+A,null,Map.of(),0,20).then().statusCode(400);
        search(String.join(",",java.util.stream.IntStream.range(0,101).mapToObj(i->new UUID(0,i).toString()).toList()),null,Map.of(),0,20).then().statusCode(400);
        search(A,Map.of(),101,100).then().statusCode(400);
        search(A,Map.of("brandIds",java.util.stream.IntStream.range(0,51).mapToObj(i->new UUID(0,i).toString()).toList()),0,20)
                .then().statusCode(400);
        request(A).queryParam("attributeFilter","not-json").get("/api/v1/catalog-items/list").then().statusCode(400);
        var id=new UUID(0,99).toString();
        search(A,Map.of("attributeFilters",List.of(Map.of("attributeId",id,"scope","ITEM","operator","RANGE","rangeType","INTEGER","minimum",10,"maximum",1))),0,20)
                .then().statusCode(400);
        search(A,Map.of("attributeFilters",List.of(eq(id,"ITEM","TEXT","unknown"))),0,20).then().statusCode(200).body("data.total",equalTo(0));
        search(A,Map.of("attributeFilters",Collections.nCopies(11,eq(id,"ITEM","TEXT","unknown"))),0,20).then().statusCode(400);
        scoped(A).body(Map.of("companyIds",List.of(),"groupBy","CATEGORY")).post("/api/v1/catalog-items/group")
                .then().statusCode(400);
        scoped("").body(Map.of("groupBy","CATEGORY")).post("/api/v1/catalog-items/group").then().statusCode(400);
    }

    private Map<String,Object> eq(String attr,String scope,String type,Object value) {
        return Map.of("attributeId",attr,"scope",scope,"operator","EQ","value",Map.of("type",type,"value",value));
    }
    private io.restassured.response.Response search(String company,Map<String,Object> filters,int page,int limit) {
        return search(company,company,filters,page,limit);
    }
    private io.restassured.response.Response search(String scope,String selected,Map<String,Object> filters,int page,int limit) {
        var query=scoped(scope);
        if(selected!=null) query.header("Company-Id",selected);
        return query.body(Map.of("filters",filters,"page",page,"limit",limit)).post("/api/v1/catalog-items/search");
    }
    private String item(String company,String code,String name) { return request(company).body(Map.of("code",code,"name",name,"itemType","PHYSICAL_PRODUCT"))
            .post("/api/v1/catalog-items/create").then().statusCode(201).extract().path("data.id"); }
    private String master(String company,String kind,String code,String name) { return request(company).body(Map.of("code",code,"name",name))
            .post("/api/v1/"+kind+"/create").then().statusCode(201).extract().path("data.id"); }
    private void link(String company,String item,String kind,List<String> ids) { request(company).body(Map.of(kind.equals("brands")?"brandIds":"categoryIds",ids))
            .put("/api/v1/item-"+kind+"/replace/"+item).then().statusCode(200); }
    private String config(String item,String code,String type,String scope) {
        var id=request(A).body(Map.of("code",code,"name",code,"dataType",type)).post("/api/v1/attribute-definitions/create").then().statusCode(201).extract().<String>path("data.id");
        request(A).body(Map.of("scope",scope)).put("/api/v1/item-attribute-configurations/set/"+item+"/"+id).then().statusCode(200);return id;
    }
    private String variant(String item,String sku,String unit) { return request(A).body(Map.of("itemId",item,"sku",sku,"unitOfMeasureCode",unit))
            .post("/api/v1/variants/create").then().statusCode(201).extract().path("data.id"); }
    private String option(String attr,String code) { return request(A).body(Map.of("attributeId",attr,"code",code,"label",code))
            .post("/api/v1/attribute-options/create").then().statusCode(201).extract().path("data.id"); }
    private void value(String path,String type,Object value) { request(A).body(Map.of("type",type,"value",value)).put(path).then().statusCode(200); }
    private RequestSpecification request(String company) { return scoped(company).header("Company-Id",company); }
    private RequestSpecification scoped(String scope) { return given().header("Authorized-Company-Ids",scope)
            .header("User-Id","search-operator").header("Process-Id","00000000-0000-0000-0000-000000000003").contentType("application/json"); }
}
