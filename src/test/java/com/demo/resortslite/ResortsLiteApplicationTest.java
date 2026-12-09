package com.demo.resortslite;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertNotNull;

@SpringBootTest
@ActiveProfiles("test")
class ResortsLiteApplicationTest {

    // ─────────────────────────────────────────────────────────────────────────
    // Spring context load test
    // ─────────────────────────────────────────────────────────────────────────

    @Test
    void contextLoads() {
        // Verifies that the Spring application context starts without errors
    }

    @Test
    void main_doesNotThrowException() {
        // Arrange & Act & Assert
        assertDoesNotThrow(() ->
                ResortsLiteApplication.main(new String[]{"--spring.main.web-application-type=none"}),
                "main() should not throw an exception");
    }
}
