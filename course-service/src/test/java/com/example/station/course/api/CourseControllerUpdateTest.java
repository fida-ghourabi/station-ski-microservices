package com.example.station.course.api;

import com.example.station.course.command.CreateCourseCommand;
import com.example.station.course.command.UpdateCourseCommand;
import com.example.station.course.instructor.InstructorVerificationService;
import com.example.station.course.piste.PisteVerificationService;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.axonframework.queryhandling.QueryGateway;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentCaptor.forClass;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(CourseController.class)
@Import(CourseExceptionHandler.class)
class CourseControllerUpdateTest {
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
    void validatesReferencesAndSendsCourseCreationCommand() throws Exception {
        doReturn(CompletableFuture.completedFuture(null)).when(commands).send(any(CreateCourseCommand.class));

        mockMvc.perform(post("/api/courses")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Ski débutant\",\"level\":1,\"type\":\"INDIVIDUAL\","
                                + "\"support\":\"SKI\",\"price\":45.00,\"instructorId\":12,\"pisteId\":7}"))
                .andExpect(status().isAccepted());

        verify(instructorVerification).requireActiveInstructor(12L);
        verify(pisteVerification).requireOpenPiste(7L);
        ArgumentCaptor<CreateCourseCommand> command = forClass(CreateCourseCommand.class);
        verify(commands).send(command.capture());
        assertNotNull(command.getValue().getCourseId());
        assertEquals("Ski débutant", command.getValue().courseDetails().getName());
        assertEquals(7L, command.getValue().courseDetails().getPisteId());
    }

    @Test
    void validatesReferencesAndSendsFullCourseUpdateCommand() throws Exception {
        doReturn(CompletableFuture.completedFuture(null)).when(commands).send(any(UpdateCourseCommand.class));

        mockMvc.perform(put("/api/courses/course-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Ski avancé\",\"level\":3,\"type\":\"COLLECTIVE_ADULT\","
                                + "\"support\":\"SNOWBOARD\",\"price\":55.00,\"instructorId\":14,\"pisteId\":5}"))
                .andExpect(status().isAccepted());

        verify(instructorVerification).requireActiveInstructor(14L);
        verify(pisteVerification).requireOpenPiste(5L);
        verify(commands).send(any(UpdateCourseCommand.class));
        verifyNoInteractions(queries);
    }
}
