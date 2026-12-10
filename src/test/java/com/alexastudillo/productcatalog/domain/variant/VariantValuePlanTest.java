package com.alexastudillo.productcatalog.domain.variant;

import com.alexastudillo.productcatalog.domain.*;
import com.alexastudillo.productcatalog.domain.attribute.*;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class VariantValuePlanTest {
    @Test void axisMustNeverClearAndCanOnlyChangeInDraft() {
        var config=new ConfigurationDetails(AttributeScope.VARIANT,true,true,0);
        var before=new AttributeValue.TextValue("red");var after=new AttributeValue.TextValue("blue");
        assertThrows(DomainViolation.class,()->VariantValueRules.validate(config,CatalogStatus.DRAFT,before,null));
        assertThrows(DomainViolation.class,()->VariantValueRules.validate(config,CatalogStatus.ACTIVE,before,after));
        assertThrows(DomainViolation.class,()->VariantValueRules.validate(config,CatalogStatus.INACTIVE,before,after));
        assertDoesNotThrow(()->VariantValueRules.validate(config,CatalogStatus.ACTIVE,before,before));
        assertDoesNotThrow(()->VariantValueRules.validate(config,CatalogStatus.DRAFT,before,after));
    }
    @Test void finalAxisMapUsesAllChangesBeforeHashing() {
        var a=new UUID(0,1);var b=new UUID(0,2);
        var previous=Map.<UUID,AttributeValue>of(a,new AttributeValue.TextValue("red"),b,new AttributeValue.TextValue("small"));
        var changed=Map.<UUID,AttributeValue>of(a,new AttributeValue.TextValue("blue"),b,new AttributeValue.TextValue("large"));
        var finalAxes=VariantValueRules.finalAxes(Set.of(a,b),previous,changed);
        assertEquals(changed,finalAxes);
        assertThrows(DomainViolation.class,()->VariantValueRules.finalAxes(Set.of(a,b),Map.of(a,new AttributeValue.TextValue("red")),Map.of()));
    }
}
