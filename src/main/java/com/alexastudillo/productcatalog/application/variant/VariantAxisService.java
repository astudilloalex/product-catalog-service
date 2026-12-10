package com.alexastudillo.productcatalog.application.variant;

import com.alexastudillo.productcatalog.application.*;
import com.alexastudillo.productcatalog.application.attribute.AttributeRepository;
import com.alexastudillo.productcatalog.application.configuration.ConfigurationRepository;
import com.alexastudillo.productcatalog.application.value.SelectionValidator;
import com.alexastudillo.productcatalog.domain.CompanyId;
import com.alexastudillo.productcatalog.domain.attribute.*;
import io.smallrye.mutiny.*;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import java.util.*;

@ApplicationScoped
public class VariantAxisService {
    @Inject ConfigurationRepository configurations;
    @Inject AttributeRepository attributes;
    @Inject SelectionValidator selections;
    @Inject VariantValueRepository values;
    @Inject RequestContext context;
    @Inject Clock clock;

    public Uni<Void> validateCreation(CompanyId company,UUID itemId,Map<UUID,AttributeValue> supplied) {
        return axes(company,itemId).chain(expected -> {
            if (!expected.equals(supplied.keySet())) throw CatalogException.invalid("VARIANT_AXES_MISMATCH");
            return Multi.createFrom().iterable(expected).onItem().transformToUniAndConcatenate(id ->
                    validateAxis(company,id,supplied.get(id))).collect().asList().replaceWithVoid();
        });
    }
    private Uni<UUID> validateAxis(CompanyId company,UUID attributeId,AttributeValue value) {
        return attributes.find(company,attributeId).chain(found -> {
            var definition=found.orElseThrow(CatalogException::notFound);
            if (!definition.active()) throw CatalogException.conflict("INACTIVE_ATTRIBUTE");
            AttributeValueValidator.requireType(definition.details().dataType(),value);
            if (value==null || value instanceof AttributeValue.MultiSelect) throw CatalogException.invalid("INVALID_AXIS_VALUE");
            return selections.validate(company,attributeId,null,value).replaceWith(attributeId);
        });
    }
    public Uni<Void> writeCreation(VariantValueKey key,Map<UUID,AttributeValue> axes) {
        var now=clock.now();var actor=context.actor();
        return Multi.createFrom().iterable(axes.entrySet()).onItem().transformToUniAndConcatenate(entry ->
                values.apply(key,null,StoredAttributeValue.change(entry.getKey(),null,entry.getValue(),actor,now)).replaceWith(entry.getKey()))
                .collect().asList().replaceWithVoid();
    }
    public Uni<Map<UUID,AttributeValue>> currentAxes(VariantValueKey key) {
        return axes(key.company(),key.itemId()).chain(expected -> values.values(key).map(stored -> {
            var result=new TreeMap<UUID,AttributeValue>();
            stored.forEach(value -> { if(expected.contains(value.attributeId())) result.put(value.attributeId(),value.value()); });
            if (!result.keySet().equals(expected)) throw CatalogException.conflict("VARIANT_AXES_INCOMPLETE");
            return Map.copyOf(result);
        }));
    }
    private Uni<Set<UUID>> axes(CompanyId company,UUID itemId) {
        return configurations.configurations(company,itemId).map(configs -> {
            var result=new TreeSet<UUID>();
            configs.stream().filter(config -> config.details().variantAxis()).forEach(config -> result.add(config.attributeId()));
            return result;
        });
    }
}
