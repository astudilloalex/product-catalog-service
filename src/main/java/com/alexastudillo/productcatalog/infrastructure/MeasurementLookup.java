package com.alexastudillo.productcatalog.infrastructure;

import com.alexastudillo.productcatalog.application.CatalogException;
import com.alexastudillo.productcatalog.application.CodePolicy;
import com.alexastudillo.productcatalog.application.RequestContext;
import java.util.regex.Pattern;

record MeasurementLookup(String code, String processId, String actor) {
    static final String SYSTEM = "CORE";
    private static final Pattern CORE_CODE = Pattern.compile("[A-Za-z0-9_][A-Za-z0-9_.-]{0,15}");

    static MeasurementLookup from(String code, RequestContext context) {
        var normalized = CodePolicy.normalize(code, 16);
        if (!CORE_CODE.matcher(normalized).matches()) throw CatalogException.invalid("INVALID_UNIT_CODE");
        var actor = context.actor();
        if (actor.contains(",") || actor.codePointCount(0, actor.length()) > 128
                || actor.codePoints().allMatch(Character::isSpaceChar)) {
            throw CatalogException.invalid("INVALID_USER_ID");
        }
        return new MeasurementLookup(normalized, context.processId().toString(), actor);
    }
}
