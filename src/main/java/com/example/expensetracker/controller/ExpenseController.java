package com.example.expensetracker.controller;

import com.example.expensetracker.dto.ErrorResponse;
import com.example.expensetracker.dto.ExpenseRequest;
import com.example.expensetracker.dto.SummaryResponse;
import com.example.expensetracker.model.Expense;
import com.example.expensetracker.service.ExpenseService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/expenses")
@Tag(name = "Expenses", description = "Create, view, summarise and delete personal expenses")
public class ExpenseController {

    private static final String ERROR_JSON = "application/json";

    private final ExpenseService service;

    public ExpenseController(ExpenseService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Add a new expense")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Expense created"),
            @ApiResponse(responseCode = "400", description = "Validation failed or malformed body",
                    content = @Content(mediaType = ERROR_JSON,
                            schema = @Schema(implementation = ErrorResponse.class)))
    })
    public Expense add(@Valid @RequestBody ExpenseRequest request) {
        return service.addExpense(request);
    }

    @GetMapping
    @Operation(summary = "List expenses", description = "Ordered by id. Pass ?category= to filter.")
    @ApiResponse(responseCode = "200", description = "Matching expenses, empty array if none")
    public List<Expense> list(
            @RequestParam(required = false)
            @Parameter(description = "Category to filter by, case-insensitive", example = "Food")
            String category) {
        return service.getExpenses(category);
    }

    @GetMapping("/summary")
    @Operation(summary = "Total spend",
            description = "Overall total plus a per-category breakdown, grouped case-insensitively.")
    @ApiResponse(responseCode = "200", description = "Totals computed")
    public SummaryResponse summary() {
        return service.getSummary();
    }

    // Declared after /summary so the literal path is never shadowed by this template.
    @GetMapping("/{id}")
    @Operation(summary = "Get a single expense by id")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Expense found"),
            @ApiResponse(responseCode = "404", description = "No expense with that id",
                    content = @Content(mediaType = ERROR_JSON,
                            schema = @Schema(implementation = ErrorResponse.class)))
    })
    public Expense getOne(@PathVariable @Parameter(example = "1") Long id) {
        return service.getById(id);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Delete an expense by id")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Expense deleted"),
            @ApiResponse(responseCode = "404", description = "No expense with that id",
                    content = @Content(mediaType = ERROR_JSON,
                            schema = @Schema(implementation = ErrorResponse.class)))
    })
    public void delete(@PathVariable @Parameter(example = "1") Long id) {
        service.deleteExpense(id);
    }
}
