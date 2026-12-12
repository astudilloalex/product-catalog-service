-- Run only as an administrator against a new, dedicated catalog database.
-- Configure passwords separately through the deployment secret provider.
CREATE ROLE product_catalog_migration LOGIN;
CREATE ROLE product_catalog_runtime LOGIN;
REVOKE CREATE ON SCHEMA public FROM PUBLIC;
GRANT USAGE, CREATE ON SCHEMA public TO product_catalog_migration;
GRANT USAGE ON SCHEMA public TO product_catalog_runtime;
ALTER DEFAULT PRIVILEGES FOR ROLE product_catalog_migration IN SCHEMA public
    GRANT SELECT, INSERT, UPDATE, DELETE ON TABLES TO product_catalog_runtime;
-- After migration, prevent runtime changes to the technical Flyway history.
-- REVOKE INSERT, UPDATE, DELETE ON public.flyway_schema_history FROM product_catalog_runtime;
