package com.alexastudillo.productcatalog.application.outbox;

import com.alexastudillo.productcatalog.application.*;
import com.alexastudillo.productcatalog.domain.CompanyId;
import io.smallrye.mutiny.Uni;
import org.junit.jupiter.api.Test;
import java.time.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class OutboxWriterTest {
    private static final Duration WAIT = Duration.ofSeconds(1);
    private final OutboxStore store = mock(OutboxStore.class);
    private final UuidGenerator ids = mock(UuidGenerator.class);
    private final RequestContext context = mock(RequestContext.class);
    private final Instant now = Instant.parse("2026-01-01T00:00:00Z");
    private final EventChange change = new EventChange(new UUID(0, 3), "ITEM", EventType.ITEM_CREATED, Map.of("name", "Item"));

    @Test void disabledDoesNotGenerateIdsPersistOrReadContext() {
        new OutboxWriter(OutboxMode.DISABLED, store, ids, () -> now, context).emit(change).await().atMost(WAIT);
        verifyNoInteractions(store, ids, context);
    }

    @Test void storedAndPublishedModesPersistSameEnvelope() {
        var id = UUID.fromString("01900000-0000-7000-8000-000000000001");
        var company = new CompanyId(new UUID(0, 1));
        var process = new UUID(0, 2);
        when(ids.next()).thenReturn(Uni.createFrom().item(id));
        when(context.companyId()).thenReturn(company);
        when(context.actor()).thenReturn("operator");
        when(context.processId()).thenReturn(process);
        var expected = new OutboxEvent(id, company, change, now, new OutboxEvent.Headers("operator", process));
        when(store.insert(expected)).thenReturn(Uni.createFrom().voidItem());
        for (var mode : List.of(OutboxMode.STORED_ONLY, OutboxMode.PUBLISHED)) {
            new OutboxWriter(mode, store, ids, () -> now, context).emit(change).await().atMost(WAIT);
        }
        verify(store, times(2)).insert(expected);
    }
}
