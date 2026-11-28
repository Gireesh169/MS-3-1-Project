package com.klu.controller;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

class FallbackControllerTest {

    private FallbackController fallbackController;

    @BeforeEach
    void setUp() {
        fallbackController = new FallbackController();
    }

    @Test
    void authFallback_ShouldReturnServiceUnavailable() {
        ResponseEntity<Map<String, Object>> response = fallbackController.authFallback();

        assertNotNull(response);
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, response.getStatusCode());
        assertEquals("AUTHENTICATIONSERVICE", response.getBody().get("service"));
        assertEquals("Authentication service is temporarily unavailable", response.getBody().get("message"));
    }

    @Test
    void contentFallback_ShouldReturnServiceUnavailable() {
        ResponseEntity<Map<String, Object>> response = fallbackController.contentFallback();

        assertNotNull(response);
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, response.getStatusCode());
        assertEquals("CONTENT-SERVICE", response.getBody().get("service"));
        assertEquals("Content service is temporarily unavailable", response.getBody().get("message"));
    }

    @Test
    void accessFallback_ShouldReturnServiceUnavailable() {
        ResponseEntity<Map<String, Object>> response = fallbackController.accessFallback();

        assertNotNull(response);
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, response.getStatusCode());
        assertEquals("ACCESS-SERVICE", response.getBody().get("service"));
        assertEquals("Access service is temporarily unavailable", response.getBody().get("message"));
    }
}
