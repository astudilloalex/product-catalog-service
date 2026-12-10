package com.alexastudillo.productcatalog.domain.barcode;

import com.alexastudillo.productcatalog.domain.DomainViolation;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class BarcodeIdentityTest {
    @Test void validGtinLengthsCanonicalizeWithLeadingZeros() {
        assertEquals("00000096385074",new BarcodeIdentity("96385074",BarcodeType.GTIN).barcode());
        assertEquals("00036000291452",new BarcodeIdentity("036000291452",BarcodeType.GTIN).barcode());
        assertEquals("04006381333931",new BarcodeIdentity("4006381333931",BarcodeType.GTIN).barcode());
        assertEquals(new BarcodeIdentity("036000291452",BarcodeType.GTIN),new BarcodeIdentity("00036000291452",BarcodeType.GTIN));
    }
    @Test void rejectsInvalidChecksumLengthAndUnsafeInternalCodes() {
        for(var invalid:java.util.List.of("96385075","036000291453","4006381333932","00036000291453","123","ABCD1234")) {
            assertThrows(DomainViolation.class,()->new BarcodeIdentity(invalid,BarcodeType.GTIN));
        }
        assertThrows(DomainViolation.class,()->new BarcodeIdentity(" ",BarcodeType.INTERNAL));
        assertThrows(DomainViolation.class,()->new BarcodeIdentity("A" + (char)0 + "B",BarcodeType.INTERNAL));
        assertEquals("Ab-001",new BarcodeIdentity(" Ab-001 ",BarcodeType.INTERNAL).barcode());
        assertNotEquals(new BarcodeIdentity("036000291452",BarcodeType.INTERNAL),new BarcodeIdentity("036000291452",BarcodeType.GTIN));
    }
    @Test void untypedLookupConsidersBothRepresentationsWithoutConvertingInternal() {
        var values=BarcodeIdentity.candidates("036000291452",null);
        assertEquals(2,values.size());
        assertTrue(values.contains(new BarcodeIdentity("036000291452",BarcodeType.INTERNAL)));
        assertTrue(values.contains(new BarcodeIdentity("036000291452",BarcodeType.GTIN)));
        assertEquals(1,BarcodeIdentity.candidates("BADGTIN",null).size());
    }
}
