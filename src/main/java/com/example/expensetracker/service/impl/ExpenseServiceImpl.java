package com.example.expensetracker.service.impl;

import com.example.expensetracker.dto.ExpenseRequest;
import com.example.expensetracker.dto.SummaryResponse;
import com.example.expensetracker.exception.ExpenseNotFoundException;
import com.example.expensetracker.model.Expense;
import com.example.expensetracker.repository.ExpenseRepository;
import com.example.expensetracker.service.ExpenseService;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

/** Default {@link ExpenseService}, backed by the in-memory {@link ExpenseRepository}. */
@Service
public class ExpenseServiceImpl implements ExpenseService {

    private static final int MONEY_SCALE = 2;

    private final ExpenseRepository repository;

    public ExpenseServiceImpl(ExpenseRepository repository) {
        this.repository = repository;
    }

    /** Title and category are trimmed so " Food" and "Food" are not two categories. */
    @Override
    public Expense addExpense(ExpenseRequest request) {
        return repository.save(new Expense(
                null,
                request.title().trim(),
                request.amount(),
                request.category().trim(),
                request.date()));
    }

    @Override
    public List<Expense> getExpenses(String category) {
        List<Expense> all = repository.findAll();
        if (category == null || category.isBlank()) {
            return all;
        }
        String wanted = category.trim();
        return all.stream()
                .filter(e -> e.category().equalsIgnoreCase(wanted))
                .toList();
    }

    @Override
    public Expense getById(Long id) {
        return repository.findById(id).orElseThrow(() -> new ExpenseNotFoundException(id));
    }

    @Override
    public void deleteExpense(Long id) {
        if (!repository.deleteById(id)) {
            throw new ExpenseNotFoundException(id);
        }
    }

    /**
     * Categories are grouped case-insensitively to match how filtering behaves, keeping the
     * first-seen spelling; keys come back alphabetically so the response is deterministic.
     */
    @Override
    public SummaryResponse getSummary() {
        List<Expense> all = repository.findAll();

        BigDecimal total = all.stream()
                .map(Expense::amount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        Map<String, BigDecimal> byCategory = all.stream()
                .collect(Collectors.groupingBy(
                        Expense::category,
                        () -> new TreeMap<>(String.CASE_INSENSITIVE_ORDER),
                        Collectors.reducing(BigDecimal.ZERO, Expense::amount, BigDecimal::add)));
        byCategory.replaceAll((category, sum) -> money(sum));

        return new SummaryResponse(money(total), all.size(), byCategory);
    }

    /** Fixes the display scale only — validation already caps input at 2 decimals. */
    private BigDecimal money(BigDecimal value) {
        return value.setScale(MONEY_SCALE, RoundingMode.HALF_UP);
    }
}
