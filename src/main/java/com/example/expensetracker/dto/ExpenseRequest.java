package com.example.expensetracker.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Payload for creating an expense. Constraint failures become a 400 with per-field
 * messages (see GlobalExceptionHandler). No id here — the server generates it.
 */
@Schema(name = "ExpenseRequest", description = "Details of the expense to record")
public record ExpenseRequest(

        @NotBlank(message = "title is required")
        @Size(max = 120, message = "title must be at most 120 characters")
        @Schema(description = "What the money was spent on", example = "Coffee", maxLength = 120)
        String title,

        @NotNull(message = "amount is required")
        @Positive(message = "amount must be greater than 0")
        @Digits(integer = 12, fraction = 2, message = "amount must have at most 2 decimal places")
        @Schema(description = "Amount spent, up to 2 decimal places", example = "3.50")
        BigDecimal amount,

        @NotBlank(message = "category is required")
        @Size(max = 60, message = "category must be at most 60 characters")
        @Schema(description = "Category, matched case-insensitively", example = "Food", maxLength = 60)
        String category,

        @NotNull(message = "date is required")
        @Schema(description = "Date of the expense in ISO format", example = "2025-01-10")
        LocalDate date) {
}
