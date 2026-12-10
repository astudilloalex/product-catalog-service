package com.alexastudillo.productcatalog.api.category;

import com.alexastudillo.productcatalog.api.ApiInputs;
import com.alexastudillo.productcatalog.domain.category.CategoryDetails;
import jakarta.validation.constraints.NotBlank;

public record CreateCategoryRequest(@NotBlank String code,@NotBlank String name,String description,String parentId,Integer sortOrder) {
    CategoryDetails toDomain() {
        return new CategoryDetails(code,name,description,ApiInputs.optionalUuid(parentId,"INVALID_PARENT_ID"),sortOrder==null?0:sortOrder);
    }
}
