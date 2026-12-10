package com.alexastudillo.productcatalog.domain.category;

import com.alexastudillo.productcatalog.domain.DomainViolation;
import java.util.*;

public final class CategoryHierarchy {
    public static final int MAX_DEPTH = 64;
    public static final int MAX_TREE_SIZE = 1000;
    private CategoryHierarchy() {}
    public static void validateMove(UUID id,List<UUID> ancestors) {
        validateMove(id,ancestors,0);
    }
    public static void validateMove(UUID id,List<UUID> ancestors,int subtreeDepth) {
        if (ancestors.contains(id) || new HashSet<>(ancestors).size() != ancestors.size()) {
            throw DomainViolation.conflict("CATEGORY_CYCLE");
        }
        if (ancestors.size()+subtreeDepth > MAX_DEPTH) throw DomainViolation.conflict("CATEGORY_DEPTH_LIMIT");
    }
}
