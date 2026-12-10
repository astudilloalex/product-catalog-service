package com.alexastudillo.productcatalog.infrastructure.search;

import com.alexastudillo.productcatalog.application.*;
import com.alexastudillo.productcatalog.application.search.*;
import com.alexastudillo.productcatalog.domain.*;
import com.alexastudillo.productcatalog.domain.item.*;
import io.quarkus.hibernate.reactive.panache.Panache;
import io.smallrye.mutiny.Uni;
import jakarta.enterprise.context.ApplicationScoped;
import org.hibernate.reactive.mutiny.Mutiny;
import java.time.Instant;
import java.util.*;

@ApplicationScoped
public class PanacheSearchRepository implements SearchRepository {
    private static final String COUNT="select count(*) from catalog_items i where ";
    private static final String PROJECTION="""
        select i.id,i.company_id,i.code,i.name,i.description,cast(i.item_type as text),cast(i.status as text),
          to_char(i.created_at at time zone 'UTC','YYYY-MM-DD"T"HH24:MI:SS.US"Z"'),i.created_by,
          to_char(i.updated_at at time zone 'UTC','YYYY-MM-DD"T"HH24:MI:SS.US"Z"'),i.updated_by,
          array_to_string(array(select l.category_id from catalog_item_categories l
            where l.company_id=i.company_id and l.catalog_item_id=i.id order by l.category_id),','),
          array_to_string(array(select l.brand_id from catalog_item_brands l
            where l.company_id=i.company_id and l.catalog_item_id=i.id order by l.brand_id),','),
          %s,
          (select m.media_reference from catalog_item_media m where m.company_id=i.company_id and m.catalog_item_id=i.id
            and m.variant_id is null order by m.sort_order,m.id limit 1)
        from catalog_items i where %s order by i.name,i.company_id,i.id
        """;

    public Uni<PageResult<CatalogItemSummary>> search(List<CompanyId> companies,SearchCriteria criteria,PageRequest page) {
        var query=SearchSql.compile(companies,criteria);
        return Panache.getSession().chain(session -> count(session,COUNT+query.where(),query.parameters())
                .chain(total -> bind(session.createNativeQuery(PROJECTION.formatted(query.availability(),query.where()),Object[].class),query.parameters())
                        .setFirstResult(page.offset()).setMaxResults(page.limit()).getResultList()
                        .map(rows -> new PageResult<>(rows.stream().map(this::summary).toList(),page.page(),page.limit(),total))));
    }
    public Uni<GroupPage> group(List<CompanyId> companies,SearchCriteria criteria,GroupKind kind,PageRequest page) {
        var query=SearchSql.compile(companies,criteria);
        var groupSql=groupSql(kind,query.where());
        return Panache.getSession().chain(session -> count(session,COUNT+query.where(),query.parameters())
                .chain(total -> count(session,"select count(*) from ("+groupSql+") grouped",query.parameters())
                        .chain(groupTotal -> bind(session.createNativeQuery(groupSql+" order by i.company_id,group_id nulls first",Object[].class),query.parameters())
                                .setFirstResult(page.offset()).setMaxResults(page.limit()).getResultList()
                                .map(rows -> new GroupPage(rows.stream().map(this::groupRow).toList(),page.page(),page.limit(),groupTotal,total)))));
    }
    private String groupSql(GroupKind kind,String where) {
        var column=kind==GroupKind.BRAND?"brand_id":"category_id";
        var association=kind==GroupKind.BRAND?"catalog_item_brands":"catalog_item_categories";
        var master=kind==GroupKind.BRAND?"catalog_brands":"catalog_categories";
        return "select i.company_id,l."+column+" as group_id,m.code,m.name,count(distinct i.id) from catalog_items i "+
                "left join "+association+" l on l.company_id=i.company_id and l.catalog_item_id=i.id "+
                "left join "+master+" m on m.company_id=i.company_id and m.id=l."+column+
                " where "+where+" group by i.company_id,l."+column+",m.code,m.name";
    }
    private Uni<Long> count(Mutiny.Session session,String sql,Map<String,Object> parameters) {
        return bind(session.createNativeQuery(sql,Long.class),parameters).getSingleResult();
    }
    private <T> Mutiny.SelectionQuery<T> bind(Mutiny.SelectionQuery<T> query,Map<String,Object> parameters) {
        parameters.forEach(query::setParameter);return query;
    }
    private CatalogItemSummary summary(Object[] row) {
        var item=new CatalogItem((UUID)row[0],new CompanyId((UUID)row[1]),
                new ItemDetails((String)row[2],(String)row[3],(String)row[4],ItemType.valueOf((String)row[5])),
                CatalogStatus.valueOf((String)row[6]),new Audit(Instant.parse((String)row[7]),(String)row[8],Instant.parse((String)row[9]),(String)row[10]));
        return new CatalogItemSummary(item,ids((String)row[11]),ids((String)row[12]),(Boolean)row[13],(String)row[14]);
    }
    private List<UUID> ids(String value) {
        return value==null||value.isEmpty()?List.of():Arrays.stream(value.split(",")).map(UUID::fromString).toList();
    }
    private GroupCount groupRow(Object[] row) {
        return new GroupCount((UUID)row[0],(UUID)row[1],(String)row[2],(String)row[3],((Number)row[4]).longValue());
    }
}
