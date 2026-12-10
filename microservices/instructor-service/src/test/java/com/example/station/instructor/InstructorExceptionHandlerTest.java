package com.example.station.instructor;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.CannotCreateTransactionException;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class InstructorExceptionHandlerTest {
    @Test
    void reportsDatabaseOutageAsServiceUnavailable() {
        InstructorExceptionHandler handler = new InstructorExceptionHandler();

        ResponseEntity<Map<String, String>> response =
                handler.databaseUnavailable(new DataAccessResourceFailureException("database offline"));

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, response.getStatusCode());
        assertEquals("Base de données du service Moniteur indisponible", response.getBody().get("message"));
    }

    @Test
    void reportsTransactionCreationFailureAsServiceUnavailable() {
        InstructorExceptionHandler handler = new InstructorExceptionHandler();

        ResponseEntity<Map<String, String>> response =
                handler.databaseUnavailable(new CannotCreateTransactionException("database offline"));

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, response.getStatusCode());
    }
}
