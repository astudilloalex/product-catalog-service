package com.alexastudillo.productcatalog.api.media;

import com.alexastudillo.productcatalog.application.PatchField;
import com.alexastudillo.productcatalog.application.media.MediaPatch;
import com.fasterxml.jackson.annotation.JsonSetter;

public class PatchMediaRequest {
    private PatchField<String> reference=PatchField.omitted(),altText=PatchField.omitted();
    private PatchField<Integer> sortOrder=PatchField.omitted();
    @JsonSetter("mediaReference") public void setReference(String value) { reference=PatchField.of(value); }
    @JsonSetter public void setAltText(String value) { altText=PatchField.of(value); }
    @JsonSetter public void setSortOrder(Integer value) { sortOrder=PatchField.of(value); }
    MediaPatch toCommand() { return new MediaPatch(reference,altText,sortOrder); }
}
