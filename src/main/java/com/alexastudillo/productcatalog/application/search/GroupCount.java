package com.alexastudillo.productcatalog.application.search;
import java.util.UUID;

public record GroupCount(UUID companyId,UUID groupId,String code,String name,long itemCount) {}
