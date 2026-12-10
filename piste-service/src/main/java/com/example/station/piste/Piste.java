package com.example.station.piste;

import java.math.BigDecimal;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.EnumType;
import javax.persistence.Enumerated;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.Table;

@Entity
@Table(name = "piste")
public class Piste {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 120)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private PisteDifficulty difficulty;

    @Column(nullable = false, precision = 6, scale = 2)
    private BigDecimal lengthKm;

    @Column(nullable = false)
    private int slopePercent;

    @Column(nullable = false, columnDefinition = "boolean default true")
    private boolean open = true;

    protected Piste() {
    }

    public Piste(String name, PisteDifficulty difficulty, BigDecimal lengthKm, int slopePercent, boolean open) {
        this.name = name;
        this.difficulty = difficulty;
        this.lengthKm = lengthKm;
        this.slopePercent = slopePercent;
        this.open = open;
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

    public void update(String name, PisteDifficulty difficulty, BigDecimal lengthKm, int slopePercent,
                       boolean open) {
        this.name = name;
        this.difficulty = difficulty;
        this.lengthKm = lengthKm;
        this.slopePercent = slopePercent;
        this.open = open;
    }
}
