package com.alexastudillo.productcatalog.domain.barcode;

import com.alexastudillo.productcatalog.domain.*;
import java.util.*;

public record BarcodeIdentity(String barcode,BarcodeType type) {
    public BarcodeIdentity {
        if(type==null) throw DomainViolation.invalid("INVALID_BARCODE_TYPE");
        barcode=CatalogText.required(barcode,100,"INVALID_BARCODE");
        if(barcode.codePoints().anyMatch(Character::isISOControl)) throw DomainViolation.invalid("INVALID_BARCODE");
        if(type==BarcodeType.GTIN) barcode=gtin(barcode);
    }
    private static String gtin(String digits) {
        if(!Set.of(8,12,13,14).contains(digits.length()) || !digits.matches("[0-9]+") || !validCheckDigit(digits)) {
            throw DomainViolation.invalid("INVALID_GTIN");
        }
        return "0".repeat(14-digits.length())+digits;
    }
    private static boolean validCheckDigit(String digits) {
        int sum=0;int weight=3;
        for(int index=digits.length()-2;index>=0;index--) {
            sum+=(digits.charAt(index)-'0')*weight;weight=4-weight;
        }
        return (10-sum%10)%10==digits.charAt(digits.length()-1)-'0';
    }
    public static List<BarcodeIdentity> candidates(String raw,BarcodeType type) {
        if(type!=null) return List.of(new BarcodeIdentity(raw,type));
        var internal=new BarcodeIdentity(raw,BarcodeType.INTERNAL);
        try { return List.of(internal,new BarcodeIdentity(raw,BarcodeType.GTIN)); }
        catch(DomainViolation error) { return List.of(internal); }
    }
}
