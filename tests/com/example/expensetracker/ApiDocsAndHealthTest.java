package com.example.expensetracker;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.context.ApplicationContext;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Guards the two things that break silently: the Swagger/OpenAPI docs and the health endpoint
 * the Docker HEALTHCHECK depends on. Both come from auto-configuration, so a broken
 * dependency or property would otherwise only surface after deployment.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@DisplayName("API docs and health")
class ApiDocsAndHealthTest {

    @Autowired
    private TestRestTemplate rest;

    @Autowired
    private ApplicationContext context;

    @Test
    @DisplayName("the application context starts")
    void contextLoads() {
        assertNotNull(context.getBean(com.example.expensetracker.controller.ExpenseController.class));
        assertNotNull(context.getBean(com.example.expensetracker.service.ExpenseService.class));
    }

    @Test
    @DisplayName("the OpenAPI document is generated and describes every endpoint")
    void openApiDocumentIsServed() {
        ResponseEntity<JsonNode> response = rest.getForEntity("/v3/api-docs", JsonNode.class);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        JsonNode doc = response.getBody();
        assertNotNull(doc);
        assertEquals("Smart Expense Tracker API", doc.get("info").get("title").asText());

        JsonNode paths = doc.get("paths");
        assertTrue(paths.has("/api/expenses"), "the collection endpoint should be documented");
        assertTrue(paths.has("/api/expenses/{id}"), "the by-id endpoint should be documented");
        assertTrue(paths.has("/api/expenses/summary"), "the summary endpoint should be documented");

        assertTrue(paths.get("/api/expenses").has("post"));
        assertTrue(paths.get("/api/expenses").has("get"));
        assertTrue(paths.get("/api/expenses/{id}").has("delete"));

        assertTrue(doc.get("components").get("schemas").has("Expense"),
                "the Expense schema should be published");
    }

    @Test
    @DisplayName("Swagger UI is reachable")
    void swaggerUiIsServed() {
        ResponseEntity<String> response = rest.getForEntity("/swagger-ui/index.html", String.class);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertTrue(response.getBody().contains("swagger-ui"),
                "the Swagger UI page should be served");
    }

    @Test
    @DisplayName("the health endpoint reports UP")
    void healthEndpointIsUp() {
        ResponseEntity<JsonNode> response = rest.getForEntity("/actuator/health", JsonNode.class);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals("UP", response.getBody().get("status").asText());
    }
}
