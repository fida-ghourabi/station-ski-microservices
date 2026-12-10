package com.example.station.course.api;

import com.example.station.course.instructor.InstructorVerificationService;
import com.example.station.course.piste.PisteVerificationService;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.axonframework.queryhandling.QueryGateway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(CourseController.class)
@Import(CourseExceptionHandler.class)
class CourseControllerRemoteFailureTest {
    private static final String VALID_COURSE_REQUEST = "{"
            + "\"name\":\"Cours de test\","
            + "\"level\":1,"
            + "\"type\":\"INDIVIDUAL\","
            + "\"support\":\"SKI\","
            + "\"price\":45.00,"
            + "\"instructorId\":12,"
            + "\"pisteId\":7"
            + "}";

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private CommandGateway commands;

    @MockBean
    private QueryGateway queries;

    @MockBean
    private InstructorVerificationService instructorVerification;

    @MockBean
    private PisteVerificationService pisteVerification;

    @Test
    void returnsHttp502AndDoesNotSendCommandWhenInstructorResponseIsInvalid() throws Exception {
        doThrow(new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                "Réponse invalide du service Moniteurs"))
                .when(instructorVerification).requireActiveInstructor(12L);

        mockMvc.perform(post("/api/courses")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_COURSE_REQUEST))
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.status").value(502))
                .andExpect(jsonPath("$.message").value("Réponse invalide du service Moniteurs"));

        verifyNoInteractions(pisteVerification, commands, queries);
    }

    @Test
    void returnsHttp502AndDoesNotSendCommandWhenPisteResponseIsInvalid() throws Exception {
        when(instructorVerification.requireActiveInstructor(12L)).thenReturn(null);
        doThrow(new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                "Réponse invalide du service Pistes"))
                .when(pisteVerification).requireOpenPiste(7L);

        mockMvc.perform(post("/api/courses")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_COURSE_REQUEST))
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.status").value(502))
                .andExpect(jsonPath("$.message").value("Réponse invalide du service Pistes"));

        verifyNoInteractions(commands, queries);
    }
}
