package com.alexastudillo.productcatalog.infrastructure.search;

import com.alexastudillo.productcatalog.application.search.*;
import com.alexastudillo.productcatalog.domain.CompanyId;
import com.alexastudillo.productcatalog.domain.attribute.*;
import com.alexastudillo.productcatalog.domain.barcode.BarcodeIdentity;
import java.util.*;

final class SearchSql {
    record Compiled(String where,String availability,Map<String,Object> parameters) {}
    private final Map<String,Object> parameters=new LinkedHashMap<>();

    static Compiled compile(List<CompanyId> companies,SearchCriteria criteria) {
        return new SearchSql().build(companies,criteria);
    }
    private Compiled build(List<CompanyId> companies,SearchCriteria criteria) {
        if(companies.isEmpty()) throw new IllegalArgumentException("Scoped search requires company IDs");
        var where=new ArrayList<String>();
        where.add("i.company_id in ("+bindAll(companies.stream().map(CompanyId::value).toList())+")");
        if(criteria.code()!=null) where.add("i.code="+bind(criteria.code()));
        if(criteria.name()!=null) where.add("strpos(lower(i.name),lower(cast("+bind(criteria.name())+" as text)))>0");
        if(criteria.itemType()!=null) where.add("i.item_type="+castEnum(bind(criteria.itemType().name()),"catalog_item_type"));
        if(criteria.status()!=null) where.add("i.status="+castEnum(bind(criteria.status().name()),"catalog_status"));
        if(criteria.categories().present()) where.add(linkFilter(criteria.categories(),"catalog_item_categories","category_id"));
        if(criteria.brands().present()) where.add(linkFilter(criteria.brands(),"catalog_item_brands","brand_id"));
        criteria.attributes().stream().filter(c->c.scope()==AttributeScope.ITEM).forEach(c->where.add(attribute(c)));
        var variant=variantPredicate(criteria);
        if(variant.relevant()) where.add("exists (select 1 from catalog_item_variants v where "+variant.where()+")");
        var available="(i.status='ACTIVE' and exists (select 1 from catalog_item_variants v where "+variant.where()+" and v.status='ACTIVE'))";
        if(criteria.available()!=null) where.add(criteria.available()?available:"not "+available);
        return new Compiled(String.join(" and ",where),available,Map.copyOf(parameters));
    }
    private record VariantPredicate(String where,boolean relevant) {}
    private VariantPredicate variantPredicate(SearchCriteria criteria) {
        var predicates=new ArrayList<String>();
        predicates.add("v.company_id=i.company_id and v.catalog_item_id=i.id");
        if(criteria.variantSku()!=null) predicates.add("v.sku="+bind(criteria.variantSku()));
        if(!criteria.barcodes().isEmpty()) predicates.add(barcode(criteria.barcodes()));
        criteria.attributes().stream().filter(c->c.scope()==AttributeScope.VARIANT).forEach(c->predicates.add(attribute(c)));
        return new VariantPredicate(String.join(" and ",predicates),predicates.size()>1);
    }
    private String barcode(List<BarcodeIdentity> candidates) {
        var predicates=candidates.stream().map(candidate->"(b.barcode="+bind(candidate.barcode())+" and b.barcode_type="+
                castEnum(bind(candidate.type().name()),"barcode_type")+")").toList();
        return "exists (select 1 from catalog_variant_barcodes b where b.company_id=v.company_id and b.variant_id=v.id and b.is_active=true and ("+
                String.join(" or ",predicates)+"))";
    }
    private String linkFilter(IdMatch filter,String table,String column) {
        var scope=" from "+table+" l where l.company_id=i.company_id and l.catalog_item_id=i.id and l."+column+
                " in ("+bindAll(filter.ids())+")";
        return filter.mode()==MatchMode.ANY ? "exists (select 1"+scope+")":
                "(select count(distinct l."+column+")"+scope+")="+bind(filter.ids().size());
    }
    private String attribute(AttributeCriterion criterion) {
        var variant=criterion.scope()==AttributeScope.VARIANT;
        var multi=criterion.type()==AttributeDataType.MULTI_SELECT;
        var table=(variant?"catalog_variant_attribute_":"catalog_item_attribute_")+(multi?"selected_options":"values");
        var scope=" from "+table+" a join catalog_item_attributes c on c.company_id=a.company_id and c.catalog_item_id=a.catalog_item_id "+
                "and c.attribute_id=a.attribute_id join attribute_definitions d on d.company_id=a.company_id and d.id=a.attribute_id "+
                "where a.company_id=i.company_id and a.catalog_item_id=i.id and a.attribute_id="+bind(criterion.attributeId())+
                " and c.scope='"+criterion.scope().name()+"' and d.data_type="+castEnum(bind(criterion.type().name()),"attribute_data_type");
        if(variant) scope+=" and a.variant_id=v.id";
        if(multi) return multiAttribute(criterion,scope);
        return "exists (select 1"+scope+scalarPredicate(criterion)+")";
    }
    private String multiAttribute(AttributeCriterion criterion,String scope) {
        var values=((AttributeValue.MultiSelect)criterion.value()).value();
        scope+=" and a.option_id in ("+bindAll(values)+")";
        return criterion.operator()==AttributeOperator.ANY?"exists (select 1"+scope+")":
                "(select count(distinct a.option_id)"+scope+")="+bind(values.size());
    }
    private String scalarPredicate(AttributeCriterion criterion) {
        var column="a."+switch(criterion.type()) {
            case TEXT -> "text_value";case INTEGER -> "integer_value";case DECIMAL -> "decimal_value";
            case BOOLEAN -> "boolean_value";case DATE -> "date_value";case SINGLE_SELECT -> "option_id";
            case MULTI_SELECT -> throw new IllegalArgumentException("Multi-select is not scalar");
        };
        if(criterion.operator()==AttributeOperator.EQ) return " and "+column+"="+bind(criterion.value().wireValue());
        var result=new StringBuilder();
        if(criterion.minimum()!=null) result.append(" and ").append(column).append(">=").append(bind(criterion.minimum().wireValue()));
        if(criterion.maximum()!=null) result.append(" and ").append(column).append("<=").append(bind(criterion.maximum().wireValue()));
        return result.toString();
    }
    private String castEnum(String parameter,String type) { return "cast(cast("+parameter+" as text) as "+type+")"; }
    private String bind(Object value) {
        var name="p"+parameters.size();parameters.put(name,value);return ":"+name;
    }
    private String bindAll(Collection<?> values) { return String.join(",",values.stream().map(this::bind).toList()); }
}
