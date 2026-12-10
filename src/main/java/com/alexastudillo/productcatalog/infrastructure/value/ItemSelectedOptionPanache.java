package com.alexastudillo.productcatalog.infrastructure.value;

import io.quarkus.hibernate.reactive.panache.PanacheRepositoryBase;
import jakarta.enterprise.context.ApplicationScoped;

@ApplicationScoped
public class ItemSelectedOptionPanache implements PanacheRepositoryBase<ItemSelectedOptionEntity,ItemSelectedOptionEntity.Key> {}
