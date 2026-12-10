package com.alexastudillo.productcatalog.api.value;

import com.alexastudillo.productcatalog.api.ApiInputs;
import com.alexastudillo.productcatalog.application.CatalogException;
import com.alexastudillo.productcatalog.domain.attribute.*;
import com.fasterxml.jackson.databind.JsonNode;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.*;

public record AttributeValueInput(@NotNull AttributeDataType type,@NotNull JsonNode value) {
    public AttributeValue toDomain() {
        if (type==null || value==null || value.isNull()) throw invalid();
        return switch (type) {
            case TEXT -> new AttributeValue.TextValue(text());
            case INTEGER -> integer();
            case DECIMAL -> decimal();
            case BOOLEAN -> bool();
            case DATE -> date();
            case SINGLE_SELECT -> new AttributeValue.SingleSelect(ApiInputs.uuid(text(),"INVALID_OPTION_ID"));
            case MULTI_SELECT -> multi();
        };
    }
    private String text() {
        if (!value.isTextual()) throw invalid();
        return value.textValue();
    }
    private AttributeValue integer() {
        if (!value.isIntegralNumber() || !value.canConvertToLong()) throw invalid();
        return new AttributeValue.IntegerValue(value.longValue());
    }
    private AttributeValue decimal() {
        if (!value.isNumber()) throw invalid();
        return new AttributeValue.DecimalValue(value.decimalValue());
    }
    private AttributeValue bool() {
        if (!value.isBoolean()) throw invalid();
        return new AttributeValue.BooleanValue(value.booleanValue());
    }
    private AttributeValue date() {
        try {
            var text=text();
            if (!text.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}")) throw invalid();
            return new AttributeValue.DateValue(LocalDate.parse(text));
        } catch (DateTimeParseException error) { throw invalid(); }
    }
    private AttributeValue multi() {
        if (!value.isArray() || value.size()>1000) throw invalid();
        var ids=new ArrayList<UUID>();
        for (var entry:value) {
            if (!entry.isTextual()) throw invalid();
            ids.add(ApiInputs.uuid(entry.textValue(),"INVALID_OPTION_ID"));
        }
        return AttributeValue.MultiSelect.from(ids);
    }
    private CatalogException invalid() { return CatalogException.invalid("INVALID_ATTRIBUTE_VALUE"); }
}
