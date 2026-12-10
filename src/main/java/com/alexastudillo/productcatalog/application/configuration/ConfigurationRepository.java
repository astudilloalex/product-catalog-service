package com.alexastudillo.productcatalog.application.configuration;

import com.alexastudillo.productcatalog.domain.CompanyId;
import com.alexastudillo.productcatalog.domain.attribute.*;
import io.smallrye.mutiny.Uni;
import java.util.*;

public interface ConfigurationRepository {
    Uni<List<ItemAttributeConfiguration>> configurations(CompanyId company,UUID itemId);
    Uni<Optional<ItemAttributeConfiguration>> configuration(CompanyId company,UUID itemId,UUID attributeId);
    Uni<ItemAttributeConfiguration> insert(ItemAttributeConfiguration configuration);
    Uni<ItemAttributeConfiguration> update(ItemAttributeConfiguration configuration);
    Uni<Void> remove(CompanyId company,UUID itemId,UUID attributeId);
    Uni<ConfigurationFacts> facts(CompanyId company,UUID itemId,UUID attributeId);
}
