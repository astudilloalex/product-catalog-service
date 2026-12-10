package com.alexastudillo.productcatalog.domain.attribute;
public enum AttributeDataType {
    TEXT, INTEGER, DECIMAL, BOOLEAN, DATE, SINGLE_SELECT, MULTI_SELECT;
    public boolean numeric() { return this==INTEGER || this==DECIMAL; }
    public boolean select() { return this==SINGLE_SELECT || this==MULTI_SELECT; }
}
