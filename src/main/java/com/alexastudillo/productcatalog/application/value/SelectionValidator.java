package com.alexastudillo.productcatalog.application.value;

import com.alexastudillo.productcatalog.application.CatalogException;
import com.alexastudillo.productcatalog.application.attribute.OptionRepository;
import com.alexastudillo.productcatalog.domain.CompanyId;
import com.alexastudillo.productcatalog.domain.attribute.*;
import io.smallrye.mutiny.*;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import java.util.UUID;

@ApplicationScoped
public class SelectionValidator {
    @Inject OptionRepository options;
    /** Only new selections require an active option. Existing references remain historical. */
    public Uni<Void> validate(CompanyId company,UUID attributeId,AttributeValue previous,AttributeValue desired) {
        return Multi.createFrom().iterable(AttributeValueValidator.newOptions(previous,desired))
                .onItem().transformToUniAndConcatenate(id -> options.find(company,attributeId,id).invoke(value -> {
                    var option=value.orElseThrow(CatalogException::notFound);
                    if (!option.active()) throw CatalogException.conflict("INACTIVE_ATTRIBUTE_OPTION");
                })).collect().asList().replaceWithVoid();
    }
}
