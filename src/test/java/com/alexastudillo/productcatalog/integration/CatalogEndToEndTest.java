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
    private static final String ROOT="/v1/companies/"+COMPANY;
    @InjectMock MeasurementReferencePort measurement;

    @Test void privateCatalogContractFromDraftToSearch() {
        when(measurement.requireActiveUnit("EA")).thenReturn(Uni.createFrom().item(
                new MeasurementReferencePort.UnitReference("EA","COUNT")));
        var item=create(ROOT+"/catalog-items",Map.of("code","E2E-MUG","name","Mug","itemType","PHYSICAL_PRODUCT"));
        var path=ROOT+"/catalog-items/"+item;
        var variant=create(path+"/variants",Map.of("sku","E2E-MUG-EA","unitOfMeasureCode","EA"));
        var variantPath=path+"/variants/"+variant;
        var attr=create(ROOT+"/attribute-definitions",Map.of("code","E2E-COLOR","name","Color","dataType","TEXT"));
        put(path+"/attributes/configurations/"+attr,Map.of("scope","VARIANT","isRequired",true));
        request(COMPANY).post(variantPath+"/activate").then().statusCode(409);
        put(variantPath+"/attributes/values/"+attr,Map.of("type","TEXT","value","blue"));
        var brand=create(ROOT+"/brands",Map.of("code","E2E-HOUSE","name","House"));
        var category=create(ROOT+"/categories",Map.of("code","E2E-MUGS","name","Mugs"));
        put(path+"/brands",Map.of("brandIds",List.of(brand)));
        put(path+"/categories",Map.of("categoryIds",List.of(category)));
        request(COMPANY).post(variantPath+"/activate").then().statusCode(200);
        request(COMPANY).post(path+"/activate").then().statusCode(200);
        request(COMPANY).queryParam("code","E2E-MUG").queryParam("available",true)
                .get(ROOT+"/catalog-items").then().statusCode(200).body("data.items.id",contains(item))
                .body("data.items[0].brandIds",contains(brand)).body("data.items[0].categoryIds",contains(category));
        request(OTHER).get(path).then().statusCode(404);
        request(OTHER).body(Map.of("companyIds",List.of(COMPANY))).post("/v1/catalog-items/search").then().statusCode(404);
    }
    private RequestSpecification request(String company) {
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
