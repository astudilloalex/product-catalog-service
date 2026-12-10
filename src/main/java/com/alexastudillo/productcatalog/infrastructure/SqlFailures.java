package com.alexastudillo.productcatalog.infrastructure;

import com.alexastudillo.productcatalog.application.CatalogException;
import io.vertx.pgclient.PgException;
import org.hibernate.JDBCException;
import org.hibernate.exception.JDBCConnectionException;

final class SqlFailures {
    private SqlFailures() {}
    static Throwable translate(Throwable error) {
        for(Throwable cause=error;cause!=null;cause=cause.getCause()) {
            if(cause instanceof CatalogException) return cause;
            var translated=sqlState(cause,error);
            if(translated!=error) return translated;
            if(cause instanceof JDBCConnectionException || cause instanceof java.net.ConnectException
                    || cause instanceof java.sql.SQLTransientConnectionException) return unavailable("DATABASE_UNAVAILABLE");
            if(cause instanceof java.util.concurrent.TimeoutException || cause instanceof io.smallrye.mutiny.TimeoutException
                    || cause instanceof java.net.SocketTimeoutException) return unavailable("DATABASE_TIMEOUT");
        }
        return error;
    }
    private static Throwable sqlState(Throwable cause,Throwable original) {
        if(cause instanceof PgException pg) return fromState(pg.getSqlState(),original);
        if(cause instanceof JDBCException jdbc) return fromState(jdbc.getSQLState(),original);
        return original;
    }
    private static Throwable fromState(String state,Throwable original) {
        if(state==null) return original;
        if(state.startsWith("08") || state.startsWith("53")) return unavailable("DATABASE_UNAVAILABLE");
        return switch(state) {
            case "23505","23503" -> CatalogException.conflict("DATA_CONFLICT");
            case "23514","23502","22001","22003","22P02" -> CatalogException.invalid("INVALID_DATA");
            case "40001","40P01" -> unavailable("DATABASE_RETRYABLE");
            case "55P03","57014","25P04" -> unavailable("DATABASE_TIMEOUT");
            case "57P01","57P02","57P03" -> unavailable("DATABASE_UNAVAILABLE");
            default -> original;
        };
    }
    private static CatalogException unavailable(String code) { return new CatalogException(CatalogException.Kind.UNAVAILABLE,code); }
}
