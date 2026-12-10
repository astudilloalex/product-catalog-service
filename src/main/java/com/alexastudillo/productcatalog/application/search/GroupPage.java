package com.alexastudillo.productcatalog.application.search;
import java.util.List;

public record GroupPage(List<GroupCount> groups,int page,int limit,long totalGroups,long distinctItemTotal) {
    public GroupPage { groups=List.copyOf(groups); }
}
