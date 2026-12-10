package com.alexastudillo.productcatalog.infrastructure.barcode;

import com.alexastudillo.productcatalog.application.*;
import com.alexastudillo.productcatalog.application.barcode.BarcodeRepository;
import com.alexastudillo.productcatalog.domain.CompanyId;
import com.alexastudillo.productcatalog.domain.barcode.*;
import io.quarkus.hibernate.reactive.panache.PanacheRepositoryBase;
import io.quarkus.panache.common.*;
import io.smallrye.mutiny.Uni;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.*;

@ApplicationScoped
public class PanacheBarcodeRepository implements BarcodeRepository,PanacheRepositoryBase<CatalogBarcodeEntity,UUID> {
    private static final String SCOPED="companyId = ?1 and variantId = ?2 and id = ?3";
    public Uni<CatalogBarcode> insert(CatalogBarcode value) {
        return persistAndFlush(CatalogBarcodeEntity.from(value)).map(CatalogBarcodeEntity::toDomain);
    }
    public Uni<CatalogBarcode> update(CatalogBarcode value) {
        return find(SCOPED,value.company().value(),value.variantId(),value.id()).firstResult().chain(entity -> {
            if(entity==null) throw CatalogException.notFound();
            entity.apply(value);return flush().replaceWith(entity.toDomain());
        });
    }
    public Uni<Optional<CatalogBarcode>> find(CompanyId company,UUID variant,UUID id) {
        return find(SCOPED,company.value(),variant,id).firstResult().map(value -> Optional.ofNullable(value).map(CatalogBarcodeEntity::toDomain));
    }
    public Uni<PageResult<CatalogBarcode>> list(CompanyId company,UUID variant,Filters filters,PageRequest page) {
        var params=new HashMap<String,Object>();params.put("company",company.value());params.put("variant",variant);
        var hql=new StringBuilder("companyId = :company and variantId = :variant");
        if(filters.type()!=null) { hql.append(" and barcodeType = :type");params.put("type",filters.type()); }
        if(filters.active()!=null) { hql.append(" and active = :active");params.put("active",filters.active()); }
        var query=find(hql.toString(),Sort.by("barcode").and("id"),params).page(Page.of(page.page(),page.limit()));
        return query.count().chain(total -> query.list().map(rows -> new PageResult<>(rows.stream().map(CatalogBarcodeEntity::toDomain).toList(),
                page.page(),page.limit(),total)));
    }
    public Uni<List<CatalogBarcode>> lookup(CompanyId company,List<BarcodeIdentity> candidates,boolean includeInactive) {
        var values=candidates.stream().map(BarcodeIdentity::barcode).distinct().toList();
        var query="companyId = :company and barcode in :values"+(includeInactive?"":" and active = true");
        return find(query,Map.of("company",company.value(),"values",values)).list().map(rows -> rows.stream()
                .map(CatalogBarcodeEntity::toDomain).filter(value -> candidates.contains(value.identity())).toList());
    }
}
