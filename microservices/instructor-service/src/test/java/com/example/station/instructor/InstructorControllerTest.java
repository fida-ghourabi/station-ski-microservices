package com.example.station.instructor;

import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Sort;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.ArgumentMatchers.any;

class InstructorControllerTest {
    @Test
    void listsInstructorsInIdOrder() {
        InstructorRepository repository = mock(InstructorRepository.class);
        Instructor first = mock(Instructor.class);
        when(first.getId()).thenReturn(1L);
        when(first.getFullName()).thenReturn("Nadia Exemple");
        when(first.isActive()).thenReturn(true);
        Instructor second = mock(Instructor.class);
        when(second.getId()).thenReturn(2L);
        when(second.getFullName()).thenReturn("Karim Exemple");
        when(second.isActive()).thenReturn(false);
        when(repository.findAll(any(Sort.class))).thenReturn(Arrays.asList(first, second));

        List<InstructorResponse> responses = new InstructorController(repository, "test-instance").list();

        assertEquals(2, responses.size());
        assertEquals(1L, responses.get(0).getId());
        assertEquals("Nadia Exemple", responses.get(0).getFullName());
        assertEquals(2L, responses.get(1).getId());
        verify(repository).findAll(Sort.by(Sort.Direction.ASC, "id"));
    }

    @Test
    void createsAnInstructorAfterTrimmingTheName() {
        InstructorRepository repository = mock(InstructorRepository.class);
        when(repository.save(any(Instructor.class))).thenAnswer(invocation -> invocation.getArgument(0));
        InstructorController controller = new InstructorController(repository, "test-instance");
        InstructorRequest request = new InstructorRequest();
        request.setFullName("  Nadia Exemple  ");

        InstructorResponse response = controller.create(request);

        assertEquals("Nadia Exemple", response.getFullName());
        assertEquals(true, response.isActive());
        verify(repository).save(any(Instructor.class));
    }

    @Test
    void getsAnInstructorByIdAndReportsInvalidOrUnknownIds() {
        InstructorRepository repository = mock(InstructorRepository.class);
        Instructor instructor = new Instructor("Nadia Exemple");
        when(repository.findById(7L)).thenReturn(Optional.of(instructor));
        InstructorController controller = new InstructorController(repository, "test-instance");

        assertEquals("Nadia Exemple", controller.get(7L).getFullName());
        ResponseStatusException invalid = assertThrows(ResponseStatusException.class, () -> controller.get(0L));
        assertEquals(HttpStatus.BAD_REQUEST, invalid.getStatus());
        ResponseStatusException missing = assertThrows(ResponseStatusException.class, () -> controller.get(99L));
        assertEquals(HttpStatus.NOT_FOUND, missing.getStatus());
    }

    @Test
    void changesInstructorStatusAndExposesInstanceName() {
        InstructorRepository repository = mock(InstructorRepository.class);
        Instructor instructor = new Instructor("Nadia Exemple");
        when(repository.findById(7L)).thenReturn(Optional.of(instructor));
        when(repository.save(any(Instructor.class))).thenAnswer(invocation -> invocation.getArgument(0));
        InstructorController controller = new InstructorController(repository, "test-instance");
        InstructorStatusRequest request = new InstructorStatusRequest();
        request.setActive(false);

        InstructorResponse response = controller.changeStatus(7L, request);

        assertEquals(false, response.isActive());
        assertEquals("test-instance", controller.instance().get("instance"));
        verify(repository).save(instructor);
    }
}
