package com.example.station.course.piste;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class PisteVerificationServiceTest {
    @Test
    void acceptsAnOpenPiste() {
        PisteClient client = mock(PisteClient.class);
        PisteVerificationService service = new PisteVerificationService(client);
        PisteResponse piste = piste(7L, true);
        when(client.getById(7L)).thenReturn(piste);

        assertSame(piste, service.requireOpenPiste(7L));
    }

    @Test
    void rejectsAClosedPisteWithConflict() {
        PisteClient client = mock(PisteClient.class);
        PisteVerificationService service = new PisteVerificationService(client);
        when(client.getById(7L)).thenReturn(piste(7L, false));

        PisteVerificationService.PisteClosedException failure =
                assertThrows(PisteVerificationService.PisteClosedException.class,
                        () -> service.requireOpenPiste(7L));
        ResponseStatusException response = assertThrows(ResponseStatusException.class,
                () -> service.pisteFallback(7L, failure));

        assertEquals(HttpStatus.CONFLICT, response.getStatus());
    }

    @Test
    void reportsUnavailablePisteServiceAsServiceUnavailable() {
        PisteVerificationService service = new PisteVerificationService(mock(PisteClient.class));

        ResponseStatusException response = assertThrows(ResponseStatusException.class,
                () -> service.pisteFallback(7L, new IllegalStateException("service unavailable")));

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, response.getStatus());
    }

    @Test
    void reportsRateLimitedPisteVerificationAsTooManyRequests() {
        PisteVerificationService service = new PisteVerificationService(mock(PisteClient.class));

        ResponseStatusException response = assertThrows(ResponseStatusException.class,
                () -> service.pisteFallback(7L, mock(io.github.resilience4j.ratelimiter.RequestNotPermitted.class)));

        assertEquals(HttpStatus.TOO_MANY_REQUESTS, response.getStatus());
    }

    @Test
    void rejectsAResponseForAnotherPisteIdAsBadGateway() {
        PisteClient client = mock(PisteClient.class);
        when(client.getById(7L)).thenReturn(piste(8L, true));
        PisteVerificationService service = new PisteVerificationService(client);

        PisteVerificationService.InvalidPisteResponseException invalidResponse =
                assertThrows(PisteVerificationService.InvalidPisteResponseException.class,
                        () -> service.requireOpenPiste(7L));
        ResponseStatusException response = assertThrows(ResponseStatusException.class,
                () -> service.pisteFallback(7L, invalidResponse));

        assertEquals(HttpStatus.BAD_GATEWAY, response.getStatus());
    }

    @Test
    void rejectsAResponseWithoutOpenStatusAsBadGateway() {
        PisteClient client = mock(PisteClient.class);
        PisteResponse incomplete = new PisteResponse();
        incomplete.setId(7L);
        when(client.getById(7L)).thenReturn(incomplete);
        PisteVerificationService service = new PisteVerificationService(client);

        PisteVerificationService.InvalidPisteResponseException invalidResponse =
                assertThrows(PisteVerificationService.InvalidPisteResponseException.class,
                        () -> service.requireOpenPiste(7L));
        ResponseStatusException response = assertThrows(ResponseStatusException.class,
                () -> service.pisteFallback(7L, invalidResponse));

        assertEquals(HttpStatus.BAD_GATEWAY, response.getStatus());
    }

    @Test
    void mapsMalformedPistePayloadToBadGateway() {
        PisteVerificationService service = new PisteVerificationService(mock(PisteClient.class));

        ResponseStatusException response = assertThrows(ResponseStatusException.class,
                () -> service.pisteFallback(7L, mock(feign.codec.DecodeException.class)));

        assertEquals(HttpStatus.BAD_GATEWAY, response.getStatus());
    }

    private PisteResponse piste(Long id, boolean open) {
        PisteResponse piste = new PisteResponse();
        piste.setId(id);
        piste.setOpen(open);
        return piste;
    }
}
