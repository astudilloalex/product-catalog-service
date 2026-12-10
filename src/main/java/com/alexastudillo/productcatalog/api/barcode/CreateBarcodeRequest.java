package com.alexastudillo.productcatalog.api.barcode;

import com.alexastudillo.productcatalog.domain.barcode.*;
import jakarta.validation.constraints.*;

public record CreateBarcodeRequest(@NotBlank String itemId,@NotBlank String variantId,@NotBlank String barcode,@NotNull BarcodeType barcodeType) {
    BarcodeIdentity toDomain() { return new BarcodeIdentity(barcode,barcodeType); }
}
