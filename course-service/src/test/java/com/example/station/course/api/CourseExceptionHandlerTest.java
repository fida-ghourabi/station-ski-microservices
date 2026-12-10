package com.example.station.course.api;

import org.axonframework.queryhandling.QueryExecutionException;
import org.junit.jupiter.api.Test;
import org.hibernate.exception.JDBCConnectionException;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.CannotCreateTransactionException;

import java.sql.SQLException;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CourseExceptionHandlerTest {
    @Test
    void reportsDatabaseOutageAsServiceUnavailable() {
        CourseExceptionHandler handler = new CourseExceptionHandler();

        ResponseEntity<Map<String, Object>> response =
                handler.databaseUnavailable(new DataAccessResourceFailureException("database offline"));

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, response.getStatusCode());
        assertEquals("Base de données du service Cours indisponible", response.getBody().get("message"));
    }

    @Test
    void reportsTransactionCreationFailureAsServiceUnavailable() {
        CourseExceptionHandler handler = new CourseExceptionHandler();

        ResponseEntity<Map<String, Object>> response =
                handler.databaseUnavailable(new CannotCreateTransactionException("database offline"));

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, response.getStatusCode());
    }

    @Test
    void reportsRemoteQueryDatabaseFailureAsServiceUnavailable() {
        CourseExceptionHandler handler = new CourseExceptionHandler();
        QueryExecutionException failure = new QueryExecutionException(
                "Could not open JPA EntityManager for transaction; nested exception is "
                        + "org.hibernate.exception.JDBCConnectionException: Unable to acquire JDBC Connection",
                new RuntimeException("Axon remote query handling failure"));

        ResponseEntity<Map<String, Object>> response = handler.failedQuery(failure);

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, response.getStatusCode());
    }

    @Test
    void keepsUnrelatedQueryFailureAsInternalServerError() {
        CourseExceptionHandler handler = new CourseExceptionHandler();
        QueryExecutionException failure =
                new QueryExecutionException("query failed", new RuntimeException("handler failed"));

        ResponseEntity<Map<String, Object>> response = handler.failedQuery(failure);

        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, response.getStatusCode());
        assertEquals("Échec du traitement de la requête Cours", response.getBody().get("message"));
    }

    @Test
    void recognizesHibernateSqlAndConnectionPoolFailures() {
        CourseExceptionHandler handler = new CourseExceptionHandler();
        QueryExecutionException hibernateFailure = new QueryExecutionException(
                "query failed", new JDBCConnectionException("database offline", new SQLException("offline")));
        QueryExecutionException sqlFailure =
                new QueryExecutionException("query failed", new SQLException("database offline"));
        QueryExecutionException poolFailure = new QueryExecutionException(
                "query failed", new RuntimeException("SQLTransientConnectionException: pool exhausted"));

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, handler.failedQuery(hibernateFailure).getStatusCode());
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, handler.failedQuery(sqlFailure).getStatusCode());
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, handler.failedQuery(poolFailure).getStatusCode());
    }
}
