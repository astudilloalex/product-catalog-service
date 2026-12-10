package com.alexastudillo.productcatalog.domain.lifecycle;

import com.alexastudillo.productcatalog.domain.*;
import com.alexastudillo.productcatalog.domain.attribute.*;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class LifecycleRulesTest {
    @Test void transitionMatrixIsExhaustive() {
        var allowed=Map.of(CatalogStatus.DRAFT,Set.of(CatalogStatus.DRAFT,CatalogStatus.ACTIVE,CatalogStatus.ARCHIVED),
                CatalogStatus.ACTIVE,Set.of(CatalogStatus.ACTIVE,CatalogStatus.INACTIVE,CatalogStatus.ARCHIVED),
                CatalogStatus.INACTIVE,Set.of(CatalogStatus.INACTIVE,CatalogStatus.ACTIVE,CatalogStatus.ARCHIVED),
                CatalogStatus.ARCHIVED,Set.of(CatalogStatus.ARCHIVED));
        for(var current:CatalogStatus.values()) for(var target:CatalogStatus.values()) {
            if(allowed.get(current).contains(target)) assertDoesNotThrow(()->LifecycleRules.requireTransition(current,target));
            else assertThrows(DomainViolation.class,()->LifecycleRules.requireTransition(current,target));
        }
    }
    @Test void liveItemCannotLoseLastActiveVariant() {
        assertThrows(DomainViolation.class,()->LifecycleRules.preventLastActiveVariant(CatalogStatus.ACTIVE,CatalogStatus.ACTIVE,CatalogStatus.INACTIVE,1));
        assertDoesNotThrow(()->LifecycleRules.preventLastActiveVariant(CatalogStatus.ACTIVE,CatalogStatus.ACTIVE,CatalogStatus.ARCHIVED,2));
        assertDoesNotThrow(()->LifecycleRules.preventLastActiveVariant(CatalogStatus.INACTIVE,CatalogStatus.ACTIVE,CatalogStatus.INACTIVE,1));
        assertTrue(LifecycleRules.effectiveAvailability(CatalogStatus.ACTIVE,CatalogStatus.ACTIVE));
        assertFalse(LifecycleRules.effectiveAvailability(CatalogStatus.ARCHIVED,CatalogStatus.ACTIVE));
    }
    @Test void requiredValuesAndAxisIdentityAreValidated() {
        var id=new UUID(0,1);
        var config=new ConfigurationDetails(AttributeScope.ITEM,true,false,0);
        assertThrows(DomainViolation.class,()->ActivationRules.requireValues(Map.of(id,config),Map.of(id,AttributeDataType.BOOLEAN),Map.of(),AttributeScope.ITEM));
        assertDoesNotThrow(()->ActivationRules.requireValues(Map.of(id,config),Map.of(id,AttributeDataType.BOOLEAN),
                Map.of(id,new AttributeValue.BooleanValue(false)),AttributeScope.ITEM));
    }
}
