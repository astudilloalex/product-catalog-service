package com.alexastudillo.productcatalog.infrastructure;

import com.alexastudillo.productcatalog.application.CatalogException;
import io.vertx.pgclient.PgException;
import org.hibernate.JDBCException;

final class SqlFailures {
    private SqlFailures() {}
    static Throwable translate(Throwable error) {
        if (error instanceof CatalogException) return error;
        for (Throwable cause = error; cause != null; cause = cause.getCause()) {
            if (cause instanceof PgException pg) return fromState(pg.getSqlState(), error);
            if (cause instanceof JDBCException jdbc) return fromState(jdbc.getSQLState(), error);
        }
        return error;
    }
    private static Throwable fromState(String state, Throwable original) {
        if (state == null) return original;
        return switch (state) {
            case "23505", "23503", "40001", "40P01" -> CatalogException.conflict("DATA_CONFLICT");
            case "23514", "23502", "22001", "22003" -> CatalogException.invalid("INVALID_DATA");
            default -> original;
        };
    }
}
