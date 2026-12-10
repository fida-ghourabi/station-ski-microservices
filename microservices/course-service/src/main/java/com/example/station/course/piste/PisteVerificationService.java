package com.example.station.course.piste;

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
public class PisteVerificationService {
    private static final Logger LOGGER = LoggerFactory.getLogger(PisteVerificationService.class);
    private final PisteClient pistes;

    public PisteVerificationService(PisteClient pistes) {
        this.pistes = pistes;
    }

    @CircuitBreaker(name = "pisteService", fallbackMethod = "pisteFallback")
    @Retry(name = "pisteService")
    @RateLimiter(name = "pisteService")
    public PisteResponse requireOpenPiste(Long pisteId) {
        PisteResponse piste = pistes.getById(pisteId);
        if (piste == null || !Objects.equals(pisteId, piste.getId()) || piste.getOpen() == null) {
            throw new InvalidPisteResponseException();
        }
        if (Boolean.FALSE.equals(piste.getOpen())) {
            throw new PisteClosedException();
        }
        return piste;
    }

    public PisteResponse pisteFallback(Long pisteId, Throwable failure) {
        if (failure instanceof RequestNotPermitted) {
            throw new ResponseStatusException(
                    HttpStatus.TOO_MANY_REQUESTS, "Limite de vérifications des pistes atteinte", failure);
        }
        if (failure instanceof InvalidPisteResponseException
                || failure instanceof feign.codec.DecodeException) {
            LOGGER.warn("Le service Pistes a retourné une réponse invalide pour la piste {}", pisteId, failure);
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Réponse invalide du service Pistes", failure);
        }
        if (failure instanceof PisteClosedException) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "La piste est fermée");
        }
        if (failure instanceof feign.FeignException.NotFound) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Piste introuvable", failure);
        }
        LOGGER.error("Impossible de vérifier la piste {} auprès du service distant", pisteId, failure);
        throw new ResponseStatusException(
                HttpStatus.SERVICE_UNAVAILABLE,
                "Vérification de la piste indisponible; réessayez plus tard",
                failure);
    }

    static class InvalidPisteResponseException extends RuntimeException {
        private static final long serialVersionUID = 1L;
    }

    static class PisteClosedException extends RuntimeException {
        private static final long serialVersionUID = 1L;
    }
}
