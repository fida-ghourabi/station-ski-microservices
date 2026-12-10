package com.example.station.course.api;

import org.hibernate.exception.JDBCConnectionException;
import org.axonframework.axonserver.connector.AxonServerException;
import org.axonframework.axonserver.connector.command.AxonServerCommandDispatchException;
import org.axonframework.axonserver.connector.query.AxonServerQueryDispatchException;
import org.axonframework.commandhandling.CommandExecutionException;
import org.axonframework.queryhandling.QueryExecutionException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.CannotCreateTransactionException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;

import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.NoSuchElementException;

@RestControllerAdvice
public class CourseExceptionHandler {
    private static final Logger LOGGER = LoggerFactory.getLogger(CourseExceptionHandler.class);

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, Object>> invalidRequest(MethodArgumentNotValidException exception) {
        return error(HttpStatus.BAD_REQUEST, "Les champs de la requête sont invalides");
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, Object>> invalidCommand(IllegalArgumentException exception) {
        return error(HttpStatus.BAD_REQUEST, exception.getMessage());
    }

    @ExceptionHandler(NoSuchElementException.class)
    public ResponseEntity<Map<String, Object>> missingCourse(NoSuchElementException exception) {
        return error(HttpStatus.NOT_FOUND, exception.getMessage());
    }

    @ExceptionHandler(CommandExecutionException.class)
    public ResponseEntity<Map<String, Object>> rejectedCommand(CommandExecutionException exception) {
        Throwable databaseFailure = findDatabaseFailure(exception);
        if (databaseFailure != null) {
            return databaseUnavailable(databaseFailure);
        }
        Exception axonFailure = findAxonDispatchFailure(exception);
        if (axonFailure != null) {
            return axonUnavailable(axonFailure);
        }
        LOGGER.warn("La commande Cours a été rejetée", exception);
        return error(HttpStatus.CONFLICT, "La commande a été refusée par le domaine Cours");
    }

    @ExceptionHandler(QueryExecutionException.class)
    public ResponseEntity<Map<String, Object>> failedQuery(QueryExecutionException exception) {
        Throwable databaseFailure = findDatabaseFailure(exception);
        if (databaseFailure != null) {
            return databaseUnavailable(databaseFailure);
        }
        Exception axonFailure = findAxonDispatchFailure(exception);
        if (axonFailure != null) {
            return axonUnavailable(axonFailure);
        }
        LOGGER.error("Échec du traitement d'une requête Cours", exception);
        return error(HttpStatus.INTERNAL_SERVER_ERROR, "Échec du traitement de la requête Cours");
    }

    @ExceptionHandler({DataAccessException.class, CannotCreateTransactionException.class})
    public ResponseEntity<Map<String, Object>> databaseUnavailable(Throwable exception) {
        LOGGER.error("La base de données du service Cours est indisponible", exception);
        return error(HttpStatus.SERVICE_UNAVAILABLE, "Base de données du service Cours indisponible");
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, Object>> remoteFailure(ResponseStatusException exception) {
        HttpStatus status = exception.getStatus();
        return error(status, exception.getReason());
    }

    @ExceptionHandler({AxonServerException.class, AxonServerCommandDispatchException.class,
            AxonServerQueryDispatchException.class})
    public ResponseEntity<Map<String, Object>> axonUnavailable(Exception exception) {
        LOGGER.error("Axon Server ne peut pas traiter la demande Cours", exception);
        return error(HttpStatus.SERVICE_UNAVAILABLE, "Le stockage des événements Cours est indisponible");
    }

    private ResponseEntity<Map<String, Object>> error(HttpStatus status, String message) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("status", status.value());
        body.put("error", status.getReasonPhrase());
        body.put("message", message);
        return ResponseEntity.status(status).body(body);
    }

    private Throwable findDatabaseFailure(Throwable failure) {
        Throwable current = failure;
        while (current != null) {
            if (current instanceof DataAccessException
                    || current instanceof CannotCreateTransactionException
                    || current instanceof JDBCConnectionException
                    || current instanceof SQLException
                    || hasDatabaseConnectionFailure(current.getMessage())) {
                return current;
            }
            if (current.getCause() == current) {
                break;
            }
            current = current.getCause();
        }
        return null;
    }

    private boolean hasDatabaseConnectionFailure(String message) {
        return message != null && (message.contains(CannotCreateTransactionException.class.getName())
                || message.contains(JDBCConnectionException.class.getName())
                || message.contains(SQLException.class.getName())
                || message.contains("SQLTransientConnectionException")
                || message.contains("Communications link failure")
                || message.contains("Unable to acquire JDBC Connection")
                || message.contains("Connection is not available"));
    }

    private Exception findAxonDispatchFailure(Throwable failure) {
        Throwable current = failure;
        while (current != null) {
            if (current instanceof AxonServerException
                    || current instanceof AxonServerCommandDispatchException
                    || current instanceof AxonServerQueryDispatchException) {
                return (Exception) current;
            }
            if (current.getCause() == current) {
                break;
            }
            current = current.getCause();
        }
        return null;
    }
}
