package com.example.station.course.piste;

public class PisteResponse {
    private Long id;
    private Boolean open;

    public PisteResponse() {
        // Required by Jackson to deserialize the response returned by the piste service.
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Boolean getOpen() {
        return open;
    }

    public void setOpen(Boolean open) {
        this.open = open;
    }
}
