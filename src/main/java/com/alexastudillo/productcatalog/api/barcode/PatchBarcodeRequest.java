package com.alexastudillo.productcatalog.api.barcode;

import com.alexastudillo.productcatalog.application.CatalogException;
import com.fasterxml.jackson.annotation.JsonSetter;

public class PatchBarcodeRequest {
    private Boolean active;
    @JsonSetter("isActive") public void setActive(Boolean value) {
        if(value==null) throw CatalogException.invalid("INVALID_BARCODE_STATUS");
        active=value;
    }
    Boolean desired() { return active; }
}
