package com.example.expensetracker;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * End-to-end against a real HTTP server, with the real service and repository wired in.
 *
 * <p>One test method on purpose: the store is in memory and lives as long as the context, so
 * splitting the lifecycle would make the methods depend on execution order.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@DisplayName("Expense API (end to end)")
class ExpenseApiIntegrationTest {

    private static final String PATH = "/api/expenses";

    @Autowired
    private TestRestTemplate rest;

    private ResponseEntity<JsonNode> postExpense(String json) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        return rest.postForEntity(PATH, new HttpEntity<>(json, headers), JsonNode.class);
    }

    @Test
    @DisplayName("add -> list -> filter -> summary -> get -> delete")
    void fullExpenseLifecycle() {
        // --- starts empty ---
        ResponseEntity<JsonNode> initial = rest.getForEntity(PATH, JsonNode.class);
        assertEquals(HttpStatus.OK, initial.getStatusCode());
        assertEquals(0, initial.getBody().size(), "the in-memory tracker should start empty");

        // --- add three expenses ---
        ResponseEntity<JsonNode> coffee = postExpense("""
                {"title":"Coffee","amount":3.50,"category":"Food","date":"2025-01-10"}""");
        assertEquals(HttpStatus.CREATED, coffee.getStatusCode());
        long coffeeId = coffee.getBody().get("id").asLong();
        assertTrue(coffeeId > 0, "the server must generate an id");
        assertEquals("Coffee", coffee.getBody().get("title").asText());

        ResponseEntity<JsonNode> lunch = postExpense("""
                {"title":"Lunch","amount":8.00,"category":"Food","date":"2025-01-11"}""");
        assertEquals(HttpStatus.CREATED, lunch.getStatusCode());

        ResponseEntity<JsonNode> bus = postExpense("""
                {"title":"Bus fare","amount":2.00,"category":"Transport","date":"2025-01-11"}""");
        assertEquals(HttpStatus.CREATED, bus.getStatusCode());
        long busId = bus.getBody().get("id").asLong();

        // --- list them all ---
        ResponseEntity<JsonNode> all = rest.getForEntity(PATH, JsonNode.class);
        assertEquals(HttpStatus.OK, all.getStatusCode());
        assertEquals(3, all.getBody().size());

        // --- filter by category (case-insensitively) ---
        ResponseEntity<JsonNode> food = rest.getForEntity(PATH + "?category=food", JsonNode.class);
        assertEquals(HttpStatus.OK, food.getStatusCode());
        assertEquals(2, food.getBody().size(), "?category=food must match the Food expenses");

        ResponseEntity<JsonNode> none = rest.getForEntity(PATH + "?category=Holiday", JsonNode.class);
        assertEquals(HttpStatus.OK, none.getStatusCode());
        assertEquals(0, none.getBody().size(), "an unmatched filter returns an empty array, not 404");

        // --- summary: overall total and per category ---
        ResponseEntity<JsonNode> summary = rest.getForEntity(PATH + "/summary", JsonNode.class);
        assertEquals(HttpStatus.OK, summary.getStatusCode());
        assertEquals(0, new BigDecimal("13.50").compareTo(summary.getBody().get("total").decimalValue()));
        assertEquals(3, summary.getBody().get("count").asInt());
        JsonNode byCategory = summary.getBody().get("byCategory");
        assertEquals(0, new BigDecimal("11.50").compareTo(byCategory.get("Food").decimalValue()));
        assertEquals(0, new BigDecimal("2.00").compareTo(byCategory.get("Transport").decimalValue()));

        // --- fetch one ---
        ResponseEntity<JsonNode> one = rest.getForEntity(PATH + "/" + coffeeId, JsonNode.class);
        assertEquals(HttpStatus.OK, one.getStatusCode());
        assertEquals("Coffee", one.getBody().get("title").asText());

        // --- validation failure ---
        ResponseEntity<JsonNode> invalid = postExpense("""
                {"title":"","amount":-1,"category":"Food","date":"2025-01-10"}""");
        assertEquals(HttpStatus.BAD_REQUEST, invalid.getStatusCode());
        assertTrue(invalid.getBody().get("errors").has("title"));
        assertTrue(invalid.getBody().get("errors").has("amount"));

        // --- unknown id ---
        ResponseEntity<JsonNode> missing = rest.getForEntity(PATH + "/424242", JsonNode.class);
        assertEquals(HttpStatus.NOT_FOUND, missing.getStatusCode());
        assertEquals(404, missing.getBody().get("status").asInt());

        // --- delete, then confirm it is gone and the totals changed ---
        ResponseEntity<Void> deleted =
                rest.exchange(PATH + "/" + busId, HttpMethod.DELETE, null, Void.class);
        assertEquals(HttpStatus.NO_CONTENT, deleted.getStatusCode());

        ResponseEntity<JsonNode> deletedAgain =
                rest.exchange(PATH + "/" + busId, HttpMethod.DELETE, null, JsonNode.class);
        assertEquals(HttpStatus.NOT_FOUND, deletedAgain.getStatusCode(),
                "deleting the same expense twice must not succeed silently");

        ResponseEntity<JsonNode> afterDelete = rest.getForEntity(PATH + "/summary", JsonNode.class);
        assertEquals(0, new BigDecimal("11.50")
                .compareTo(afterDelete.getBody().get("total").decimalValue()));
        assertEquals(2, afterDelete.getBody().get("count").asInt());
        assertTrue(afterDelete.getBody().get("byCategory").get("Transport") == null,
                "an emptied category should disappear from the breakdown");

        // --- tidy up so the shared in-memory store is left clean ---
        rest.exchange(PATH + "/" + coffeeId, HttpMethod.DELETE, null, Void.class);
        rest.exchange(PATH + "/" + lunch.getBody().get("id").asLong(), HttpMethod.DELETE, null,
                Void.class);
    }
}
