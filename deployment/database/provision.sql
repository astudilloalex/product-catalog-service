-- One-time administrator command for a NEW database only, from psql -X -d postgres.
-- Skip this if the database and both roles were already provisioned in pgAdmin.
\set ON_ERROR_STOP on
\getenv runtime_password DB_PASSWORD
\getenv migration_password FLYWAY_DB_PASSWORD
BEGIN;
SET LOCAL password_encryption = 'scram-sha-256';
DO $$
BEGIN
    IF EXISTS (SELECT FROM pg_database WHERE datname = 'product_catalog_service') THEN
        RAISE EXCEPTION 'Database already exists';
    END IF;
END $$;
CREATE ROLE product_catalog_migration LOGIN NOSUPERUSER NOCREATEDB NOCREATEROLE
    NOREPLICATION NOBYPASSRLS PASSWORD :'migration_password';
CREATE ROLE product_catalog_runtime LOGIN NOSUPERUSER NOCREATEDB NOCREATEROLE
    NOREPLICATION NOBYPASSRLS PASSWORD :'runtime_password';
COMMIT;
CREATE DATABASE product_catalog_service OWNER product_catalog_migration;
REVOKE ALL ON DATABASE product_catalog_service FROM PUBLIC;
GRANT CONNECT ON DATABASE product_catalog_service TO product_catalog_runtime;
\connect product_catalog_service
ALTER SCHEMA public OWNER TO product_catalog_migration;
REVOKE ALL ON SCHEMA public FROM PUBLIC;
GRANT USAGE ON SCHEMA public TO product_catalog_runtime;
ALTER DEFAULT PRIVILEGES FOR ROLE product_catalog_migration IN SCHEMA public
    GRANT SELECT, INSERT, UPDATE, DELETE ON TABLES TO product_catalog_runtime;
