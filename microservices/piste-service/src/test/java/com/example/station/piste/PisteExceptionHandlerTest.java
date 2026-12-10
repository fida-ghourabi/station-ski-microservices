package com.example.station.piste;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.CannotCreateTransactionException;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PisteExceptionHandlerTest {
    @Test
    void reportsDatabaseOutageAsServiceUnavailable() {
        PisteExceptionHandler handler = new PisteExceptionHandler();

        ResponseEntity<Map<String, Object>> response =
                handler.databaseUnavailable(new DataAccessResourceFailureException("database offline"));

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, response.getStatusCode());
        assertEquals("Base de données du service Piste indisponible", response.getBody().get("message"));
    }

    @Test
    void reportsTransactionCreationFailureAsServiceUnavailable() {
        PisteExceptionHandler handler = new PisteExceptionHandler();

        ResponseEntity<Map<String, Object>> response =
                handler.databaseUnavailable(new CannotCreateTransactionException("database offline"));

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, response.getStatusCode());
    }
}
