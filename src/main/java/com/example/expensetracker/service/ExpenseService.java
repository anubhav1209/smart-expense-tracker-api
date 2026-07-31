package com.example.expensetracker.service;

import com.example.expensetracker.dto.ExpenseRequest;
import com.example.expensetracker.dto.SummaryResponse;
import com.example.expensetracker.exception.ExpenseNotFoundException;
import com.example.expensetracker.model.Expense;

import java.util.List;

/**
 * Business operations on expenses. The controller depends on this interface, not on a
 * concrete class, so storage can change without touching the web layer and the HTTP tests
 * can mock it.
 *
 * @see com.example.expensetracker.service.impl.ExpenseServiceImpl
 */
public interface ExpenseService {

    /** @return the stored expense, including its server-generated id. */
    Expense addExpense(ExpenseRequest request);

    /**
     * @param category filter matched case-insensitively; {@code null} or blank means no filter
     * @return matching expenses ordered by id, empty when nothing matches
     */
    List<Expense> getExpenses(String category);

    /** @throws ExpenseNotFoundException if no expense has that id */
    Expense getById(Long id);

    /** @throws ExpenseNotFoundException if no expense has that id */
    void deleteExpense(Long id);

    /** @return total spend, number of expenses counted, and the total per category. */
    SummaryResponse getSummary();
}
