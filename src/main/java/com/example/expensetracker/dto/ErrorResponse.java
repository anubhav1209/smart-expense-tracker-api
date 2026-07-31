package com.example.expensetracker.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.OffsetDateTime;
import java.util.Map;

/** One shape for every error response. {@code errors} appears only on validation failures. */
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(name = "Error", description = "Standard error payload")
public record ErrorResponse(

        @Schema(description = "When the error occurred", example = "2025-01-10T12:30:00Z")
        String timestamp,

        @Schema(description = "HTTP status code", example = "400")
        int status,

        @Schema(description = "HTTP status reason phrase", example = "Bad Request")
        String error,

        @Schema(description = "What went wrong", example = "Validation failed")
        String message,

        @Schema(description = "Request path that produced the error", example = "/api/expenses")
        String path,

        @Schema(description = "Field-by-field validation messages",
                example = "{\"amount\": \"amount must be greater than 0\"}")
        Map<String, String> errors) {

    public ErrorResponse(int status, String error, String message, String path) {
        this(OffsetDateTime.now().toString(), status, error, message, path, null);
    }

    /** @return a copy of this response carrying per-field validation messages. */
    public ErrorResponse withErrors(Map<String, String> fieldErrors) {
        return new ErrorResponse(timestamp, status, error, message, path, fieldErrors);
    }
}
