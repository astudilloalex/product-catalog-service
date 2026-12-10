package com.alexastudillo.productcatalog.api;

import com.alexastudillo.productcatalog.application.*;
import java.util.UUID;

public final class ApiInputs {
    private ApiInputs() {}
    public static UUID uuid(String value,String errorCode) {
        try {
            var id=UUID.fromString(value);
            if (id.toString().equals(value)) return id;
        } catch (IllegalArgumentException | NullPointerException ignored) { }
        throw CatalogException.invalid(errorCode);
    }
    public static UUID optionalUuid(String value,String errorCode) {
        return value==null ? null : uuid(value,errorCode);
    }
    public static PageRequest page(String page,String limit) {
        try { return new PageRequest(Integer.parseInt(page),Integer.parseInt(limit)); }
        catch (NumberFormatException error) { throw CatalogException.invalid("INVALID_PAGINATION"); }
    }
    public static Boolean optionalBoolean(String value,String errorCode) {
        if (value==null) return null;
        if (value.equals("true")) return true;
        if (value.equals("false")) return false;
        throw CatalogException.invalid(errorCode);
    }
}
