package com.alexastudillo.productcatalog.application.lifecycle;

import com.alexastudillo.productcatalog.application.CatalogException;
import com.alexastudillo.productcatalog.application.attribute.AttributeRepository;
import com.alexastudillo.productcatalog.application.configuration.ConfigurationRepository;
import com.alexastudillo.productcatalog.application.value.ItemValueRepository;
import com.alexastudillo.productcatalog.application.variant.*;
import com.alexastudillo.productcatalog.domain.CompanyId;
import com.alexastudillo.productcatalog.domain.attribute.*;
import com.alexastudillo.productcatalog.domain.item.CatalogItem;
import com.alexastudillo.productcatalog.domain.lifecycle.ActivationRules;
import com.alexastudillo.productcatalog.domain.variant.CatalogVariant;
import io.smallrye.mutiny.*;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import java.util.*;

@ApplicationScoped
public class ActivationValidator {
    @Inject ConfigurationRepository configurations;
    @Inject AttributeRepository attributes;
    @Inject ItemValueRepository itemValues;
    @Inject VariantValueRepository variantValues;

    private record Context(Map<UUID,ConfigurationDetails> configs,Map<UUID,AttributeDataType> types) {}

    public Uni<Void> item(CatalogItem item,List<CatalogVariant> activeVariants) {
        ActivationRules.requireActiveVariantCount(activeVariants.size());
        return load(item.company(),item.id()).chain(context -> itemValues.values(item.company(),item.id())
                .invoke(values -> ActivationRules.requireValues(context.configs(),context.types(),valueMap(values),AttributeScope.ITEM))
                .chain(() -> Multi.createFrom().iterable(activeVariants).onItem().transformToUniAndConcatenate(variant ->
                        checkVariant(variant,context).replaceWith(variant.id())).collect().asList())).replaceWithVoid();
    }
    public Uni<Void> variant(CatalogVariant variant) {
        return load(variant.company(),variant.itemId()).chain(context -> checkVariant(variant,context));
    }
    private Uni<Void> checkVariant(CatalogVariant variant,Context context) {
        return variantValues.values(VariantValueKey.from(variant)).invoke(stored -> {
            var values=valueMap(stored);
            ActivationRules.requireValues(context.configs(),context.types(),values,AttributeScope.VARIANT);
            ActivationRules.requireIdentity(variant,context.configs(),values);
        }).replaceWithVoid();
    }
    private Uni<Context> load(CompanyId company,UUID item) {
        return configurations.configurations(company,item).chain(values -> {
            var configs=new TreeMap<UUID,ConfigurationDetails>();values.forEach(value -> configs.put(value.attributeId(),value.details()));
            return attributes.findByIds(company,configs.keySet()).map(definitions -> {
                var types=new TreeMap<UUID,AttributeDataType>();definitions.forEach(value -> types.put(value.id(),value.details().dataType()));
                if(!types.keySet().equals(configs.keySet())) throw CatalogException.conflict("INVALID_STORED_CONFIGURATION");
                return new Context(configs,types);
            });
        });
    }
    private Map<UUID,AttributeValue> valueMap(List<StoredAttributeValue> stored) {
        var result=new TreeMap<UUID,AttributeValue>();stored.forEach(value -> result.put(value.attributeId(),value.value()));return result;
    }
}
