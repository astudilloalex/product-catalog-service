package com.alexastudillo.productcatalog.application.attribute;
import com.alexastudillo.productcatalog.application.PatchField;
import com.alexastudillo.productcatalog.domain.attribute.*;

public record AttributePatch(PatchField<String> code,PatchField<String> name,PatchField<String> description,
                             PatchField<AttributeDataType> dataType,PatchField<String> unitOfMeasureCode) {
    public AttributeDetails apply(AttributeDetails existing) {
        return new AttributeDetails(code.orElse(existing.code()),name.orElse(existing.name()),description.orElse(existing.description()),
                dataType.orElse(existing.dataType()),unitOfMeasureCode.orElse(existing.unitOfMeasureCode()));
    }
}
