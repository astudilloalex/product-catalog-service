package com.alexastudillo.productcatalog.api;

import com.alexastudillo.productcatalog.application.CatalogException;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;

@Provider
public class ErrorMapper implements ExceptionMapper<Throwable> {
    @Override
    public Response toResponse(Throwable error) {
        if (error instanceof com.alexastudillo.productcatalog.domain.DomainViolation failure) {
            return response(failure.kind() == com.alexastudillo.productcatalog.domain.DomainViolation.Kind.CONFLICT ? 409 : 400,
                    failure.code());
        }
        if (error instanceof CatalogException failure) {
            return response(status(failure.kind()), failure.code());
        }
        if (error instanceof WebApplicationException failure) {
            int status = failure.getResponse().getStatus();
            return response(status, switch (status) {
                case 400 -> "INVALID_REQUEST";
                case 404 -> "NOT_FOUND";
                case 409 -> "CONFLICT";
                case 415 -> "UNSUPPORTED_MEDIA_TYPE";
                default -> status >= 500 ? "INTERNAL_ERROR" : "REQUEST_REJECTED";
            });
        }
        org.jboss.logging.Logger.getLogger(ErrorMapper.class).error("Unexpected catalog failure: INTERNAL_ERROR");
        return response(500, "INTERNAL_ERROR");
    }

    static Response response(int status, String code) {
        return Response.status(status).type(MediaType.APPLICATION_JSON)
                .entity(new Envelope.Error(status, code)).build();
    }

    private int status(CatalogException.Kind kind) {
        return switch (kind) {
            case INVALID -> 400;
            case NOT_FOUND -> 404;
            case CONFLICT -> 409;
            case UNPROCESSABLE -> 422;
            case BAD_DEPENDENCY -> 502;
            case UNAVAILABLE -> 503;
        };
    }
}
