package com.alexastudillo.productcatalog.infrastructure.variant;
import io.quarkus.hibernate.reactive.panache.PanacheRepositoryBase;
import jakarta.enterprise.context.ApplicationScoped;

@ApplicationScoped
public class VariantScalarValuePanache implements PanacheRepositoryBase<VariantScalarValueEntity,VariantScalarValueEntity.Key> {}
