package com.alexastudillo.productcatalog.integration;

import com.alexastudillo.productcatalog.application.*;
import com.alexastudillo.productcatalog.application.brand.*;
import com.alexastudillo.productcatalog.application.item.CatalogItemRepository;
import com.alexastudillo.productcatalog.domain.*;
import com.alexastudillo.productcatalog.domain.brand.*;
import com.alexastudillo.productcatalog.domain.item.*;
import io.quarkus.test.junit.*;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.vertx.*;
import io.restassured.specification.RequestSpecification;
import io.vertx.mutiny.pgclient.PgPool;
import jakarta.inject.Inject;
import org.junit.jupiter.api.*;
import java.time.*;
import java.util.*;
import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;

@Tag("integration")
@QuarkusTest
@TestProfile(StoredOnlyOutboxTest.Profile.class)
@QuarkusTestResource(value=DatabaseOnlyInfrastructure.class,restrictToAnnotatedClass=true)
class BrandHttpTest {
    private static final String A="00000000-0000-0000-0000-000000000001";
    private static final String B="00000000-0000-0000-0000-000000000002";
    @Inject PgPool pool;
    @Inject TransactionPort tx;
    @Inject UuidGenerator ids;
    @Inject BrandRepository brandRepository;
    @Inject CatalogItemRepository itemRepository;
    @Inject ItemBrandRepository linkRepository;

    @Test void normalizedNamesAreUniqueOnlyWithinCompanyAndUrlsAreValidated() {
        var bosch=brand(A,"BOSCH"," Bosch ");
        request(A).body(Map.of("code","B2","name","BOSCH")).post("/api/v1/brands/create").then().statusCode(409);
        request(A).body(Map.of("code"," BOSCH ","name","Different")).post("/api/v1/brands/create").then().statusCode(409);
        var other=brand(B,"BOSCH","BOSCH");
        request(A).get("/api/v1/brands/get/"+other).then().statusCode(404);
        request(A).queryParam("name","bosch").get("/api/v1/brands/list").then().statusCode(200)
                .body("data.total",equalTo(1)).body("data.items[0].id",equalTo(bosch));
        request(A).body(Map.of("websiteUrl","https://example.org/brand","logoReference","opaque:logo"))
                .patch("/api/v1/brands/update/"+bosch).then().statusCode(200).body("data.logoReference",equalTo("opaque:logo"));
        request(A).body(Map.of("websiteUrl","not a URL")).patch("/api/v1/brands/update/"+bosch).then().statusCode(400);
        request(A).body("{\"websiteUrl\":null,\"logoReference\":null}").patch("/api/v1/brands/update/"+bosch).then().statusCode(200)
                .body("data.websiteUrl",nullValue()).body("data.logoReference",nullValue());
    }

    @Test void multiBrandRelationsAreAtomicAndIdempotent() {
        var one=brand(A,"LINK1","First");var two=brand(A,"LINK2","Second");
        var inactive=brand(A,"LINK3","Inactive");var foreign=brand(B,"LINK4","Foreign");
        var item=item(A,"BRAND_ITEM1");var second=item(A,"BRAND_ITEM2");item(A,"UNBRANDED");

        request(A).get("/api/v1/item-brands/list?itemId="+item).then().statusCode(200).body("data",hasSize(0));
        request(A).put("/api/v1/item-brands/add/"+item+"/"+one).then().statusCode(200).body("data[0].createdBy",equalTo("brand-operator"));
        request(A).put("/api/v1/item-brands/add/"+item+"/"+one).then().statusCode(200);
        assertEquals(1,eventCount(item));
        request(A).body(Map.of("brandIds",List.of(one,two))).put("/api/v1/item-brands/replace/"+item).then().statusCode(200).body("data",hasSize(2));
        request(A).put("/api/v1/item-brands/add/"+second+"/"+one).then().statusCode(200);
        request(A).queryParam("brandId",one).get("/api/v1/catalog-items/list").then().statusCode(200)
                .body("data.items.id",containsInAnyOrder(item,second)).body("data.total",equalTo(2));
        request(A).post("/api/v1/brands/deactivate/"+one).then().statusCode(200);
        request(A).post("/api/v1/brands/deactivate/"+inactive).then().statusCode(200);
        request(A).put("/api/v1/item-brands/add/"+item+"/"+inactive).then().statusCode(409);
        request(A).put("/api/v1/item-brands/add/"+item+"/"+foreign).then().statusCode(404);
        request(A).body(Map.of("brandIds",List.of(two,foreign))).put("/api/v1/item-brands/replace/"+item).then().statusCode(404);
        request(A).get("/api/v1/item-brands/list?itemId="+item).then().statusCode(200).body("data.brandId",containsInAnyOrder(one,two));
        request(A).delete("/api/v1/item-brands/remove/"+item+"/"+one).then().statusCode(200).body("data.brandId",contains(two));
        request(A).delete("/api/v1/item-brands/remove/"+item+"/"+one).then().statusCode(200);
        request(A).body(Map.of("brandIds",List.of())).put("/api/v1/item-brands/replace/"+item).then().statusCode(200).body("data",hasSize(0));
        assertEquals(4,eventCount(item));
        pool.preparedQuery("update catalog_items set status='ARCHIVED' where id=$1")
                .execute(io.vertx.mutiny.sqlclient.Tuple.of(UUID.fromString(item))).await().atMost(Duration.ofSeconds(5));
        request(A).put("/api/v1/item-brands/add/"+item+"/"+two).then().statusCode(409);
        request(B).get("/api/v1/item-brands/list?itemId="+item).then().statusCode(404);
    }

    @Test @RunOnVertxContext
    void reverseAssociationPortReturnsDistinctItemIds(UniAsserter asserter) {
        var company=new CompanyId(UUID.fromString(A));var now=Instant.now();
        asserter.execute(() -> tx.write(() -> ids.next().chain(id -> itemRepository.insert(CatalogItem.create(id,company,
                new ItemDetails("REVERSE","Reverse",null,ItemType.SERVICE),"actor",now)))
                .invoke(item -> asserter.putData("item",item.id()))));
        for (var code:List.of("REVERSE1","REVERSE2")) {
            asserter.execute(() -> tx.write(() -> ids.next().chain(id -> brandRepository.insert(CatalogBrand.create(id,company,
                    new BrandDetails(code,code,null,null,null),"actor",now)))
                    .call(brand -> linkRepository.add(company,(UUID)asserter.getData("item"),new ItemBrandLink(brand.id(),now,"actor")))
                    .invoke(brand -> asserter.putData(code,brand.id()))));
        }
        asserter.assertThat(() -> tx.read(() -> linkRepository.findItemIdsByBrands(company,
                Set.of((UUID)asserter.getData("REVERSE1"),(UUID)asserter.getData("REVERSE2")),new PageRequest(0,10))), page -> {
            assertEquals(1,page.total());assertEquals(List.of(asserter.getData("item")),page.items());
        });
    }

    private String brand(String company,String code,String name) {
        return request(company).body(Map.of("code",code,"name",name)).post("/api/v1/brands/create").then().log().ifValidationFails().statusCode(201).extract().path("data.id");
    }
    private String item(String company,String code) {
        return request(company).body(Map.of("code",code,"name",code,"itemType","SERVICE")).post("/api/v1/catalog-items/create").then().statusCode(201).extract().path("data.id");
    }
    private long eventCount(String item) {
        return pool.preparedQuery("select count(*) as count from outbox_events where aggregate_id=$1 and event_type='catalog.item.brands-changed.v1'")
                .execute(io.vertx.mutiny.sqlclient.Tuple.of(UUID.fromString(item))).await().atMost(Duration.ofSeconds(5)).iterator().next().getLong("count");
    }
    private RequestSpecification request(String company) { return given().header("Company-Id",company).header("Authorized-Company-Ids",company)
            .header("User-Id","brand-operator").header("Process-Id","00000000-0000-0000-0000-000000000003").contentType("application/json"); }
}
