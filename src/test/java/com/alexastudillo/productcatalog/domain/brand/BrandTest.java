package com.alexastudillo.productcatalog.domain.brand;
import com.alexastudillo.productcatalog.domain.*;
import org.junit.jupiter.api.Test;
import java.time.Instant;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

class BrandTest {
    @Test void validatesRequiredFieldsAndOpaqueReferences() {
        var details=new BrandDetails(" BOSCH "," Bosch ",null,"opaque:logo-1","https://example.org/brand");
        assertEquals("BOSCH",details.code());
        assertEquals("Bosch",details.name());
        assertEquals("opaque:logo-1",details.logoReference());
        assertThrows(DomainViolation.class,()->new BrandDetails("A"," ",null,null,null));
        assertThrows(DomainViolation.class,()->new BrandDetails("A","A",null,null,"not a URL"));
        assertThrows(DomainViolation.class,()->new BrandDetails("A","A",null,null,"https://example.org/"+"x".repeat(500)));
    }
    @Test void preservesAuditOnNoopAndInactivation() {
        var now=Instant.parse("2026-01-01T00:00:00Z");
        var brand=CatalogBrand.create(new UUID(0,1),new CompanyId(new UUID(0,2)),
                new BrandDetails("A","A",null,null,null),"actor",now);
        assertSame(brand,brand.update(brand.details(),"other",now.plusSeconds(1)));
        var inactive=brand.changeActive(false,"other",now.plusSeconds(1));
        assertFalse(inactive.active());
        assertSame(inactive,inactive.changeActive(false,"other",now.plusSeconds(2)));
        assertEquals("actor",inactive.audit().createdBy());
    }
}
