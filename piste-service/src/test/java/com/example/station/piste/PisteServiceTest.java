package com.example.station.piste;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PisteServiceTest {
    @Test
    void createsPisteAndTrimsItsName() {
        PisteRepository repository = mock(PisteRepository.class);
        PisteService service = new PisteService(repository);
        when(repository.existsByNameIgnoreCase("Verte Nord")).thenReturn(false);
        when(repository.saveAndFlush(org.mockito.ArgumentMatchers.any(Piste.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        PisteRequest request = request("  Verte Nord  ", PisteDifficulty.GREEN);

        PisteResponse created = service.create(request);

        assertEquals("Verte Nord", created.getName());
        assertEquals(PisteDifficulty.GREEN, created.getDifficulty());
        assertEquals(true, created.isOpen());
        verify(repository).saveAndFlush(org.mockito.ArgumentMatchers.any(Piste.class));
    }

    @Test
    void createsClosedPisteWhenRequested() {
        PisteRepository repository = mock(PisteRepository.class);
        PisteService service = new PisteService(repository);
        when(repository.existsByNameIgnoreCase("Verte Nord")).thenReturn(false);
        when(repository.saveAndFlush(org.mockito.ArgumentMatchers.any(Piste.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        PisteRequest request = request("Verte Nord", PisteDifficulty.GREEN);
        request.setOpen(false);

        PisteResponse created = service.create(request);

        assertEquals(false, created.isOpen());
    }

    @Test
    void closesAnExistingPisteWhenUpdated() {
        PisteRepository repository = mock(PisteRepository.class);
        PisteService service = new PisteService(repository);
        Piste piste = new Piste("Verte Nord", PisteDifficulty.GREEN, new BigDecimal("3.50"), 12, true);
        when(repository.findById(7L)).thenReturn(Optional.of(piste));
        when(repository.existsByNameIgnoreCaseAndIdNot("Verte Nord", 7L)).thenReturn(false);
        when(repository.saveAndFlush(piste)).thenReturn(piste);
        PisteRequest request = request("Verte Nord", PisteDifficulty.GREEN);
        request.setOpen(false);

        PisteResponse updated = service.update(7L, request);

        assertEquals(false, updated.isOpen());
    }

    @Test
    void rejectsDuplicatePisteNamesWithoutCaseSensitivity() {
        PisteRepository repository = mock(PisteRepository.class);
        PisteService service = new PisteService(repository);
        when(repository.existsByNameIgnoreCase("Verte Nord")).thenReturn(true);

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> service.create(request("Verte Nord", PisteDifficulty.GREEN)));

        assertEquals(HttpStatus.CONFLICT, exception.getStatus());
    }

    @Test
    void listsPistesFromTheIndependentRepository() {
        PisteRepository repository = mock(PisteRepository.class);
        PisteService service = new PisteService(repository);
        Piste piste = new Piste("Verte Nord", PisteDifficulty.GREEN, new BigDecimal("3.50"), 12, true);
        when(repository.findAll()).thenReturn(Arrays.asList(piste));

        assertEquals(1, service.list().size());
        assertEquals("Verte Nord", service.list().get(0).getName());
    }

    @Test
    void returnsNotFoundForAnUnknownPiste() {
        PisteRepository repository = mock(PisteRepository.class);
        PisteService service = new PisteService(repository);
        when(repository.findById(99L)).thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> service.get(99L));

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatus());
    }

    private PisteRequest request(String name, PisteDifficulty difficulty) {
        PisteRequest request = new PisteRequest();
        request.setName(name);
        request.setDifficulty(difficulty);
        request.setLengthKm(new BigDecimal("3.50"));
        request.setSlopePercent(12);
        return request;
    }
}
