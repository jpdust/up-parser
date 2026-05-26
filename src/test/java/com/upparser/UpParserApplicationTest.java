package com.upparser;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import static org.assertj.core.api.Assertions.assertThatCode;

/**
 * Verifies that the Spring application context loads successfully and that
 * the {@code main()} entry point is exercisable.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class UpParserApplicationTest {

    private static final String ENDPOINT =
            System.getenv().getOrDefault("DYNAMODB_ENDPOINT", "http://localhost:8000");

    @DynamicPropertySource
    static void props(DynamicPropertyRegistry registry) {
        registry.add("aws.dynamodb.endpoint", () -> ENDPOINT);
    }

    @Test
    void contextLoads() {
        // Confirms the full application context starts without errors
    }

    @Test
    void main_startsApplicationWithoutError() {
        assertThatCode(() -> UpParserApplication.main(new String[]{
                "--spring.main.web-application-type=none",
                "--spring.profiles.active=test",
                "--aws.dynamodb.endpoint=" + ENDPOINT
        })).doesNotThrowAnyException();
    }
}
