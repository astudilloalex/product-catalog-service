package com.alexastudillo.productcatalog.domain.attribute;

import com.alexastudillo.productcatalog.domain.*;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class AttributeValueTest {
    @Test void exactDecimalRepresentationsAreCanonicalAndNeverRounded() {
        var first=new AttributeValue.DecimalValue(new BigDecimal("1234567890123456.12345678"));
        assertEquals(new BigDecimal("1234567890123456.12345678"),first.value());
        assertEquals(new AttributeValue.DecimalValue(new BigDecimal("1.0")),new AttributeValue.DecimalValue(new BigDecimal("1.00000000")));
        assertThrows(DomainViolation.class,()->new AttributeValue.DecimalValue(new BigDecimal("1.000000001")));
        assertThrows(DomainViolation.class,()->new AttributeValue.DecimalValue(new BigDecimal("10000000000000000")));
    }
    @Test void zeroFalseAndDateArePresentAndTyped() {
        assertEquals(AttributeDataType.INTEGER,new AttributeValue.IntegerValue(0).type());
        assertEquals(AttributeDataType.BOOLEAN,new AttributeValue.BooleanValue(false).type());
        assertEquals(AttributeDataType.DATE,new AttributeValue.DateValue(LocalDate.parse("2026-01-01")).type());
        assertThrows(DomainViolation.class,()->AttributeValueValidator.requireType(AttributeDataType.INTEGER,new AttributeValue.BooleanValue(false)));
    }
    @Test void optionsAreDistinctAndActiveRequiredValuesCannotClear() {
        var id=new UUID(0,1);
        assertThrows(DomainViolation.class,()->AttributeValue.MultiSelect.from(List.of(id,id)));
        var empty=AttributeValue.MultiSelect.from(List.of());
        assertNull(AttributeValueValidator.normalize(empty));
        var required=new ConfigurationDetails(AttributeScope.ITEM,true,false,0);
        assertThrows(DomainViolation.class,()->AttributeValueValidator.validateClear(required,CatalogStatus.ACTIVE));
        assertDoesNotThrow(()->AttributeValueValidator.validateClear(required,CatalogStatus.DRAFT));
    }
}
