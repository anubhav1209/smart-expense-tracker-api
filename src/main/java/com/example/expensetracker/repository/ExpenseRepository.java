package com.example.expensetracker.repository;

import com.example.expensetracker.model.Expense;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentSkipListMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * In-memory store — no database needed for this assignment. Replacing this one class with a
 * JSON-file or JPA implementation would not affect any other layer.
 *
 * <p>Sorted map, not a hash map: hash iteration order is unspecified, which would make list
 * responses non-deterministic.
 */
@Repository
public class ExpenseRepository {

    private final Map<Long, Expense> store = new ConcurrentSkipListMap<>();
    private final AtomicLong idSequence = new AtomicLong(0);

    /** Assigns an id when the expense does not have one yet. */
    public Expense save(Expense expense) {
        Expense stored = expense.id() == null
                ? expense.withId(idSequence.incrementAndGet())
                : expense;
        store.put(stored.id(), stored);
        return stored;
    }

    /** @return all expenses, ordered by id ascending. */
    public List<Expense> findAll() {
        return new ArrayList<>(store.values());
    }

    public Optional<Expense> findById(Long id) {
        return Optional.ofNullable(store.get(id));
    }

    /** @return {@code true} if an expense existed for this id and was removed. */
    public boolean deleteById(Long id) {
        return store.remove(id) != null;
    }
}
