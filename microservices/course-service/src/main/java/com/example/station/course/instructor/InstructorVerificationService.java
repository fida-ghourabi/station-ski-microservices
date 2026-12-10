package com.example.station.course.instructor;

import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import io.github.resilience4j.ratelimiter.RequestNotPermitted;
import io.github.resilience4j.retry.annotation.Retry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.Objects;

@Service
public class InstructorVerificationService {
    private static final Logger LOGGER = LoggerFactory.getLogger(InstructorVerificationService.class);
    private final InstructorClient instructors;

    public InstructorVerificationService(InstructorClient instructors) {
        this.instructors = instructors;
    }

    @CircuitBreaker(name = "instructorService", fallbackMethod = "instructorFallback")
    @Retry(name = "instructorService")
    @RateLimiter(name = "instructorService")
    public InstructorResponse requireActiveInstructor(Long instructorId) {
        InstructorResponse instructor = instructors.getById(instructorId);
        if (instructor == null || !Objects.equals(instructorId, instructor.getId())
                || instructor.getActive() == null) {
            throw new InvalidInstructorResponseException();
        }
        if (Boolean.FALSE.equals(instructor.getActive())) {
            throw new InstructorInactiveException();
        }
        return instructor;
    }

    public InstructorResponse instructorFallback(Long instructorId, Throwable failure) {
        if (failure instanceof RequestNotPermitted) {
            throw new ResponseStatusException(
                    HttpStatus.TOO_MANY_REQUESTS, "Limite de vérifications des moniteurs atteinte", failure);
        }
        if (failure instanceof InvalidInstructorResponseException
                || failure instanceof feign.codec.DecodeException) {
            LOGGER.warn("Le service Moniteurs a retourné une réponse invalide pour le moniteur {}", instructorId,
                    failure);
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY, "Réponse invalide du service Moniteurs", failure);
        }
        if (failure instanceof InstructorInactiveException) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Le moniteur est inactif");
        }
        if (failure instanceof feign.FeignException.NotFound) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Moniteur introuvable", failure);
        }
        LOGGER.error("Impossible de vérifier le moniteur {} auprès du service distant", instructorId, failure);
        throw new ResponseStatusException(
                HttpStatus.SERVICE_UNAVAILABLE,
                "Vérification du moniteur indisponible; réessayez plus tard",
                failure);
    }

    static class InvalidInstructorResponseException extends RuntimeException {
        private static final long serialVersionUID = 1L;
    }

    static class InstructorInactiveException extends RuntimeException {
        private static final long serialVersionUID = 1L;
    }
}
