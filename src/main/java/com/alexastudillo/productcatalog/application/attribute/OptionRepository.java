package com.alexastudillo.productcatalog.application.attribute;

import com.alexastudillo.productcatalog.application.*;
import com.alexastudillo.productcatalog.domain.CompanyId;
import com.alexastudillo.productcatalog.domain.attribute.AttributeOption;
import io.smallrye.mutiny.Uni;
import java.util.*;

public interface OptionRepository {
    Uni<AttributeOption> insert(AttributeOption option);
    Uni<AttributeOption> update(AttributeOption option);
    Uni<Optional<AttributeOption>> find(CompanyId company,UUID attributeId,UUID optionId);
    Uni<PageResult<AttributeOption>> list(CompanyId company,UUID attributeId,Boolean active,String code,PageRequest page);
}
