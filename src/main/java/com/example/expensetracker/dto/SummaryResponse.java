package com.example.expensetracker.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.util.Map;

/** Total spend overall, how many expenses it covers, and the per-category breakdown. */
@Schema(name = "Summary", description = "Total spend overall and grouped by category")
public record SummaryResponse(

        @Schema(description = "Total of every recorded expense", example = "13.50")
        BigDecimal total,

        @Schema(description = "Number of expenses included in the total", example = "3")
        int count,

        @Schema(description = "Total per category, grouped case-insensitively",
                example = "{\"Food\": 11.50, \"Transport\": 2.00}")
        Map<String, BigDecimal> byCategory) {
}
