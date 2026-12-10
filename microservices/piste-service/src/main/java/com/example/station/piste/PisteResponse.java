package com.example.station.piste;

import java.math.BigDecimal;

public class PisteResponse {
    private final Long id;
    private final String name;
    private final PisteDifficulty difficulty;
    private final BigDecimal lengthKm;
    private final int slopePercent;
    private final boolean open;

    public PisteResponse(Piste piste) {
        this.id = piste.getId();
        this.name = piste.getName();
        this.difficulty = piste.getDifficulty();
        this.lengthKm = piste.getLengthKm();
        this.slopePercent = piste.getSlopePercent();
        this.open = piste.isOpen();
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public PisteDifficulty getDifficulty() {
        return difficulty;
    }

    public BigDecimal getLengthKm() {
        return lengthKm;
    }

    public int getSlopePercent() {
        return slopePercent;
    }

    public boolean isOpen() {
        return open;
    }
}
