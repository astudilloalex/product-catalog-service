package com.alexastudillo.productcatalog.infrastructure;

import org.junit.jupiter.api.Test;
import java.nio.file.Files;
import java.nio.file.Path;
import static org.junit.jupiter.api.Assertions.*;

class SchemaContractTest {
    @Test
    void nativeEnumAndAuditContractsAreStable() throws Exception {
        var sql = Files.readString(Path.of("src/main/resources/db/migration/V1__create_product_catalog_schema.sql"));
        for (var declaration : java.util.List.of(
                "catalog_item_type AS ENUM ('PHYSICAL_PRODUCT', 'DIGITAL_PRODUCT', 'SERVICE')",
                "catalog_status AS ENUM ('DRAFT', 'ACTIVE', 'INACTIVE', 'ARCHIVED')",
                "attribute_data_type AS ENUM ('TEXT', 'INTEGER', 'DECIMAL', 'BOOLEAN', 'DATE', 'SINGLE_SELECT', 'MULTI_SELECT')",
                "attribute_scope AS ENUM ('ITEM', 'VARIANT')",
                "barcode_type AS ENUM ('GTIN', 'INTERNAL')",
                "outbox_status AS ENUM ('PENDING', 'PUBLISHED', 'FAILED')")) {
            assertTrue(sql.contains("CREATE TYPE " + declaration));
        }
        assertEquals(15, sql.lines().filter(line -> line.contains("created_by VARCHAR(255) NOT NULL")).count());
        assertEquals(11, sql.lines().filter(line -> line.contains("updated_by VARCHAR(255) NOT NULL")).count());
        assertEquals(16, sql.lines().filter(line -> line.contains("created_at TIMESTAMPTZ NOT NULL")).count());
        assertEquals(12, sql.lines().filter(line -> line.contains("updated_at TIMESTAMPTZ NOT NULL")).count());
        assertEquals(3, sql.lines().filter(line -> line.contains("DECIMAL(24,8)")).count());
    }

    @Test
    void migrationDefinesExactlySixteenTablesAndCompanyScopedReferences() throws Exception {
        var sql = Files.readString(Path.of("src/main/resources/db/migration/V1__create_product_catalog_schema.sql"));
        assertEquals(16, sql.lines().filter(line -> line.startsWith("CREATE TABLE ")).count());
        assertEquals(22, sql.lines().filter(line -> line.contains("FOREIGN KEY (company_id")).count());
        assertEquals(9, sql.lines().filter(line -> line.contains("DEFAULT uuidv7()")).count());
        assertEquals(2, sql.lines().filter(line -> line.contains("num_nonnulls(")).count());
        assertFalse(sql.contains("tenant_id"));
    }
}
