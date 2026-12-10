package com.alexastudillo.productcatalog.domain.attribute;

import com.alexastudillo.productcatalog.domain.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ConfigurationTest {
    private static final ConfigurationFacts EMPTY=new ConfigurationFacts(false,false,false,false,false);
    @Test void axisRequiresVariantScopeRequiredAndNotMultiSelect() {
        assertThrows(DomainViolation.class,()->new ConfigurationDetails(AttributeScope.ITEM,true,true,0));
        assertThrows(DomainViolation.class,()->new ConfigurationDetails(AttributeScope.VARIANT,false,true,0));
        var axis=new ConfigurationDetails(AttributeScope.VARIANT,true,true,0);
        assertThrows(DomainViolation.class,()->ConfigurationRules.validate(null,axis,AttributeDataType.MULTI_SELECT,CatalogStatus.DRAFT,EMPTY));
        assertDoesNotThrow(()->ConfigurationRules.validate(null,axis,AttributeDataType.SINGLE_SELECT,CatalogStatus.DRAFT,EMPTY));
    }
    @Test void storedValuesAndVariantIdentityConstrainReconfiguration() {
        var original=new ConfigurationDetails(AttributeScope.ITEM,false,false,0);
        var changed=new ConfigurationDetails(AttributeScope.VARIANT,false,false,0);
        assertThrows(DomainViolation.class,()->ConfigurationRules.validate(original,changed,AttributeDataType.TEXT,CatalogStatus.DRAFT,
                new ConfigurationFacts(true,false,false,true,false)));
        var axis=new ConfigurationDetails(AttributeScope.VARIANT,true,true,0);
        assertThrows(DomainViolation.class,()->ConfigurationRules.validate(null,axis,AttributeDataType.TEXT,CatalogStatus.DRAFT,
                new ConfigurationFacts(false,true,false,false,false)));
    }
    @Test void cannotIntroduceMissingRequirementsOnActiveItemOrVariant() {
        var itemRequired=new ConfigurationDetails(AttributeScope.ITEM,true,false,0);
        assertThrows(DomainViolation.class,()->ConfigurationRules.validate(null,itemRequired,AttributeDataType.TEXT,CatalogStatus.ACTIVE,EMPTY));
        var variantRequired=new ConfigurationDetails(AttributeScope.VARIANT,true,false,0);
        assertThrows(DomainViolation.class,()->ConfigurationRules.validate(null,variantRequired,AttributeDataType.TEXT,CatalogStatus.DRAFT,
                new ConfigurationFacts(false,true,true,false,true)));
    }
}
