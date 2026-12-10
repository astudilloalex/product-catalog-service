package com.alexastudillo.productcatalog.application.value;

import com.alexastudillo.productcatalog.domain.CompanyId;
import com.alexastudillo.productcatalog.domain.attribute.StoredAttributeValue;
import io.smallrye.mutiny.Uni;
import java.util.*;

public interface ItemValueRepository {
    Uni<List<StoredAttributeValue>> values(CompanyId company,UUID itemId);
    Uni<Optional<StoredAttributeValue>> value(CompanyId company,UUID itemId,UUID attributeId);
    Uni<Void> apply(CompanyId company,UUID itemId,StoredAttributeValue before,StoredAttributeValue after);
}
