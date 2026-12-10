package com.alexastudillo.productcatalog.application.attribute;

import com.alexastudillo.productcatalog.application.*;
import com.alexastudillo.productcatalog.domain.CompanyId;
import com.alexastudillo.productcatalog.domain.attribute.*;
import io.smallrye.mutiny.Uni;
import java.util.*;

public interface AttributeRepository {
    record Filters(String code,String name,AttributeDataType dataType,Boolean active) {}
    record References(boolean configured,boolean options) {}
    /** All definition, option and dependent configuration/value mutations acquire this lock first. */
    Uni<Void> lockCatalog(CompanyId company);
    Uni<AttributeDefinition> insert(AttributeDefinition attribute);
    Uni<AttributeDefinition> update(AttributeDefinition attribute);
    Uni<Optional<AttributeDefinition>> find(CompanyId company,UUID id);
    Uni<List<AttributeDefinition>> findByIds(CompanyId company,Set<UUID> ids);
    Uni<PageResult<AttributeDefinition>> list(CompanyId company,Filters filters,PageRequest page);
    Uni<References> references(CompanyId company,UUID attributeId);
}
