package com.alexastudillo.productcatalog.domain.attribute;

import com.alexastudillo.productcatalog.domain.*;
import org.junit.jupiter.api.Test;
import java.time.Instant;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

class AttributeDefinitionTest {
    @Test void acceptsAllTypesAndRestrictsUnitsToNumericTypes() {
        for (var type:AttributeDataType.values()) {
            assertDoesNotThrow(()->new AttributeDetails(" CODE ","Name",null,type,null));
            if(type.numeric()) assertDoesNotThrow(()->new AttributeDetails("A","A",null,type,"KG"));
            else assertThrows(DomainViolation.class,()->new AttributeDetails("A","A",null,type,"KG"));
        }
    }
    @Test void referencedDefinitionsCannotReinterpretValues() {
        var original=new AttributeDetails("A","A",null,AttributeDataType.INTEGER,"KG");
        assertThrows(DomainViolation.class,()->AttributeRules.validateChange(original,
                new AttributeDetails("A","A",null,AttributeDataType.DECIMAL,"KG"),true,false));
        assertThrows(DomainViolation.class,()->AttributeRules.validateChange(original,
                new AttributeDetails("A","A",null,AttributeDataType.INTEGER,"G"),true,false));
        assertDoesNotThrow(()->AttributeRules.validateChange(original,
                new AttributeDetails("A","New name",null,AttributeDataType.INTEGER,"KG"),true,false));
    }
    @Test void optionsRequireSelectTypeAndValidateFields() {
        assertThrows(DomainViolation.class,()->AttributeRules.requireSelect(AttributeDataType.TEXT));
        assertDoesNotThrow(()->AttributeRules.requireSelect(AttributeDataType.MULTI_SELECT));
        assertThrows(DomainViolation.class,()->new OptionDetails("A"," ",null,0));
        assertThrows(DomainViolation.class,()->new OptionDetails("A","A",null,-1));
    }
}
