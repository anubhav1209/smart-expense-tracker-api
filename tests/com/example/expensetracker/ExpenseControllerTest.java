package com.example.expensetracker;

import com.example.expensetracker.controller.ExpenseController;
import com.example.expensetracker.dto.SummaryResponse;
import com.example.expensetracker.exception.ExpenseNotFoundException;
import com.example.expensetracker.model.Expense;
import com.example.expensetracker.service.ExpenseService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.hamcrest.Matchers.closeTo;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * HTTP contract only: routing, status codes, JSON shape, validation, error handling. The
 * service is mocked, so a failure here points at the controller or the exception handler.
 */
@WebMvcTest(ExpenseController.class)
@DisplayName("ExpenseController (HTTP layer)")
class ExpenseControllerTest {

    private static final String PATH = "/api/expenses";

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private ExpenseService service;

    private static Expense coffee() {
        return new Expense(1L, "Coffee", new BigDecimal("3.50"), "Food", LocalDate.of(2025, 1, 10));
    }

    @Test
    @DisplayName("POST returns 201 with the created expense")
    void addExpenseValidReturns201() throws Exception {
        when(service.addExpense(any())).thenReturn(coffee());

        String body = """
                {"title":"Coffee","amount":3.50,"category":"Food","date":"2025-01-10"}""";

        mockMvc.perform(post(PATH).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.title").value("Coffee"))
                .andExpect(jsonPath("$.amount").value(closeTo(3.50, 0.001)))
                .andExpect(jsonPath("$.category").value("Food"))
                .andExpect(jsonPath("$.date").value("2025-01-10"));
    }

    @Test
    @DisplayName("POST with a blank title and negative amount returns 400 with per-field errors")
    void addExpenseInvalidReturns400() throws Exception {
        String body = """
                {"title":"","amount":-5,"category":"Food","date":"2025-01-10"}""";

        mockMvc.perform(post(PATH).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Validation failed"))
                .andExpect(jsonPath("$.errors.title").exists())
                .andExpect(jsonPath("$.errors.amount").exists());
    }

    @Test
    @DisplayName("POST with missing fields reports every missing field")
    void addExpenseMissingFieldsReturns400() throws Exception {
        mockMvc.perform(post(PATH).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.title").exists())
                .andExpect(jsonPath("$.errors.amount").exists())
                .andExpect(jsonPath("$.errors.category").exists())
                .andExpect(jsonPath("$.errors.date").exists());
    }

    @Test
    @DisplayName("POST with more than 2 decimal places on amount returns 400")
    void addExpenseTooManyDecimalsReturns400() throws Exception {
        String body = """
                {"title":"Coffee","amount":3.555,"category":"Food","date":"2025-01-10"}""";

        mockMvc.perform(post(PATH).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.amount").exists());
    }

    @Test
    @DisplayName("POST with a non-ISO date returns 400 rather than 500")
    void addExpenseBadDateFormatReturns400() throws Exception {
        String body = """
                {"title":"Coffee","amount":3.50,"category":"Food","date":"10-01-2025"}""";

        mockMvc.perform(post(PATH).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    @DisplayName("POST with broken JSON returns 400 rather than 500")
    void addExpenseMalformedJsonReturns400() throws Exception {
        mockMvc.perform(post(PATH).contentType(MediaType.APPLICATION_JSON).content("{not json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    @DisplayName("GET returns all expenses")
    void listExpensesReturnsAll() throws Exception {
        when(service.getExpenses(null)).thenReturn(List.of(coffee()));

        mockMvc.perform(get(PATH))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].title").value("Coffee"));
    }

    @Test
    @DisplayName("GET ?category= passes the filter through to the service")
    void listExpensesWithCategoryFilter() throws Exception {
        when(service.getExpenses("Food")).thenReturn(List.of(coffee()));

        mockMvc.perform(get(PATH).param("category", "Food"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].category").value("Food"));

        verify(service).getExpenses(eq("Food"));
    }

    @Test
    @DisplayName("GET returns an empty array, not 404, when nothing matches")
    void listExpensesEmptyIsOk() throws Exception {
        when(service.getExpenses("Holiday")).thenReturn(List.of());

        mockMvc.perform(get(PATH).param("category", "Holiday"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    @DisplayName("GET /{id} returns the expense")
    void getOneReturnsExpense() throws Exception {
        when(service.getById(1L)).thenReturn(coffee());

        mockMvc.perform(get(PATH + "/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1));
    }

    @Test
    @DisplayName("GET /{id} returns 404 for an unknown id")
    void getOneMissingReturns404() throws Exception {
        when(service.getById(999L)).thenThrow(new ExpenseNotFoundException(999L));

        mockMvc.perform(get(PATH + "/999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.path").value(PATH + "/999"));
    }

    @Test
    @DisplayName("GET /{id} with a non-numeric id returns 400")
    void getOneNonNumericIdReturns400() throws Exception {
        mockMvc.perform(get(PATH + "/abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    @DisplayName("GET /summary returns the total, count and per-category breakdown")
    void summaryReturnsTotals() throws Exception {
        when(service.getSummary()).thenReturn(new SummaryResponse(
                new BigDecimal("13.50"), 2, Map.of("Food", new BigDecimal("13.50"))));

        mockMvc.perform(get(PATH + "/summary"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(closeTo(13.50, 0.001)))
                .andExpect(jsonPath("$.count").value(2))
                .andExpect(jsonPath("$.byCategory.Food").value(closeTo(13.50, 0.001)));
    }

    @Test
    @DisplayName("GET /summary is not swallowed by the /{id} route")
    void summaryIsNotTreatedAsAnId() throws Exception {
        when(service.getSummary()).thenReturn(
                new SummaryResponse(BigDecimal.ZERO.setScale(2), 0, Map.of()));

        mockMvc.perform(get(PATH + "/summary"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.count").value(0));

        verify(service).getSummary();
    }

    @Test
    @DisplayName("DELETE returns 204 with no body")
    void deleteExpenseReturns204() throws Exception {
        doNothing().when(service).deleteExpense(1L);

        mockMvc.perform(delete(PATH + "/1"))
                .andExpect(status().isNoContent());

        verify(service).deleteExpense(1L);
    }

    @Test
    @DisplayName("DELETE returns 404 for an unknown id")
    void deleteExpenseMissingReturns404() throws Exception {
        doThrow(new ExpenseNotFoundException(999L)).when(service).deleteExpense(999L);

        mockMvc.perform(delete(PATH + "/999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").value("Expense not found with id: 999"));
    }

    @Test
    @DisplayName("An unsupported method returns 405, not 500")
    void unsupportedMethodReturns405() throws Exception {
        mockMvc.perform(put(PATH).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.status").value(405));
    }
}
