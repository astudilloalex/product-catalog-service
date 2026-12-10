package com.alexastudillo.productcatalog.application.search;

import com.alexastudillo.productcatalog.domain.*;
import com.alexastudillo.productcatalog.domain.attribute.*;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class SearchCriteriaTest {
    @Test void boundsAndDistinctIdentifierSetsAreEnforced() {
        var id=new UUID(0,1);
        assertThrows(DomainViolation.class,()->new IdMatch(List.of(id,id),MatchMode.ANY));
        assertThrows(DomainViolation.class,()->new IdMatch(java.util.stream.IntStream.range(0,51).mapToObj(i->new UUID(0,i)).toList(),MatchMode.ALL));
        assertEquals(MatchMode.ANY,new IdMatch(List.of(id),null).mode());
    }
    @Test void rangeAndOptionOperatorsRequireCompatibleTypes() {
        var id=new UUID(0,1);
        assertThrows(DomainViolation.class,()->AttributeCriterion.range(id,AttributeScope.ITEM,new AttributeValue.IntegerValue(10),new AttributeValue.IntegerValue(1)));
        assertThrows(DomainViolation.class,()->AttributeCriterion.range(id,AttributeScope.ITEM,new AttributeValue.TextValue("x"),null));
        assertThrows(DomainViolation.class,()->AttributeCriterion.match(id,AttributeScope.VARIANT,AttributeOperator.ALL,new AttributeValue.TextValue("x")));
        assertDoesNotThrow(()->AttributeCriterion.match(id,AttributeScope.ITEM,AttributeOperator.ANY,AttributeValue.MultiSelect.from(List.of(id))));
    }
}
