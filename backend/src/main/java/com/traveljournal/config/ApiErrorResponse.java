package com.traveljournal.config;

import jakarta.servlet.http.HttpServletRequest;
import java.time.Instant;
import java.util.UUID;

public record ApiErrorResponse(String code, String message, Object details, String requestId, Instant timestamp) {
    public static final String REQUEST_ID_ATTRIBUTE = ApiErrorResponse.class.getName() + ".requestId";

    public static ApiErrorResponse create(String code, String message, Object details, HttpServletRequest request) {
        Object requestId = request.getAttribute(REQUEST_ID_ATTRIBUTE);
        return new ApiErrorResponse(code, message, details,
                requestId instanceof String value ? value : UUID.randomUUID().toString(), Instant.now());
    }
}
