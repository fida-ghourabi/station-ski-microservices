package com.example.station.piste;

import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PisteControllerTest {
    @Test
    void delegatesPisteRoutesToTheService() {
        PisteService service = mock(PisteService.class);
        PisteController controller = new PisteController(service);
        PisteRequest request = new PisteRequest();
        PisteResponse piste = mock(PisteResponse.class);
        List<PisteResponse> pistes = Collections.singletonList(piste);
        when(service.create(request)).thenReturn(piste);
        when(service.list()).thenReturn(pistes);
        when(service.get(7L)).thenReturn(piste);
        when(service.update(7L, request)).thenReturn(piste);

        assertEquals(piste, controller.create(request));
        assertEquals(pistes, controller.list());
        assertEquals(piste, controller.get(7L));
        assertEquals(piste, controller.update(7L, request));
        controller.delete(7L);

        verify(service).create(request);
        verify(service).list();
        verify(service).get(7L);
        verify(service).update(7L, request);
        verify(service).delete(7L);
    }
}
