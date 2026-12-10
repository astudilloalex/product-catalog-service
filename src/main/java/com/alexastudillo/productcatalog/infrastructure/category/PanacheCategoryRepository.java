package com.alexastudillo.productcatalog.infrastructure.category;

import com.alexastudillo.productcatalog.application.*;
import com.alexastudillo.productcatalog.application.category.*;
import com.alexastudillo.productcatalog.domain.CompanyId;
import com.alexastudillo.productcatalog.domain.category.*;
import io.quarkus.hibernate.reactive.panache.*;
import io.quarkus.panache.common.*;
import io.smallrye.mutiny.Uni;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.*;

@ApplicationScoped
public class PanacheCategoryRepository implements CategoryRepository, PanacheRepositoryBase<CatalogCategoryEntity,UUID> {
    private static final String SCOPED="companyId = ?1 and id = ?2";
    private static final String ANCESTORS="""
        with recursive ancestors as (
          select id,parent_id,0 as depth,array[id] as trail,false as cycle
          from catalog_categories where company_id=:company and id=:root
          union all
          select c.id,c.parent_id,a.depth+1,a.trail||c.id,c.id=any(a.trail)
          from catalog_categories c join ancestors a on c.id=a.parent_id
          where c.company_id=:company and a.depth<65 and not a.cycle
        ) select id from ancestors order by depth
        """;
    private static final String TREE="""
        with recursive tree as (
          select id,parent_id,code,name,is_active,sort_order,0 as depth,array[id] as trail,false as cycle
          from catalog_categories where company_id=:company and id=:root
          union all
          select c.id,c.parent_id,c.code,c.name,c.is_active,c.sort_order,t.depth+1,t.trail||c.id,c.id=any(t.trail)
          from catalog_categories c join tree t on c.parent_id=t.id
          where c.company_id=:company and t.depth<65 and not t.cycle
        ) search depth first by sort_order,code,id set traversal_order
        select id,parent_id,code,name,is_active,sort_order,depth,array_to_string(trail,','),cycle
        from tree order by traversal_order limit 1001
        """;

    @Override public Uni<Void> lockHierarchy(CompanyId company) {
        return Panache.getSession().chain(session -> session.createNativeQuery("""
            select 1 from pg_advisory_xact_lock(hashtextextended(cast(:company as text), 42105))
            """,Integer.class).setParameter("company",company.value().toString()).getSingleResult()).replaceWithVoid();
    }
    @Override public Uni<CatalogCategory> insert(CatalogCategory category) {
        return persistAndFlush(CatalogCategoryEntity.from(category)).map(CatalogCategoryEntity::toDomain);
    }
    @Override public Uni<CatalogCategory> update(CatalogCategory category) {
        return find(SCOPED,category.company().value(),category.id()).firstResult().chain(entity -> {
            if (entity==null) throw CatalogException.notFound();
            entity.apply(category);
            return flush().replaceWith(entity.toDomain());
        });
    }
    @Override public Uni<Optional<CatalogCategory>> find(CompanyId company,UUID id) {
        return find(SCOPED,company.value(),id).firstResult().map(entity -> Optional.ofNullable(entity).map(CatalogCategoryEntity::toDomain));
    }
    @Override public Uni<List<UUID>> ancestors(CompanyId company,UUID start) {
        return Panache.getSession().chain(session -> session.createNativeQuery(ANCESTORS,UUID.class)
                .setParameter("company",company.value()).setParameter("root",start).getResultList());
    }
    @Override public Uni<Integer> subtreeDepth(CompanyId company,UUID root) {
        return tree(company,root).map(nodes -> nodes.stream().mapToInt(CategoryTreeNode::depth).max().orElse(0));
    }
    @Override public Uni<List<CategoryTreeNode>> tree(CompanyId company,UUID root) {
        return Panache.getSession().chain(session -> session.createNativeQuery(TREE,Object[].class)
                .setParameter("company",company.value()).setParameter("root",root).getResultList())
                .map(this::mapTree);
    }
    private List<CategoryTreeNode> mapTree(List<Object[]> rows) {
        if (rows.size()>CategoryHierarchy.MAX_TREE_SIZE) throw CatalogException.conflict("CATEGORY_TREE_LIMIT");
        return rows.stream().map(row -> {
            if (Boolean.TRUE.equals(row[8])) throw CatalogException.conflict("CATEGORY_CYCLE");
            int depth=((Number)row[6]).intValue();
            if (depth>CategoryHierarchy.MAX_DEPTH) throw CatalogException.conflict("CATEGORY_DEPTH_LIMIT");
            var ancestry=Arrays.stream(((String)row[7]).split(",")).map(UUID::fromString).toList();
            return new CategoryTreeNode((UUID)row[0],(UUID)row[1],(String)row[2],(String)row[3],
                    (Boolean)row[4],((Number)row[5]).intValue(),depth,ancestry);
        }).toList();
    }
    @Override public Uni<PageResult<CatalogCategory>> list(CompanyId company,Filters filters,PageRequest page) {
        var params=new HashMap<String,Object>(); params.put("company",company.value());
        var hql=new StringBuilder("companyId = :company");
        if (filters.code()!=null) { hql.append(" and code = :code"); params.put("code",CodePolicy.normalize(filters.code(),64)); }
        if (filters.rootsOnly()) hql.append(" and parentId is null");
        if (filters.parentId()!=null) { hql.append(" and parentId = :parent"); params.put("parent",filters.parentId()); }
        if (filters.active()!=null) { hql.append(" and active = :active"); params.put("active",filters.active()); }
        var selected=find(hql.toString(),Sort.by("sortOrder").and("code").and("id"),params).page(Page.of(page.page(),page.limit()));
        return selected.count().chain(total -> selected.list().map(rows ->
                new PageResult<>(rows.stream().map(CatalogCategoryEntity::toDomain).toList(),page.page(),page.limit(),total)));
    }
}
