package com.alexastudillo.productcatalog.infrastructure.outbox;

import com.alexastudillo.productcatalog.application.outbox.*;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.quarkus.hibernate.reactive.panache.Panache;
import io.smallrye.mutiny.Uni;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@ApplicationScoped
public class PostgresOutboxStore implements OutboxStore {
    @Inject ObjectMapper mapper;

    private static final String INSERT = """
        insert into outbox_events(id,company_id,aggregate_id,aggregate_type,event_type,event_version,
          payload,headers,status,retry_count,next_attempt_at,occurred_at,created_at,updated_at)
        values (:id,:company,:aggregate,:aggregateType,:eventType,:version,
          cast(cast(:payload as text) as jsonb),cast(cast(:headers as text) as jsonb),'PENDING',0,:now,:now,:now,:now)
        """;
    private static final String EXPIRE = """
        update outbox_events set status='FAILED', next_attempt_at=null,
          last_error='ATTEMPTS_EXHAUSTED',updated_at=:now
        where id in (
          select id from outbox_events where status='PENDING' and next_attempt_at<=:now
            and retry_count>=:max order by next_attempt_at,id limit :batch for update skip locked
        )
        """;
    private static final String CLAIM = """
        with due as (
          select id from outbox_events where status='PENDING' and next_attempt_at<=:now
            and retry_count<:max order by next_attempt_at,id limit :batch for update skip locked
        ), claimed as (
          update outbox_events e set retry_count=e.retry_count+1,
            next_attempt_at=:lease,updated_at=:now from due where e.id=due.id returning e.*
        )
        select id,event_type,retry_count,cast(next_attempt_at as text),
          cast(jsonb_build_object('id',id,'source','product-catalog-service','companyId',company_id,
            'aggregateId',aggregate_id,'aggregateType',aggregate_type,'eventType',event_type,
            'eventVersion',event_version,'occurredAt',to_char(occurred_at at time zone 'UTC','YYYY-MM-DD"T"HH24:MI:SS.US"Z"'),
            'payload',payload,'headers',headers) as text)
        from claimed order by id
        """;
    private static final String FENCE = """
        where id=:id and status='PENDING' and retry_count=:attempt and next_attempt_at=cast(cast(:lease as text) as timestamptz)
        """;

    @Override public Uni<Void> insert(OutboxEvent event) {
        var change = event.change();
        return Panache.getSession().chain(session -> session.createNativeMutationQuery(INSERT)
                .setParameter("id", event.id()).setParameter("company", event.company().value())
                .setParameter("aggregate", change.aggregateId()).setParameter("aggregateType", change.aggregateType())
                .setParameter("eventType", change.eventType().wireName()).setParameter("version", change.eventType().version())
                .setParameter("payload", json(change.payload())).setParameter("headers", json(java.util.Map.of("actorId", event.headers().actorId(), "processId", event.headers().processId())))
                .setParameter("now", event.occurredAt()).executeUpdate()).replaceWithVoid();
    }

    @Override public Uni<List<ClaimedEvent>> claim(Instant now, Instant leaseUntil, int batch, int maxAttempts) {
        return Panache.getSession().chain(session -> session.createNativeMutationQuery(EXPIRE)
                .setParameter("now", now).setParameter("max", maxAttempts).setParameter("batch", batch).executeUpdate()
                .chain(() -> session.createNativeQuery(CLAIM, Object[].class)
                        .setParameter("now", now).setParameter("lease", leaseUntil)
                        .setParameter("batch", batch).setParameter("max", maxAttempts).getResultList()))
                .map(rows -> rows.stream().map(this::claimFromRow).toList());
    }

    private ClaimedEvent claimFromRow(Object[] row) {
        return new ClaimedEvent((UUID) row[0], (String) row[1], (String) row[4],
                ((Number) row[2]).intValue(), (String) row[3]);
    }

    @Override public Uni<Boolean> published(ClaimedEvent claim, Instant now) {
        return Panache.getSession().chain(session -> session.createNativeMutationQuery("""
            update outbox_events set status='PUBLISHED',published_at=:now,updated_at=:now,
              next_attempt_at=null,last_error=null
            """ + FENCE).setParameter("now", now).setParameter("id", claim.id())
                .setParameter("attempt", claim.attempt()).setParameter("lease", claim.lease())
                .executeUpdate()).map(count -> count == 1);
    }

    @Override public Uni<Boolean> failed(ClaimedEvent claim, Instant now, Instant nextAttempt) {
        var sql = nextAttempt == null ? """
            update outbox_events set status='FAILED',next_attempt_at=null,updated_at=:now,last_error='PUBLICATION_FAILED'
            """ : """
            update outbox_events set next_attempt_at=:next,updated_at=:now,last_error='PUBLICATION_FAILED'
            """;
        return Panache.getSession().chain(session -> {
            var query = session.createNativeMutationQuery(sql + FENCE).setParameter("now", now)
                    .setParameter("id", claim.id()).setParameter("attempt", claim.attempt())
                    .setParameter("lease", claim.lease());
            if (nextAttempt != null) query.setParameter("next", nextAttempt);
            return query.executeUpdate();
        }).map(count -> count == 1);
    }

    private String json(Object value) {
        try { return mapper.writeValueAsString(value); }
        catch (JsonProcessingException error) { throw new IllegalArgumentException("Invalid outbox event JSON"); }
    }
}
