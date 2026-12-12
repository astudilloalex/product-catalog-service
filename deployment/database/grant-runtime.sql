-- Apply as the catalog migration role after Flyway. No application data is changed.
BEGIN;
GRANT SELECT, INSERT, UPDATE, DELETE ON TABLE
    public.catalog_items, public.catalog_categories, public.catalog_item_categories,
    public.catalog_brands, public.catalog_item_brands, public.catalog_item_variants,
    public.catalog_variant_barcodes, public.attribute_definitions, public.attribute_options,
    public.catalog_item_attributes, public.catalog_item_attribute_values,
    public.catalog_item_attribute_selected_options, public.catalog_variant_attribute_values,
    public.catalog_variant_attribute_selected_options, public.catalog_item_media, public.outbox_events
TO product_catalog_runtime;
REVOKE ALL ON TABLE public.flyway_schema_history FROM product_catalog_runtime;
DO $$
BEGIN
    IF has_table_privilege('product_catalog_runtime', 'public.flyway_schema_history',
                           'SELECT,INSERT,UPDATE,DELETE,TRUNCATE,REFERENCES,TRIGGER') THEN
        RAISE EXCEPTION 'Unexpected runtime privileges on Flyway history';
    END IF;
END $$;
COMMIT;
