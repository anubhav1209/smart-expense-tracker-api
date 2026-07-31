package com.example.expensetracker.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.servers.Server;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

/**
 * API metadata for the generated OpenAPI document. Paths, schemas and status codes are
 * derived by springdoc from the controllers and DTOs, so the docs cannot drift from the code.
 */
@Configuration
public class OpenApiConfig {

    @Value("${server.port:8080}")
    private int serverPort;

    @Bean
    public OpenAPI expenseTrackerOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("Smart Expense Tracker API")
                        .description("Add, list, filter, total up and delete personal expenses. "
                                + "Expenses are held in memory, so a restart clears them.")
                        .version("1.0.0")
                        .license(new License().name("MIT")))
                .servers(List.of(new Server()
                        .url("http://localhost:" + serverPort)
                        .description("Local server")));
    }
}
