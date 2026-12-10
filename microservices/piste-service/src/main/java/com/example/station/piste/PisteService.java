package com.example.station.piste;

import java.util.List;
import java.util.stream.Collectors;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional
public class PisteService {
    private final PisteRepository pistes;

    public PisteService(PisteRepository pistes) {
        this.pistes = pistes;
    }

    public PisteResponse create(PisteRequest request) {
        String normalizedName = normalizeName(request.getName());
        ensureNameAvailable(normalizedName, null);
        try {
            return new PisteResponse(pistes.saveAndFlush(new Piste(normalizedName, request.getDifficulty(),
                    request.getLengthKm(), request.getSlopePercent(),
                    request.getOpen() == null || request.getOpen())));
        } catch (DataIntegrityViolationException exception) {
            throw duplicateName(exception);
        }
    }

    @Transactional(readOnly = true)
    public List<PisteResponse> list() {
        return pistes.findAll().stream()
                .map(PisteResponse::new)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public PisteResponse get(Long id) {
        return new PisteResponse(find(id));
    }

    public PisteResponse update(Long id, PisteRequest request) {
        Piste current = find(id);
        String normalizedName = normalizeName(request.getName());
        ensureNameAvailable(normalizedName, id);
        current.update(normalizedName, request.getDifficulty(), request.getLengthKm(), request.getSlopePercent(),
                request.getOpen() == null ? current.isOpen() : request.getOpen());
        try {
            return new PisteResponse(pistes.saveAndFlush(current));
        } catch (DataIntegrityViolationException exception) {
            throw duplicateName(exception);
        }
    }

    public void delete(Long id) {
        pistes.delete(find(id));
    }

    private Piste find(Long id) {
        if (id == null || id <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "L'identifiant doit être positif");
        }
        return pistes.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Piste introuvable"));
    }

    private void ensureNameAvailable(String name, Long currentId) {
        boolean alreadyUsed = currentId == null
                ? pistes.existsByNameIgnoreCase(name)
                : pistes.existsByNameIgnoreCaseAndIdNot(name, currentId);
        if (alreadyUsed) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Une piste porte déjà ce nom");
        }
    }

    private String normalizeName(String name) {
        return name.trim();
    }

    private ResponseStatusException duplicateName(DataIntegrityViolationException cause) {
        return new ResponseStatusException(HttpStatus.CONFLICT, "Une piste porte déjà ce nom", cause);
    }
}
