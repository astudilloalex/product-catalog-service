package com.alexastudillo.productcatalog.api;

import com.fasterxml.jackson.core.JsonProcessingException;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;

@Provider
public class JsonErrorMapper implements ExceptionMapper<JsonProcessingException> {
    @Override public Response toResponse(JsonProcessingException error) {
        return ErrorMapper.response(400, "INVALID_REQUEST");
    }
}
