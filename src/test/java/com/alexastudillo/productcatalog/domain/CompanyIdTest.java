package com.alexastudillo.productcatalog.domain;

import org.junit.jupiter.api.Test;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

class CompanyIdTest {
    @Test
    void preservesCompanyIdentity() {
        var id = UUID.fromString("00000000-0000-0000-0000-000000000001");
        assertEquals(new CompanyId(id), new CompanyId(id));
        assertNotEquals(new CompanyId(id), new CompanyId(new UUID(0, 2)));
    }

    @Test
    void rejectsMissingIdentity() {
        assertThrows(NullPointerException.class, () -> new CompanyId(null));
    }
}
