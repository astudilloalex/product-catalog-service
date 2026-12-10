package com.alexastudillo.productcatalog.application.category;
import java.util.UUID;
import java.util.List;

public record CategoryTreeNode(UUID id, UUID parentId, String code, String name, boolean active, int sortOrder,
                               int depth, List<UUID> ancestry) {
    public CategoryTreeNode { ancestry = List.copyOf(ancestry); }
}
