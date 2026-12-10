package com.alexastudillo.productcatalog.infrastructure.search;

import com.alexastudillo.productcatalog.application.search.*;
import com.alexastudillo.productcatalog.domain.CompanyId;
import com.alexastudillo.productcatalog.domain.attribute.*;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class SearchSqlContractTest {
    @Test void bindsUserStringsAndCorrelatesAllVariantPredicatesToOneVariant() {
        var company=new CompanyId(new UUID(0,1));var text="O'Reilly %_ literal";
        var criteria=new SearchCriteria(null,text,null,null,null,null,"SKU",null,null,List.of(
                AttributeCriterion.match(new UUID(0,2),AttributeScope.VARIANT,AttributeOperator.EQ,new AttributeValue.TextValue(text)),
                AttributeCriterion.match(new UUID(0,3),AttributeScope.VARIANT,AttributeOperator.EQ,new AttributeValue.BooleanValue(false))));
        var sql=SearchSql.compile(List.of(company),criteria);
        assertFalse(sql.where().contains(text));
        assertFalse(sql.where().contains("SKU"));
        assertTrue(sql.parameters().containsValue(text));
        assertTrue(sql.parameters().containsValue(company.value()));
        assertEquals(1,sql.where().split("from catalog_item_variants v where",-1).length-1);
        assertEquals(2,sql.where().split("a.variant_id=v.id",-1).length-1);
    }
    @Test void emptyCompaniesCanNeverCompileUnfilteredSql() {
        assertThrows(IllegalArgumentException.class,()->SearchSql.compile(List.of(),SearchCriteria.empty()));
    }
}
