package com.alexastudillo.productcatalog.api;

import jakarta.ws.rs.BadRequestException;
import jakarta.ws.rs.core.HttpHeaders;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class HeaderRequestContextTest {
    @Test
    void separatesCompanies() {
        var first = context("00000000-0000-0000-0000-000000000001");
        var second = context("00000000-0000-0000-0000-000000000002");
        assertEquals(new UUID(0, 1), first.companyId().value());
        assertNotEquals(first.companyId(), second.companyId());
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "invalid", "0-0-0-0-1"})
    void rejectsInvalidHeader(String value) {
        assertThrows(BadRequestException.class, () -> context(value).companyId());
    }

    private HeaderRequestContext context(String value) {
        var context = new HeaderRequestContext();
        context.headers = mock(HttpHeaders.class);
        when(context.headers.getHeaderString(HeaderRequestContext.COMPANY_HEADER)).thenReturn(value);
        return context;
    }
}
