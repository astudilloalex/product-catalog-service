package com.alexastudillo.productcatalog.api;

import org.junit.jupiter.api.Test;
import org.yaml.snakeyaml.Yaml;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

class ApiConventionTest {
    private static final Set<String> VERBS = Set.of("get", "post", "put", "patch", "delete");
    private static final Set<String> MULTI_COMPANY = Set.of("searchCatalogItems", "groupCatalogItems");
    private static final String EXPECTED = """
            createCatalogItem post /api/v1/catalog-items/create
            getCatalogItem get /api/v1/catalog-items/get/{itemId}
            listCatalogItems get /api/v1/catalog-items/list
            updateCatalogItem patch /api/v1/catalog-items/update/{itemId}
            activateCatalogItem post /api/v1/catalog-items/activate/{itemId}
            deactivateCatalogItem post /api/v1/catalog-items/deactivate/{itemId}
            archiveCatalogItem post /api/v1/catalog-items/archive/{itemId}
            createCategory post /api/v1/categories/create
            getCategory get /api/v1/categories/get/{categoryId}
            listCategories get /api/v1/categories/list
            updateCategory patch /api/v1/categories/update/{categoryId}
            getCategoryTree get /api/v1/categories/get-tree/{categoryId}
            activateCategory post /api/v1/categories/activate/{categoryId}
            deactivateCategory post /api/v1/categories/deactivate/{categoryId}
            createBrand post /api/v1/brands/create
            getBrand get /api/v1/brands/get/{brandId}
            listBrands get /api/v1/brands/list
            updateBrand patch /api/v1/brands/update/{brandId}
            activateBrand post /api/v1/brands/activate/{brandId}
            deactivateBrand post /api/v1/brands/deactivate/{brandId}
            listItemCategories get /api/v1/item-categories/list
            replaceItemCategories put /api/v1/item-categories/replace/{itemId}
            addItemCategory put /api/v1/item-categories/add/{itemId}/{categoryId}
            removeItemCategory delete /api/v1/item-categories/remove/{itemId}/{categoryId}
            listItemBrands get /api/v1/item-brands/list
            replaceItemBrands put /api/v1/item-brands/replace/{itemId}
            addItemBrand put /api/v1/item-brands/add/{itemId}/{brandId}
            removeItemBrand delete /api/v1/item-brands/remove/{itemId}/{brandId}
            createAttribute post /api/v1/attribute-definitions/create
            getAttribute get /api/v1/attribute-definitions/get/{attributeId}
            listAttributes get /api/v1/attribute-definitions/list
            updateAttribute patch /api/v1/attribute-definitions/update/{attributeId}
            activateAttribute post /api/v1/attribute-definitions/activate/{attributeId}
            deactivateAttribute post /api/v1/attribute-definitions/deactivate/{attributeId}
            createOption post /api/v1/attribute-options/create
            getOption get /api/v1/attribute-options/get/{attributeId}/{optionId}
            listOptions get /api/v1/attribute-options/list
            updateOption patch /api/v1/attribute-options/update/{attributeId}/{optionId}
            activateOption post /api/v1/attribute-options/activate/{attributeId}/{optionId}
            deactivateOption post /api/v1/attribute-options/deactivate/{attributeId}/{optionId}
            listItemAttributeConfigurations get /api/v1/item-attribute-configurations/list
            putItemAttributeConfiguration put /api/v1/item-attribute-configurations/set/{itemId}/{attributeId}
            patchItemAttributeConfiguration patch /api/v1/item-attribute-configurations/update/{itemId}/{attributeId}
            removeItemAttributeConfiguration delete /api/v1/item-attribute-configurations/remove/{itemId}/{attributeId}
            listItemAttributeValues get /api/v1/item-attribute-values/list
            setItemAttributeValue put /api/v1/item-attribute-values/set/{itemId}/{attributeId}
            clearItemAttributeValue delete /api/v1/item-attribute-values/clear/{itemId}/{attributeId}
            createVariant post /api/v1/variants/create
            listVariants get /api/v1/variants/list
            getVariant get /api/v1/variants/get/{itemId}/{variantId}
            updateVariant patch /api/v1/variants/update/{itemId}/{variantId}
            lookupVariantBySkuOrBarcode get /api/v1/variants/lookup
            activateCatalogVariant post /api/v1/variants/activate/{itemId}/{variantId}
            deactivateCatalogVariant post /api/v1/variants/deactivate/{itemId}/{variantId}
            archiveCatalogVariant post /api/v1/variants/archive/{itemId}/{variantId}
            listVariantAttributeValues get /api/v1/variant-attribute-values/list
            batchUpdateVariantAttributeValues put /api/v1/variant-attribute-values/batch-update/{itemId}/{variantId}
            setVariantAttributeValue put /api/v1/variant-attribute-values/set/{itemId}/{variantId}/{attributeId}
            clearVariantAttributeValue delete /api/v1/variant-attribute-values/clear/{itemId}/{variantId}/{attributeId}
            createBarcode post /api/v1/variant-barcodes/create
            listBarcodes get /api/v1/variant-barcodes/list
            getBarcode get /api/v1/variant-barcodes/get/{itemId}/{variantId}/{barcodeId}
            updateBarcodeStatus patch /api/v1/variant-barcodes/update/{itemId}/{variantId}/{barcodeId}
            activateBarcode post /api/v1/variant-barcodes/activate/{itemId}/{variantId}/{barcodeId}
            deactivateBarcode post /api/v1/variant-barcodes/deactivate/{itemId}/{variantId}/{barcodeId}
            createMedia post /api/v1/item-media/create
            listMedia get /api/v1/item-media/list
            getMedia get /api/v1/item-media/get/{itemId}/{mediaId}
            updateMedia patch /api/v1/item-media/update/{itemId}/{mediaId}
            deleteMedia delete /api/v1/item-media/delete/{itemId}/{mediaId}
            reorderMedia put /api/v1/item-media/reorder/{itemId}
            searchCatalogItems post /api/v1/catalog-items/search
            groupCatalogItems post /api/v1/catalog-items/group
            groupCompanyCatalogItems get /api/v1/catalog-items/group
            """;

    @Test
    void everyExistingOperationHasTheAgreedActionBasedRoute() throws Exception {
        var operations = new HashSet<String>();
        var ids = new HashSet<String>();
        for (var operation : operations().entrySet()) {
            assertTrue(ids.add(operation.getKey()), "Duplicate operation ID");
            operations.add(operation.getKey() + " " + operation.getValue().verb() + " " + operation.getValue().path());
        }
        assertEquals(Set.of(EXPECTED.strip().split("\\R")), operations);
    }

    @Test
    void companyContextIsHeaderOnlyAndSelectedCompanyRulesMatchScope() throws Exception {
        for (var entry : operations().entrySet()) {
            var operation = entry.getValue();
            var parameters = operation.parameters();
            assertTrue(parameters.stream().noneMatch(p -> Set.of("companyId", "companyIds").contains(p.get("name"))),
                    operation.path());
            for (var name : List.of("Authorized-Company-Ids", "User-Id", "Process-Id")) {
                assertEquals(true, header(parameters, name).get("required"), operation.path() + ": " + name);
            }
            assertEquals(!MULTI_COMPANY.contains(entry.getKey()), header(parameters, "Company-Id").get("required"),
                    operation.path());
            assertFalse(operation.bodyProperties().contains("companyId"), operation.path());
            assertFalse(operation.bodyProperties().contains("companyIds"), operation.path());
        }
    }

    @Test
    void pathIdentifiersAreRequiredAndCollectionParentsAreExplicit() throws Exception {
        for (var operation : operations().values()) {
            var matcher = Pattern.compile("\\{([^}]+)}").matcher(operation.path());
            var ids = new HashSet<String>();
            while (matcher.find()) ids.add(matcher.group(1));
            var actual = new HashSet<String>();
            for (var parameter : operation.parameters()) {
                if ("path".equals(parameter.get("in"))) {
                    assertEquals(true, parameter.get("required"), operation.path());
                    actual.add((String)parameter.get("name"));
                }
            }
            assertEquals(ids, actual, operation.path());
            assertTrue(Collections.disjoint(ids, operation.bodyProperties()), operation.path());
        }
        assertParent("listItemCategories", "itemId");
        assertParent("listItemBrands", "itemId");
        assertParent("listOptions", "attributeId");
        assertParent("listItemAttributeConfigurations", "itemId");
        assertParent("listItemAttributeValues", "itemId");
        assertParent("listVariants", "itemId");
        assertParent("listVariantAttributeValues", "itemId", "variantId");
        assertParent("listBarcodes", "itemId", "variantId");
        assertParent("listMedia", "itemId");
    }

    @Test
    void childCreationRequiresParentResourceIdentifiersInJson() throws Exception {
        var operations = operations();
        assertTrue(operations.get("createOption").requiredBody().contains("attributeId"));
        assertTrue(operations.get("createVariant").requiredBody().contains("itemId"));
        assertTrue(operations.get("createMedia").requiredBody().contains("itemId"));
        assertTrue(operations.get("createBarcode").requiredBody().containsAll(List.of("itemId", "variantId")));
    }

    private void assertParent(String operationId, String... names) throws Exception {
        var params = operations().get(operationId).parameters();
        for (var name : names) {
            assertTrue(params.stream().anyMatch(p -> name.equals(p.get("name")) && "query".equals(p.get("in"))
                    && Boolean.TRUE.equals(p.get("required"))), operationId + ": " + name);
        }
    }

    private Map<String, Operation> operations() throws Exception {
        Map<String, Object> contract = new Yaml().load(Files.readString(Path.of("src/main/resources/META-INF/openapi.yaml")));
        var paths = map(contract.get("paths"));
        var operations = new LinkedHashMap<String, Operation>();
        paths.forEach((path, value) -> map(value).forEach((verb, definition) -> {
            if (!VERBS.contains(verb)) return;
            var operation = map(definition);
            var id = (String)operation.get("operationId");
            assertNotNull(id);
            assertNull(operations.put(id, describe(contract, path, verb, map(value), operation)), "Duplicate operation ID: "+id);
        }));
        return operations;
    }

    private Operation describe(Map<String, Object> contract, String path, String verb,
                               Map<String, Object> pathItem, Map<String, Object> operation) {
        var params = new LinkedHashMap<String,Map<String,Object>>();
        readParameters(contract, pathItem, params);
        readParameters(contract, operation, params);
        var content = map(map(operation.get("requestBody")).get("content"));
        var schema = resolve(contract, map(map(content.get("application/json")).get("schema")));
        return new Operation(path, verb, List.copyOf(params.values()), map(schema.get("properties")).keySet(),
                (List<?>)schema.getOrDefault("required", List.of()));
    }

    private void readParameters(Map<String,Object> contract, Map<String,Object> parent, Map<String,Map<String,Object>> params) {
        for (var raw : (List<?>)parent.getOrDefault("parameters", List.of())) {
            var param = resolve(contract, map(raw));
            params.put(param.get("in") + ":" + param.get("name"), param);
        }
    }

    private Map<String,Object> resolve(Map<String,Object> contract, Map<String,Object> value) {
        if (!value.containsKey("$ref")) return value;
        var resolved = contract;
        for (var part : value.get("$ref").toString().substring(2).split("/")) resolved = map(resolved.get(part));
        return resolved;
    }

    private Map<String,Object> header(List<Map<String,Object>> parameters, String name) {
        return parameters.stream().filter(p -> name.equals(p.get("name")) && "header".equals(p.get("in")))
                .findFirst().orElseThrow(() -> new AssertionError("Missing header: " + name));
    }

    @SuppressWarnings("unchecked")
    private Map<String,Object> map(Object value) {
        return value == null ? Map.of() : (Map<String,Object>)value;
    }

    private record Operation(String path, String verb, List<Map<String,Object>> parameters, Set<String> bodyProperties,
                             List<?> requiredBody) {}
}
