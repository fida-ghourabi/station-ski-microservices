package com.example.station.piste;

import java.math.BigDecimal;

import javax.validation.constraints.DecimalMin;
import javax.validation.constraints.Digits;
import javax.validation.constraints.Max;
import javax.validation.constraints.Min;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Size;

public class PisteRequest {
    @NotBlank
    @Size(max = 120)
    private String name;

    @NotNull
    private PisteDifficulty difficulty;

    @NotNull
    @DecimalMin(value = "0.00", inclusive = false)
    @Digits(integer = 4, fraction = 2)
    private BigDecimal lengthKm;

    @Min(0)
    @Max(90)
    private int slopePercent;

    private Boolean open;

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public PisteDifficulty getDifficulty() {
        return difficulty;
    }

    public void setDifficulty(PisteDifficulty difficulty) {
        this.difficulty = difficulty;
    }

    public BigDecimal getLengthKm() {
        return lengthKm;
    }

    public void setLengthKm(BigDecimal lengthKm) {
        this.lengthKm = lengthKm;
    }

    public int getSlopePercent() {
        return slopePercent;
    }

    public void setSlopePercent(int slopePercent) {
        this.slopePercent = slopePercent;
    }

    public Boolean getOpen() {
        return open;
    }

    public void setOpen(Boolean open) {
        this.open = open;
    }
}
