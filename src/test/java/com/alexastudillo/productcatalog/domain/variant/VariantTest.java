package com.alexastudillo.productcatalog.domain.variant;

import com.alexastudillo.productcatalog.domain.*;
import com.alexastudillo.productcatalog.domain.attribute.AttributeValue;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class VariantTest {
    @Test void combinationHashIsDeterministicCanonicalAndIndependentOfSkuAndName() {
        var a=new UUID(0,1);var b=new UUID(0,2);
        var first=new LinkedHashMap<UUID,AttributeValue>();first.put(a,new AttributeValue.TextValue("red"));first.put(b,new AttributeValue.IntegerValue(42));
        var second=new LinkedHashMap<UUID,AttributeValue>();second.put(b,new AttributeValue.IntegerValue(42));second.put(a,new AttributeValue.TextValue("red"));
        var details=new VariantDetails("SKU","Name","EA",new BigDecimal("0.50"),"KGM");
        var other=new VariantDetails("OTHER",null,"EA",new BigDecimal("0.500"),"KGM");
        var hash=CombinationKey.compute(details,first);
        assertTrue(hash.matches("[0-9a-f]{64}"));
        assertEquals(hash,CombinationKey.compute(other,second));
        assertNotEquals(hash,CombinationKey.compute(new VariantDetails("SKU",null,"EA",new BigDecimal("0.5"),"LBR"),second));
        assertNotEquals(hash,CombinationKey.compute(details,Map.of(a,new AttributeValue.TextValue("blue"),b,new AttributeValue.IntegerValue(42))));
    }
    @Test void commercialPresentationRequiresPositiveExactPairedValues() {
        assertThrows(DomainViolation.class,()->new VariantDetails("SKU",null,"EA",BigDecimal.ZERO,"KGM"));
        assertThrows(DomainViolation.class,()->new VariantDetails("SKU",null,"EA",new BigDecimal("0.123456789"),"KGM"));
        assertThrows(DomainViolation.class,()->new VariantDetails("SKU",null,"EA",BigDecimal.ONE,null));
        assertDoesNotThrow(()->new VariantDetails("SKU",null,"KGM",null,null));
    }
    @Test void skuAndPresentationIdentityAreImmutableAfterDraft() {
        var now=Instant.parse("2026-01-01T00:00:00Z");
        var value=CatalogVariant.create(new UUID(0,1),new CompanyId(new UUID(0,2)),new UUID(0,3),
                new VariantDetails("SKU",null,"EA",null,null),Map.of(),"actor",now);
        assertEquals(CatalogStatus.DRAFT,value.status());
        var active=new CatalogVariant(value.id(),value.company(),value.itemId(),value.details(),value.combinationKey(),CatalogStatus.ACTIVE,value.audit());
        assertThrows(DomainViolation.class,()->active.update(new VariantDetails("NEW",null,"EA",null,null),Map.of(),"actor",now));
        assertThrows(DomainViolation.class,()->active.update(new VariantDetails("SKU",null,"KGM",null,null),Map.of(),"actor",now));
        assertEquals(active.combinationKey(),active.update(new VariantDetails("SKU","Changed","EA",null,null),Map.of(),"actor",now.plusSeconds(1)).combinationKey());
    }
}
