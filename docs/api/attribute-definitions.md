# Typed attribute definitions and options

Company-scoped definitions use POST `/api/v1/attribute-definitions/create`,
GET `/api/v1/attribute-definitions/list` and
`/api/v1/attribute-definitions/get/{attributeId}`, PATCH
`/api/v1/attribute-definitions/update/{attributeId}`, and POST
`/api/v1/attribute-definitions/activate/{attributeId}` or
`/api/v1/attribute-definitions/deactivate/{attributeId}`.
The seven data types are TEXT, INTEGER, DECIMAL, BOOLEAN, DATE, SINGLE_SELECT
and MULTI_SELECT. Optional unitOfMeasureCode is allowed only for INTEGER
and DECIMAL. Units are validated through the measurement reference port
before a write transaction. Existing reads and descriptive edits do not
require the provider. Unknown/inactive units return 400; provider outages
return 503; invalid provider replies return 502.

Code is trimmed, case-sensitive and unique per company; names are trimmed.
Optional description and numeric unit may be explicitly cleared with null.
Type can change only while no options or item configurations exist. The
conservative unit rule prohibits unit changes once configured, preventing
reinterpretation of numeric values. A definition's descriptive fields remain
editable. New units are validated outside the transaction, then the latest
state and dependencies are rechecked under the company attribute advisory
lock (namespace 42107); a concurrently changed validation requirement returns
409 ATTRIBUTE_CHANGED_RETRY. All later item configuration/value mutations
must acquire this lock before locking item/variant rows.

Options use POST `/api/v1/attribute-options/create` (required attributeId in
JSON), GET `/api/v1/attribute-options/list?attributeId={attributeId}` and
`/api/v1/attribute-options/get/{attributeId}/{optionId}`, PATCH
`/api/v1/attribute-options/update/{attributeId}/{optionId}`, and POST
`/api/v1/attribute-options/activate/{attributeId}/{optionId}` or
`/api/v1/attribute-options/deactivate/{attributeId}/{optionId}`.
Only active select definitions
permit new options. Codes are trimmed and unique within company+attribute;
labels are trimmed and unique case-insensitively. Sort order defaults to 0
and cannot be negative. List orders by sortOrder, code, ID. Deactivation
does not cascade and historical definitions/options remain resolvable.
Applications must reject inactive definitions/options for new assignments.
There is no physical deletion or generic metadata engine.

All effective definition and option creates, updates and status changes
emit versioned attribute/attribute-option events with before/after snapshots
through the atomic outbox hook. No-op PATCH/status command preserves audit
and emits nothing. List definitions filters code, name, dataType and isActive;
options filter code and isActive. All lists use bounded stable pagination.
