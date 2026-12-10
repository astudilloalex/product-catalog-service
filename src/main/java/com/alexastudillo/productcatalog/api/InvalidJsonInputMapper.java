package com.alexastudillo.productcatalog.api;

import com.fasterxml.jackson.databind.exc.MismatchedInputException;
import jakarta.annotation.Priority;
import jakarta.ws.rs.Priorities;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;

@Provider
@Priority(Priorities.USER - 100)
public class InvalidJsonInputMapper implements ExceptionMapper<MismatchedInputException> {
    @Override public Response toResponse(MismatchedInputException error) {
        return ErrorMapper.response(400, "INVALID_REQUEST");
    }
}
