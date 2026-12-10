package com.example.station.course.instructor;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class InstructorVerificationServiceTest {
    @Test
    void fallbackReportsUnavailableDependencyInsteadOfAcceptingTheCourse() {
        InstructorVerificationService service =
                new InstructorVerificationService(mock(InstructorClient.class));

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> service.instructorFallback(12L, new IllegalStateException("connection failed")));

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, exception.getStatus());
    }

    @Test
    void fallbackReportsRateLimitedInstructorVerificationAsTooManyRequests() {
        InstructorVerificationService service =
                new InstructorVerificationService(mock(InstructorClient.class));

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> service.instructorFallback(12L, mock(io.github.resilience4j.ratelimiter.RequestNotPermitted.class)));

        assertEquals(HttpStatus.TOO_MANY_REQUESTS, exception.getStatus());
    }

    @Test
    void fallbackPreservesTheInactiveInstructorConflict() {
        InstructorVerificationService service =
                new InstructorVerificationService(mock(InstructorClient.class));

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> service.instructorFallback(
                        12L, new InstructorVerificationService.InstructorInactiveException()));

        assertEquals(HttpStatus.CONFLICT, exception.getStatus());
    }

    @Test
    void rejectsAnInstructorResponseForAnotherIdAsBadGateway() {
        InstructorClient client = mock(InstructorClient.class);
        when(client.getById(12L)).thenReturn(instructor(13L, true));
        InstructorVerificationService service = new InstructorVerificationService(client);

        InstructorVerificationService.InvalidInstructorResponseException invalidResponse =
                assertThrows(InstructorVerificationService.InvalidInstructorResponseException.class,
                        () -> service.requireActiveInstructor(12L));
        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> service.instructorFallback(12L, invalidResponse));

        assertEquals(HttpStatus.BAD_GATEWAY, exception.getStatus());
    }

    @Test
    void rejectsAnInstructorResponseWithoutActivityStatusAsBadGateway() {
        InstructorClient client = mock(InstructorClient.class);
        when(client.getById(12L)).thenReturn(instructor(12L, null));
        InstructorVerificationService service = new InstructorVerificationService(client);

        InstructorVerificationService.InvalidInstructorResponseException invalidResponse =
                assertThrows(InstructorVerificationService.InvalidInstructorResponseException.class,
                        () -> service.requireActiveInstructor(12L));
        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> service.instructorFallback(12L, invalidResponse));

        assertEquals(HttpStatus.BAD_GATEWAY, exception.getStatus());
    }

    @Test
    void mapsMalformedInstructorPayloadToBadGateway() {
        InstructorVerificationService service =
                new InstructorVerificationService(mock(InstructorClient.class));

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> service.instructorFallback(12L, mock(feign.codec.DecodeException.class)));

        assertEquals(HttpStatus.BAD_GATEWAY, exception.getStatus());
    }

    private InstructorResponse instructor(Long id, Boolean active) {
        InstructorResponse instructor = new InstructorResponse();
        instructor.setId(id);
        instructor.setActive(active);
        return instructor;
    }
}
