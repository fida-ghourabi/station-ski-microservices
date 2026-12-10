package com.example.station.course.api;

import org.axonframework.axonserver.connector.AxonServerException;
import org.axonframework.axonserver.connector.command.AxonServerCommandDispatchException;
import org.axonframework.axonserver.connector.query.AxonServerQueryDispatchException;
import org.axonframework.commandhandling.CommandExecutionException;
import org.axonframework.queryhandling.QueryExecutionException;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AxonFailureExceptionHandlerTest {
    private final CourseExceptionHandler handler = new CourseExceptionHandler();

    @Test
    void reportsCommandDispatchOutageAsServiceUnavailable() {
        AxonServerCommandDispatchException failure =
                new AxonServerCommandDispatchException("dispatch failed", "connection refused", null);

        ResponseEntity<Map<String, Object>> response = handler.axonUnavailable(failure);

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, response.getStatusCode());
        assertEquals("Le stockage des événements Cours est indisponible", response.getBody().get("message"));
    }

    @Test
    void reportsQueryDispatchOutageAsServiceUnavailable() {
        AxonServerQueryDispatchException failure =
                new AxonServerQueryDispatchException("query failed", "connection refused");

        ResponseEntity<Map<String, Object>> response = handler.axonUnavailable(failure);

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, response.getStatusCode());
    }

    @Test
    void recognizesAxonDispatchFailureWrappedByCommandExecution() {
        AxonServerCommandDispatchException dispatchFailure =
                new AxonServerCommandDispatchException("dispatch failed", "connection refused", null);
        CommandExecutionException failure =
                new CommandExecutionException("command failed", dispatchFailure);

        ResponseEntity<Map<String, Object>> response = handler.rejectedCommand(failure);

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, response.getStatusCode());
    }

    @Test
    void recognizesAxonServerExceptionWrappedByCommandExecution() {
        AxonServerException serverFailure = new AxonServerException("dispatch failed", "AXONIQ-4003");
        CommandExecutionException failure = new CommandExecutionException("command failed", serverFailure);

        ResponseEntity<Map<String, Object>> response = handler.rejectedCommand(failure);

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, response.getStatusCode());
    }

    @Test
    void recognizesAxonDispatchFailureWrappedByQueryExecution() {
        AxonServerQueryDispatchException dispatchFailure =
                new AxonServerQueryDispatchException("query failed", "connection refused");
        QueryExecutionException failure = new QueryExecutionException("query failed", dispatchFailure);

        ResponseEntity<Map<String, Object>> response = handler.failedQuery(failure);

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, response.getStatusCode());
    }
}
