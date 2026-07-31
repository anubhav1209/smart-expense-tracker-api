package com.example.expensetracker;

import com.example.expensetracker.dto.ExpenseRequest;
import com.example.expensetracker.dto.SummaryResponse;
import com.example.expensetracker.exception.ExpenseNotFoundException;
import com.example.expensetracker.model.Expense;
import com.example.expensetracker.repository.ExpenseRepository;
import com.example.expensetracker.service.ExpenseService;
import com.example.expensetracker.service.impl.ExpenseServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Business-logic tests. No Spring context: the impl is built on a fresh repository. */
@DisplayName("ExpenseServiceImpl")
class ExpenseServiceImplTest {

    private static final LocalDate JAN_10 = LocalDate.of(2025, 1, 10);

    private ExpenseService service;

    @BeforeEach
    void setUp() {
        service = new ExpenseServiceImpl(new ExpenseRepository());
    }

    private static ExpenseRequest request(String title, String amount, String category, LocalDate date) {
        return new ExpenseRequest(title, new BigDecimal(amount), category, date);
    }

    private Expense add(String title, String amount, String category) {
        return service.addExpense(request(title, amount, category, JAN_10));
    }

    @Nested
    @DisplayName("addExpense")
    class AddExpense {

        @Test
        @DisplayName("assigns an id and stores the expense")
        void assignsIdAndStores() {
            Expense saved = add("Coffee", "3.50", "Food");

            assertNotNull(saved.id());
            assertEquals("Coffee", saved.title());
            assertEquals("Food", saved.category());
            assertEquals(JAN_10, saved.date());
            assertEquals(0, new BigDecimal("3.50").compareTo(saved.amount()));
            assertEquals(1, service.getExpenses(null).size());
        }

        @Test
        @DisplayName("hands out increasing ids")
        void idsIncrease() {
            assertEquals(1L, add("Coffee", "3.50", "Food").id());
            assertEquals(2L, add("Lunch", "8.00", "Food").id());
        }

        @Test
        @DisplayName("never reuses an id after a delete")
        void doesNotReuseIds() {
            service.deleteExpense(add("Coffee", "3.50", "Food").id());

            assertEquals(2L, add("Lunch", "8.00", "Food").id());
        }

        @Test
        @DisplayName("trims whitespace around title and category")
        void trimsInput() {
            Expense saved = add("  Coffee  ", "3.50", "  Food  ");

            assertEquals("Coffee", saved.title());
            assertEquals("Food", saved.category());
        }
    }

    @Nested
    @DisplayName("getExpenses")
    class GetExpenses {

        @Test
        @DisplayName("returns everything when no category is given")
        void returnsAll() {
            add("Coffee", "3.50", "Food");
            add("Bus fare", "2.00", "Transport");

            assertEquals(2, service.getExpenses(null).size());
            assertEquals(2, service.getExpenses("").size());
            assertEquals(2, service.getExpenses("   ").size(), "a blank filter means no filter");
        }

        @Test
        @DisplayName("filters by category, ignoring case")
        void filtersByCategoryCaseInsensitive() {
            add("Coffee", "3.50", "Food");
            add("Bus fare", "2.00", "Transport");

            List<Expense> food = service.getExpenses("food");

            assertEquals(1, food.size());
            assertEquals("Coffee", food.get(0).title());
        }

        @Test
        @DisplayName("returns an empty list for an unknown category")
        void unknownCategoryIsEmpty() {
            add("Coffee", "3.50", "Food");

            assertTrue(service.getExpenses("Holiday").isEmpty());
        }

        @Test
        @DisplayName("keeps results in id order")
        void keepsInsertionOrder() {
            for (int i = 1; i <= 20; i++) {
                add("Item " + i, "1.00", "Misc");
            }

            List<Expense> all = service.getExpenses(null);

            for (int i = 0; i < all.size(); i++) {
                assertEquals(i + 1L, all.get(i).id(), "expenses must come back ordered by id");
            }
        }
    }

    @Nested
    @DisplayName("getSummary")
    class GetSummary {

        @Test
        @DisplayName("computes the overall total and per-category totals")
        void computesTotals() {
            add("Coffee", "3.50", "Food");
            add("Lunch", "8.00", "Food");
            add("Bus fare", "2.00", "Transport");

            SummaryResponse summary = service.getSummary();

            assertEquals(0, new BigDecimal("13.50").compareTo(summary.total()));
            assertEquals(3, summary.count());
            assertEquals(0, new BigDecimal("11.50").compareTo(summary.byCategory().get("Food")));
            assertEquals(0, new BigDecimal("2.00").compareTo(summary.byCategory().get("Transport")));
        }

        @Test
        @DisplayName("is zero for an empty tracker")
        void emptyTracker() {
            SummaryResponse summary = service.getSummary();

            assertEquals(0, BigDecimal.ZERO.compareTo(summary.total()));
            assertEquals(0, summary.count());
            assertTrue(summary.byCategory().isEmpty());
        }

        @Test
        @DisplayName("groups categories case-insensitively, like the filter does")
        void groupsCategoriesCaseInsensitively() {
            add("Coffee", "3.50", "Food");
            add("Lunch", "8.00", "food");
            add("Dinner", "1.00", "FOOD");

            SummaryResponse summary = service.getSummary();

            assertEquals(1, summary.byCategory().size(), "Food/food/FOOD must be one bucket");
            assertEquals(0, new BigDecimal("12.50").compareTo(summary.byCategory().get("Food")));
            assertEquals(0, new BigDecimal("12.50").compareTo(summary.byCategory().get("fOoD")));
        }

        @Test
        @DisplayName("adds money exactly, with no floating-point drift")
        void addsMoneyExactly() {
            // as doubles, 0.10 ten times gives 0.9999999999999999
            for (int i = 0; i < 10; i++) {
                add("Item " + i, "0.10", "Misc");
            }

            assertEquals(new BigDecimal("1.00"), service.getSummary().total());
        }

        @Test
        @DisplayName("reports totals with two decimal places")
        void usesTwoDecimalPlaces() {
            add("Coffee", "3.5", "Food");

            assertEquals("3.50", service.getSummary().total().toPlainString());
        }

        @Test
        @DisplayName("drops a category once its last expense is deleted")
        void emptiedCategoryDisappears() {
            add("Coffee", "3.50", "Food");
            service.deleteExpense(add("Bus fare", "2.00", "Transport").id());

            assertNull(service.getSummary().byCategory().get("Transport"));
        }
    }

    @Nested
    @DisplayName("getById / deleteExpense")
    class GetAndDelete {

        @Test
        @DisplayName("finds a stored expense by id")
        void getByIdFindsExpense() {
            Expense saved = add("Coffee", "3.50", "Food");

            assertEquals(saved, service.getById(saved.id()));
        }

        @Test
        @DisplayName("throws for an unknown id, naming it in the message")
        void getByIdMissingThrows() {
            ExpenseNotFoundException ex =
                    assertThrows(ExpenseNotFoundException.class, () -> service.getById(999L));

            assertTrue(ex.getMessage().contains("999"));
        }

        @Test
        @DisplayName("removes an existing expense")
        void deleteRemovesExisting() {
            Expense saved = add("Coffee", "3.50", "Food");

            service.deleteExpense(saved.id());

            assertTrue(service.getExpenses(null).isEmpty());
            assertThrows(ExpenseNotFoundException.class, () -> service.getById(saved.id()));
        }

        @Test
        @DisplayName("throws when deleting an unknown id")
        void deleteMissingThrows() {
            assertThrows(ExpenseNotFoundException.class, () -> service.deleteExpense(999L));
        }

        @Test
        @DisplayName("throws when deleting the same id twice")
        void deleteTwiceThrows() {
            Expense saved = add("Coffee", "3.50", "Food");
            service.deleteExpense(saved.id());

            assertThrows(ExpenseNotFoundException.class, () -> service.deleteExpense(saved.id()));
        }
    }
}
