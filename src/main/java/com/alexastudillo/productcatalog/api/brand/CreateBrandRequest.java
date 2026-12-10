package com.alexastudillo.productcatalog.api.brand;
import com.alexastudillo.productcatalog.domain.brand.BrandDetails;
import jakarta.validation.constraints.NotBlank;

public record CreateBrandRequest(@NotBlank String code,@NotBlank String name,String description,String logoReference,String websiteUrl) {
    BrandDetails toDomain() { return new BrandDetails(code,name,description,logoReference,websiteUrl); }
}
