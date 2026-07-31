package com.example.expensetracker.model;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * A recorded expense. Immutable; {@code amount} is a {@link BigDecimal} because summing
 * {@code double} money values drifts (0.10 has no exact binary representation).
 */
@Schema(name = "Expense", description = "A recorded expense")
public record Expense(
        @Schema(description = "Server-generated identifier", example = "1")
        Long id,

        @Schema(description = "What the money was spent on", example = "Coffee")
        String title,

        @Schema(description = "Amount spent", example = "3.50")
        BigDecimal amount,

        @Schema(description = "Category the expense belongs to", example = "Food")
        String category,

        @Schema(description = "Date of the expense (yyyy-MM-dd)", example = "2025-01-10")
        LocalDate date) {

    /** @return a copy of this expense carrying the given id. */
    public Expense withId(Long newId) {
        return new Expense(newId, title, amount, category, date);
    }
}
