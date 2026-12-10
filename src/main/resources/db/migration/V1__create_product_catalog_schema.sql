-- Approved baseline: PC-02. Flyway is the sole schema authority.

CREATE TYPE catalog_item_type AS ENUM ('PHYSICAL_PRODUCT', 'DIGITAL_PRODUCT', 'SERVICE');

CREATE TYPE catalog_status AS ENUM ('DRAFT', 'ACTIVE', 'INACTIVE', 'ARCHIVED');

CREATE TYPE attribute_data_type AS ENUM ('TEXT', 'INTEGER', 'DECIMAL', 'BOOLEAN', 'DATE', 'SINGLE_SELECT', 'MULTI_SELECT');

CREATE TYPE attribute_scope AS ENUM ('ITEM', 'VARIANT');

CREATE TYPE barcode_type AS ENUM ('GTIN', 'INTERNAL');

CREATE TYPE outbox_status AS ENUM ('PENDING', 'PUBLISHED', 'FAILED');

CREATE TABLE catalog_items (
    id UUID NOT NULL DEFAULT uuidv7(),
    company_id UUID NOT NULL,
    code VARCHAR(64) NOT NULL,
    name VARCHAR(200) NOT NULL,
    description TEXT,
    item_type catalog_item_type NOT NULL,
    status catalog_status NOT NULL DEFAULT 'DRAFT',
    created_at TIMESTAMPTZ NOT NULL,
    created_by VARCHAR(255) NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    updated_by VARCHAR(255) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE (company_id,id),
    UNIQUE (company_id,code),
    CHECK (updated_at >= created_at),
    CHECK (btrim(code) <> ''),
    CHECK (btrim(name) <> ''),
    CHECK (btrim(created_by) <> ''),
    CHECK (btrim(updated_by) <> '')
);

CREATE TABLE catalog_categories (
    id UUID NOT NULL DEFAULT uuidv7(),
    company_id UUID NOT NULL,
    parent_id UUID,
    code VARCHAR(64) NOT NULL,
    name VARCHAR(150) NOT NULL,
    description TEXT,
    is_active BOOLEAN NOT NULL DEFAULT true,
    sort_order INTEGER NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL,
    created_by VARCHAR(255) NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    updated_by VARCHAR(255) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE (company_id,id),
    UNIQUE (company_id,code),
    CHECK (updated_at >= created_at),
    CHECK (btrim(code) <> ''),
    CHECK (btrim(name) <> ''),
    CHECK (btrim(created_by) <> ''),
    CHECK (btrim(updated_by) <> ''),
    CHECK (parent_id <> id),
    CHECK (sort_order >= 0)
);

CREATE TABLE catalog_item_categories (
    company_id UUID NOT NULL,
    catalog_item_id UUID NOT NULL,
    category_id UUID NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    created_by VARCHAR(255) NOT NULL,
    PRIMARY KEY (company_id,catalog_item_id,category_id),
    CHECK (btrim(created_by) <> '')
);

CREATE TABLE catalog_brands (
    id UUID NOT NULL DEFAULT uuidv7(),
    company_id UUID NOT NULL,
    code VARCHAR(64) NOT NULL,
    name VARCHAR(150) NOT NULL,
    description TEXT,
    logo_reference TEXT,
    website_url VARCHAR(500),
    is_active BOOLEAN NOT NULL DEFAULT true,
    created_at TIMESTAMPTZ NOT NULL,
    created_by VARCHAR(255) NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    updated_by VARCHAR(255) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE (company_id,id),
    UNIQUE (company_id,code),
    CHECK (updated_at >= created_at),
    CHECK (btrim(code) <> ''),
    CHECK (btrim(name) <> ''),
    CHECK (btrim(created_by) <> ''),
    CHECK (btrim(updated_by) <> '')
);

CREATE TABLE catalog_item_brands (
    company_id UUID NOT NULL,
    catalog_item_id UUID NOT NULL,
    brand_id UUID NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    created_by VARCHAR(255) NOT NULL,
    PRIMARY KEY (company_id,catalog_item_id,brand_id),
    CHECK (btrim(created_by) <> '')
);

CREATE TABLE catalog_item_variants (
    id UUID NOT NULL DEFAULT uuidv7(),
    company_id UUID NOT NULL,
    catalog_item_id UUID NOT NULL,
    sku VARCHAR(100) NOT NULL,
    name VARCHAR(200),
    unit_of_measure_code VARCHAR(16) NOT NULL,
    content_quantity DECIMAL(24,8),
    content_unit_of_measure_code VARCHAR(16),
    combination_key VARCHAR(64) NOT NULL,
    status catalog_status NOT NULL DEFAULT 'DRAFT',
    created_at TIMESTAMPTZ NOT NULL,
    created_by VARCHAR(255) NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    updated_by VARCHAR(255) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE (company_id,id),
    UNIQUE (company_id,sku),
    UNIQUE (company_id,catalog_item_id,id),
    UNIQUE (company_id,catalog_item_id,combination_key),
    CHECK (updated_at >= created_at),
    CHECK (btrim(sku) <> ''),
    CHECK (btrim(unit_of_measure_code) <> ''),
    CHECK (btrim(combination_key) <> ''),
    CHECK (btrim(created_by) <> ''),
    CHECK (btrim(updated_by) <> ''),
    CHECK ((content_quantity IS NULL AND content_unit_of_measure_code IS NULL) OR (content_quantity IS NOT NULL AND content_unit_of_measure_code IS NOT NULL AND content_quantity > 0 AND content_quantity <> 'NaN'::numeric AND btrim(content_unit_of_measure_code) <> '')),
    CHECK (combination_key ~ '^[0-9a-f]{64}$')
);

CREATE TABLE catalog_variant_barcodes (
    id UUID NOT NULL DEFAULT uuidv7(),
    company_id UUID NOT NULL,
    variant_id UUID NOT NULL,
    barcode VARCHAR(100) NOT NULL,
    barcode_type barcode_type NOT NULL,
    is_active BOOLEAN NOT NULL DEFAULT true,
    created_at TIMESTAMPTZ NOT NULL,
    created_by VARCHAR(255) NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    updated_by VARCHAR(255) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE (company_id,id),
    UNIQUE (company_id,barcode),
    CHECK (updated_at >= created_at),
    CHECK (btrim(barcode) <> ''),
    CHECK (btrim(created_by) <> ''),
    CHECK (btrim(updated_by) <> ''),
    CHECK (barcode_type <> 'GTIN' OR barcode ~ '^([0-9]{8}|[0-9]{12}|[0-9]{13}|[0-9]{14})$')
);

CREATE TABLE attribute_definitions (
    id UUID NOT NULL DEFAULT uuidv7(),
    company_id UUID NOT NULL,
    code VARCHAR(64) NOT NULL,
    name VARCHAR(150) NOT NULL,
    description TEXT,
    data_type attribute_data_type NOT NULL,
    unit_of_measure_code VARCHAR(16),
    is_active BOOLEAN NOT NULL DEFAULT true,
    created_at TIMESTAMPTZ NOT NULL,
    created_by VARCHAR(255) NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    updated_by VARCHAR(255) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE (company_id,id),
    UNIQUE (company_id,code),
    CHECK (updated_at >= created_at),
    CHECK (btrim(code) <> ''),
    CHECK (btrim(name) <> ''),
    CHECK (btrim(created_by) <> ''),
    CHECK (btrim(updated_by) <> ''),
    CHECK (unit_of_measure_code IS NULL OR (data_type IN ('INTEGER','DECIMAL') AND btrim(unit_of_measure_code) <> ''))
);

CREATE TABLE attribute_options (
    id UUID NOT NULL DEFAULT uuidv7(),
    company_id UUID NOT NULL,
    attribute_id UUID NOT NULL,
    code VARCHAR(64) NOT NULL,
    label VARCHAR(150) NOT NULL,
    description TEXT,
    sort_order INTEGER NOT NULL DEFAULT 0,
    is_active BOOLEAN NOT NULL DEFAULT true,
    created_at TIMESTAMPTZ NOT NULL,
    created_by VARCHAR(255) NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    updated_by VARCHAR(255) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE (company_id,id),
    UNIQUE (company_id,attribute_id,id),
    UNIQUE (company_id,attribute_id,code),
    CHECK (updated_at >= created_at),
    CHECK (btrim(code) <> ''),
    CHECK (btrim(label) <> ''),
    CHECK (btrim(created_by) <> ''),
    CHECK (btrim(updated_by) <> ''),
    CHECK (sort_order >= 0)
);

CREATE TABLE catalog_item_attributes (
    company_id UUID NOT NULL,
    catalog_item_id UUID NOT NULL,
    attribute_id UUID NOT NULL,
    scope attribute_scope NOT NULL,
    is_required BOOLEAN NOT NULL DEFAULT false,
    is_variant_axis BOOLEAN NOT NULL DEFAULT false,
    sort_order INTEGER NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL,
    created_by VARCHAR(255) NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    updated_by VARCHAR(255) NOT NULL,
    PRIMARY KEY (company_id,catalog_item_id,attribute_id),
    CHECK (updated_at >= created_at),
    CHECK (btrim(created_by) <> ''),
    CHECK (btrim(updated_by) <> ''),
    CHECK (NOT is_variant_axis OR (is_required AND scope = 'VARIANT')),
    CHECK (sort_order >= 0)
);

CREATE TABLE catalog_item_attribute_values (
    company_id UUID NOT NULL,
    catalog_item_id UUID NOT NULL,
    attribute_id UUID NOT NULL,
    text_value TEXT,
    integer_value BIGINT,
    decimal_value DECIMAL(24,8),
    boolean_value BOOLEAN,
    date_value DATE,
    option_id UUID,
    created_at TIMESTAMPTZ NOT NULL,
    created_by VARCHAR(255) NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    updated_by VARCHAR(255) NOT NULL,
    PRIMARY KEY (company_id,catalog_item_id,attribute_id),
    CHECK (updated_at >= created_at),
    CHECK (btrim(created_by) <> ''),
    CHECK (btrim(updated_by) <> ''),
    CHECK (num_nonnulls(text_value, integer_value, decimal_value, boolean_value, date_value, option_id) = 1),
    CHECK (decimal_value <> 'NaN'::numeric)
);

CREATE TABLE catalog_item_attribute_selected_options (
    company_id UUID NOT NULL,
    catalog_item_id UUID NOT NULL,
    attribute_id UUID NOT NULL,
    option_id UUID NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    created_by VARCHAR(255) NOT NULL,
    PRIMARY KEY (company_id,catalog_item_id,attribute_id,option_id),
    CHECK (btrim(created_by) <> '')
);

CREATE TABLE catalog_variant_attribute_values (
    company_id UUID NOT NULL,
    catalog_item_id UUID NOT NULL,
    variant_id UUID NOT NULL,
    attribute_id UUID NOT NULL,
    text_value TEXT,
    integer_value BIGINT,
    decimal_value DECIMAL(24,8),
    boolean_value BOOLEAN,
    date_value DATE,
    option_id UUID,
    created_at TIMESTAMPTZ NOT NULL,
    created_by VARCHAR(255) NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    updated_by VARCHAR(255) NOT NULL,
    PRIMARY KEY (company_id,variant_id,attribute_id),
    CHECK (updated_at >= created_at),
    CHECK (btrim(created_by) <> ''),
    CHECK (btrim(updated_by) <> ''),
    CHECK (num_nonnulls(text_value, integer_value, decimal_value, boolean_value, date_value, option_id) = 1),
    CHECK (decimal_value <> 'NaN'::numeric)
);

CREATE TABLE catalog_variant_attribute_selected_options (
    company_id UUID NOT NULL,
    catalog_item_id UUID NOT NULL,
    variant_id UUID NOT NULL,
    attribute_id UUID NOT NULL,
    option_id UUID NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    created_by VARCHAR(255) NOT NULL,
    PRIMARY KEY (company_id,variant_id,attribute_id,option_id),
    CHECK (btrim(created_by) <> '')
);

CREATE TABLE catalog_item_media (
    id UUID NOT NULL DEFAULT uuidv7(),
    company_id UUID NOT NULL,
    catalog_item_id UUID NOT NULL,
    variant_id UUID,
    media_reference TEXT NOT NULL,
    alt_text VARCHAR(255),
    sort_order INTEGER NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL,
    created_by VARCHAR(255) NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    updated_by VARCHAR(255) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE (company_id,id),
    CHECK (updated_at >= created_at),
    CHECK (btrim(media_reference) <> ''),
    CHECK (btrim(created_by) <> ''),
    CHECK (btrim(updated_by) <> ''),
    CHECK (sort_order >= 0)
);

CREATE TABLE outbox_events (
    id UUID NOT NULL DEFAULT uuidv7(),
    company_id UUID NOT NULL,
    aggregate_id UUID NOT NULL,
    aggregate_type VARCHAR(100) NOT NULL,
    event_type VARCHAR(150) NOT NULL,
    event_version INTEGER NOT NULL DEFAULT 1,
    payload JSONB NOT NULL,
    headers JSONB NOT NULL DEFAULT '{}'::jsonb,
    status outbox_status NOT NULL DEFAULT 'PENDING',
    retry_count INTEGER NOT NULL DEFAULT 0,
    next_attempt_at TIMESTAMPTZ,
    last_error TEXT,
    occurred_at TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    published_at TIMESTAMPTZ,
    PRIMARY KEY (id),
    UNIQUE (company_id,id),
    CHECK (btrim(aggregate_type) <> ''),
    CHECK (btrim(event_type) <> ''),
    CHECK (event_version > 0),
    CHECK (retry_count >= 0),
    CHECK (jsonb_typeof(payload) = 'object'),
    CHECK (jsonb_typeof(headers) = 'object'),
    CHECK ((status = 'PUBLISHED') = (published_at IS NOT NULL)),
    CHECK ((status = 'PENDING') = (next_attempt_at IS NOT NULL)),
    CHECK (published_at >= occurred_at),
    CHECK (updated_at >= created_at)
);

ALTER TABLE catalog_categories ADD FOREIGN KEY (company_id,parent_id) REFERENCES catalog_categories (company_id,id) MATCH SIMPLE ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE catalog_item_categories ADD FOREIGN KEY (company_id,catalog_item_id) REFERENCES catalog_items (company_id,id) MATCH SIMPLE ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE catalog_item_categories ADD FOREIGN KEY (company_id,category_id) REFERENCES catalog_categories (company_id,id) MATCH SIMPLE ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE catalog_item_brands ADD FOREIGN KEY (company_id,catalog_item_id) REFERENCES catalog_items (company_id,id) MATCH SIMPLE ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE catalog_item_brands ADD FOREIGN KEY (company_id,brand_id) REFERENCES catalog_brands (company_id,id) MATCH SIMPLE ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE catalog_item_variants ADD FOREIGN KEY (company_id,catalog_item_id) REFERENCES catalog_items (company_id,id) MATCH SIMPLE ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE catalog_variant_barcodes ADD FOREIGN KEY (company_id,variant_id) REFERENCES catalog_item_variants (company_id,id) MATCH SIMPLE ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE attribute_options ADD FOREIGN KEY (company_id,attribute_id) REFERENCES attribute_definitions (company_id,id) MATCH SIMPLE ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE catalog_item_attributes ADD FOREIGN KEY (company_id,catalog_item_id) REFERENCES catalog_items (company_id,id) MATCH SIMPLE ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE catalog_item_attributes ADD FOREIGN KEY (company_id,attribute_id) REFERENCES attribute_definitions (company_id,id) MATCH SIMPLE ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE catalog_item_attribute_values ADD FOREIGN KEY (company_id,catalog_item_id,attribute_id) REFERENCES catalog_item_attributes (company_id,catalog_item_id,attribute_id) MATCH SIMPLE ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE catalog_item_attribute_values ADD FOREIGN KEY (company_id,attribute_id,option_id) REFERENCES attribute_options (company_id,attribute_id,id) MATCH SIMPLE ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE catalog_item_attribute_selected_options ADD FOREIGN KEY (company_id,catalog_item_id,attribute_id) REFERENCES catalog_item_attributes (company_id,catalog_item_id,attribute_id) MATCH SIMPLE ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE catalog_item_attribute_selected_options ADD FOREIGN KEY (company_id,attribute_id,option_id) REFERENCES attribute_options (company_id,attribute_id,id) MATCH SIMPLE ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE catalog_variant_attribute_values ADD FOREIGN KEY (company_id,catalog_item_id,attribute_id) REFERENCES catalog_item_attributes (company_id,catalog_item_id,attribute_id) MATCH SIMPLE ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE catalog_variant_attribute_values ADD FOREIGN KEY (company_id,attribute_id,option_id) REFERENCES attribute_options (company_id,attribute_id,id) MATCH SIMPLE ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE catalog_variant_attribute_values ADD FOREIGN KEY (company_id,catalog_item_id,variant_id) REFERENCES catalog_item_variants (company_id,catalog_item_id,id) MATCH SIMPLE ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE catalog_variant_attribute_selected_options ADD FOREIGN KEY (company_id,catalog_item_id,attribute_id) REFERENCES catalog_item_attributes (company_id,catalog_item_id,attribute_id) MATCH SIMPLE ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE catalog_variant_attribute_selected_options ADD FOREIGN KEY (company_id,attribute_id,option_id) REFERENCES attribute_options (company_id,attribute_id,id) MATCH SIMPLE ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE catalog_variant_attribute_selected_options ADD FOREIGN KEY (company_id,catalog_item_id,variant_id) REFERENCES catalog_item_variants (company_id,catalog_item_id,id) MATCH SIMPLE ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE catalog_item_media ADD FOREIGN KEY (company_id,catalog_item_id) REFERENCES catalog_items (company_id,id) MATCH SIMPLE ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE catalog_item_media ADD FOREIGN KEY (company_id,catalog_item_id,variant_id) REFERENCES catalog_item_variants (company_id,catalog_item_id,id) MATCH SIMPLE ON DELETE RESTRICT ON UPDATE RESTRICT;

CREATE UNIQUE INDEX ON catalog_brands (company_id, lower(btrim(name)));

CREATE UNIQUE INDEX ON attribute_options (company_id, attribute_id, lower(btrim(label)));

CREATE INDEX ON catalog_item_categories (company_id,category_id);

CREATE INDEX ON catalog_item_brands (company_id,brand_id);

CREATE INDEX ON catalog_item_attribute_values (company_id,attribute_id,option_id);

CREATE INDEX ON catalog_item_attribute_selected_options (company_id,attribute_id,option_id);

CREATE INDEX ON catalog_variant_attribute_values (company_id,attribute_id,option_id);

CREATE INDEX ON catalog_variant_attribute_selected_options (company_id,attribute_id,option_id);

CREATE INDEX ON catalog_items (company_id,status,item_type,name);

CREATE INDEX ON catalog_categories (company_id,parent_id);

CREATE INDEX ON catalog_item_variants (company_id,status,unit_of_measure_code);

CREATE INDEX ON catalog_variant_barcodes (company_id,variant_id);

CREATE INDEX ON catalog_item_attributes (company_id,attribute_id,scope);

CREATE INDEX ON catalog_item_media (company_id,catalog_item_id,variant_id,sort_order);

CREATE INDEX ON outbox_events (company_id,aggregate_id,occurred_at);

CREATE INDEX ON outbox_events (next_attempt_at,id) WHERE status = 'PENDING';
