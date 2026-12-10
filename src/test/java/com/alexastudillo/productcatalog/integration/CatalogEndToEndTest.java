package com.alexastudillo.productcatalog.integration;

import com.alexastudillo.productcatalog.application.MeasurementReferencePort;
import io.quarkus.test.InjectMock;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.TestProfile;
import io.restassured.specification.RequestSpecification;
import io.smallrye.mutiny.Uni;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import java.util.List;
import java.util.Map;
import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.*;
import static org.mockito.Mockito.when;

@Tag("integration")
@QuarkusTest
@TestProfile(StoredOnlyOutboxTest.Profile.class)
@QuarkusTestResource(value=DatabaseOnlyInfrastructure.class,restrictToAnnotatedClass=true)
class CatalogEndToEndTest {
    private static final String COMPANY="00000000-0000-0000-0000-000000000001";
    private static final String OTHER="00000000-0000-0000-0000-000000000002";
    private static final String ROOT="/api/v1";
    @InjectMock MeasurementReferencePort measurement;

    @Test void privateCatalogContractFromDraftToSearch() {
        when(measurement.requireActiveUnit("EA")).thenReturn(Uni.createFrom().item(
                new MeasurementReferencePort.UnitReference("EA","COUNT")));
        var item=create(ROOT+"/catalog-items/create",Map.of("code","E2E-MUG","name","Mug","itemType","PHYSICAL_PRODUCT"));
        var variant=create(ROOT+"/variants/create",Map.of("itemId",item,"sku","E2E-MUG-EA","unitOfMeasureCode","EA"));
        var attr=create(ROOT+"/attribute-definitions/create",Map.of("code","E2E-COLOR","name","Color","dataType","TEXT"));
        put(ROOT+"/item-attribute-configurations/set/"+item+"/"+attr,Map.of("scope","VARIANT","isRequired",true));
        request(COMPANY).post(ROOT+"/variants/activate/"+item+"/"+variant).then().statusCode(409);
        put(ROOT+"/variant-attribute-values/set/"+item+"/"+variant+"/"+attr,Map.of("type","TEXT","value","blue"));
        var brand=create(ROOT+"/brands/create",Map.of("code","E2E-HOUSE","name","House"));
        var category=create(ROOT+"/categories/create",Map.of("code","E2E-MUGS","name","Mugs"));
        put(ROOT+"/item-brands/replace/"+item,Map.of("brandIds",List.of(brand)));
        put(ROOT+"/item-categories/replace/"+item,Map.of("categoryIds",List.of(category)));
        request(COMPANY).post(ROOT+"/variants/activate/"+item+"/"+variant).then().statusCode(200);
        request(COMPANY).post(ROOT+"/catalog-items/activate/"+item).then().statusCode(200);
        request(COMPANY).queryParam("code","E2E-MUG").queryParam("available",true)
                .get(ROOT+"/catalog-items/list").then().statusCode(200).body("data.items.id",contains(item))
                .body("data.items[0].brandIds",contains(brand)).body("data.items[0].categoryIds",contains(category));
        request(OTHER).get(ROOT+"/catalog-items/get/"+item).then().statusCode(404);
        scoped(OTHER).header("Company-Id",COMPANY).body(Map.of()).post(ROOT+"/catalog-items/search").then().statusCode(404);
    }
    @Test void collectionParentsAreMandatoryAndNeverInferredFromCompanyContext() {
        request(COMPANY).body(Map.of("sku","MISSING-PARENT","unitOfMeasureCode","EA"))
                .post(ROOT+"/variants/create").then().statusCode(400);
        request(COMPANY).body(Map.of("code","MISSING-PARENT","label","Missing"))
                .post(ROOT+"/attribute-options/create").then().statusCode(400);
        request(COMPANY).body(Map.of("mediaReference","opaque:missing"))
                .post(ROOT+"/item-media/create").then().statusCode(400);
        request(COMPANY).body(Map.of("barcode","INTERNAL","barcodeType","INTERNAL"))
                .post(ROOT+"/variant-barcodes/create").then().statusCode(400);
        for(var resource: List.of("variants","attribute-options","item-media","variant-barcodes",
                "item-categories","item-brands","item-attribute-configurations","item-attribute-values","variant-attribute-values")) {
            request(COMPANY).get(ROOT+"/"+resource+"/list").then().statusCode(400);
        }
    }
    private RequestSpecification request(String company) { return scoped(company).header("Company-Id",company); }
    private RequestSpecification scoped(String company) {
        return given().header("Authorized-Company-Ids",company).header("User-Id","e2e-actor")
                .header("Process-Id",COMPANY).contentType("application/json");
    }
    private String create(String path, Map<String,?> body) {
        return request(COMPANY).body(body).post(path).then().statusCode(201).extract().path("data.id");
    }
    private void put(String path,Map<String,?> body) {
        request(COMPANY).body(body).put(path).then().statusCode(200);
    }
}
