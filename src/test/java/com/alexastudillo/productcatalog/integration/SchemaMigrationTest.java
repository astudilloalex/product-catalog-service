package com.alexastudillo.productcatalog.integration;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.*;
import org.testcontainers.postgresql.PostgreSQLContainer;
import java.sql.*;
import java.math.BigDecimal;
import static org.junit.jupiter.api.Assertions.*;

@Tag("integration")
class SchemaMigrationTest {
    @Test
    void migrationEnforcesCompanyIsolationAndDatabaseGeneratedIds() throws Exception {
        try (var postgres = new PostgreSQLContainer("postgres:19")) {
            postgres.start();
            Flyway.configure().dataSource(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword())
                    .load().migrate();
            try (var connection = DriverManager.getConnection(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());
                 var statement = connection.createStatement()) {
                try (var rows = statement.executeQuery("select count(*) from information_schema.tables where table_schema='public'")) {
                    assertTrue(rows.next());
                    assertEquals(17, rows.getInt(1));
                }
                String insert = """
                    insert into catalog_items(company_id,code,name,item_type,created_at,created_by,updated_at,updated_by)
                    values ('00000000-0000-0000-0000-000000000001','A','Item','PHYSICAL_PRODUCT',now(),'test',now(),'test')
                    returning id
                    """;
                try (var rows = statement.executeQuery(insert)) {
                    assertTrue(rows.next());
                    var id = java.util.UUID.fromString(rows.getString(1));
                    assertEquals(7, id.version());
                    verifyVariantConstraints(statement, id);
                    verifyNullableMediaReference(statement, id);
                    verifyNormalizedUniqueConstraints(statement);
                    String crossCompany = """
                        insert into catalog_item_variants(company_id,catalog_item_id,sku,unit_of_measure_code,
                          combination_key,created_at,created_by,updated_at,updated_by)
                        values ('00000000-0000-0000-0000-000000000002','%s','SKU','EA',repeat('a',64),now(),'test',now(),'test')
                        """.formatted(id);
                    assertEquals("23503", assertThrows(SQLException.class, () -> statement.executeUpdate(crossCompany)).getSQLState());
                }
            }
        }
    }

    private void verifyVariantConstraints(Statement statement, java.util.UUID item) throws SQLException {
        String insert = """
            insert into catalog_item_variants(company_id,catalog_item_id,sku,unit_of_measure_code,
              content_quantity,content_unit_of_measure_code,combination_key,created_at,created_by,updated_at,updated_by)
            values ('00000000-0000-0000-0000-000000000001','%s','SKU','EA',
              1234567890123456.12345678,'EA',repeat('a',64),now(),'test',now(),'test')
            returning content_quantity
            """.formatted(item);
        try (var rows = statement.executeQuery(insert)) {
            assertTrue(rows.next());
            assertEquals(new BigDecimal("1234567890123456.12345678"), rows.getBigDecimal(1));
        }
        assertEquals("23505", assertThrows(SQLException.class, () -> statement.executeQuery(insert)).getSQLState());
        assertEquals("23514", assertThrows(SQLException.class, () ->
                statement.executeUpdate("update catalog_item_variants set content_quantity='NaN'")).getSQLState());
    }

    private void verifyNormalizedUniqueConstraints(Statement statement) throws SQLException {
        String brand = """
            insert into catalog_brands(company_id,code,name,created_at,created_by,updated_at,updated_by)
            values ('00000000-0000-0000-0000-000000000001','%s','%s',now(),'test',now(),'test')
            """;
        statement.executeUpdate(brand.formatted("B1", "Brand"));
        assertEquals("23505", assertThrows(SQLException.class, () ->
                statement.executeUpdate(brand.formatted("B2", " brand "))).getSQLState());
        String definition = """
            insert into attribute_definitions(company_id,code,name,data_type,created_at,created_by,updated_at,updated_by)
            values ('00000000-0000-0000-0000-000000000001','COLOR','Color','SINGLE_SELECT',now(),'test',now(),'test')
            returning id
            """;
        String attribute;
        try (var rows = statement.executeQuery(definition)) {
            assertTrue(rows.next());
            attribute = rows.getString(1);
        }
        String option = """
            insert into attribute_options(company_id,attribute_id,code,label,created_at,created_by,updated_at,updated_by)
            values ('00000000-0000-0000-0000-000000000001','%s','%s','%s',now(),'test',now(),'test')
            """;
        statement.executeUpdate(option.formatted(attribute, "R", "Red"));
        assertEquals("23505", assertThrows(SQLException.class, () ->
                statement.executeUpdate(option.formatted(attribute, "R2", " red "))).getSQLState());
    }

    private void verifyNullableMediaReference(Statement statement, java.util.UUID item) throws SQLException {
        assertEquals(1, statement.executeUpdate("""
            insert into catalog_item_media(company_id,catalog_item_id,media_reference,created_at,created_by,updated_at,updated_by)
            values ('00000000-0000-0000-0000-000000000001','%s','opaque-reference',now(),'test',now(),'test')
            """.formatted(item)));
    }
}
