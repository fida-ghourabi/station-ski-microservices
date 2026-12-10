package com.example.station.course.api;

import com.example.station.course.command.ArchiveCourseCommand;
import com.example.station.course.command.ChangeCoursePriceCommand;
import com.example.station.course.command.CreateCourseCommand;
import com.example.station.course.command.UpdateCourseCommand;
import com.example.station.course.instructor.InstructorVerificationService;
import com.example.station.course.piste.PisteVerificationService;
import com.example.station.course.query.CourseByIdQuery;
import com.example.station.course.query.CourseView;
import com.example.station.course.query.ListCoursesQuery;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.axonframework.queryhandling.QueryGateway;
import org.axonframework.messaging.responsetypes.ResponseTypes;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import javax.validation.Valid;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

@RestController
@RequestMapping("/api/courses")
@SecurityRequirement(name = "GatewayApiKey")
public class CourseController {
    private final CommandGateway commands;
    private final QueryGateway queries;
    private final InstructorVerificationService instructorVerification;
    private final PisteVerificationService pisteVerification;

    public CourseController(CommandGateway commands, QueryGateway queries,
                            InstructorVerificationService instructorVerification,
                            PisteVerificationService pisteVerification) {
        this.commands = commands;
        this.queries = queries;
        this.instructorVerification = instructorVerification;
        this.pisteVerification = pisteVerification;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.ACCEPTED)
    public CompletableFuture<CommandAcceptedResponse> create(@Valid @RequestBody CourseDetailsRequest request) {
        instructorVerification.requireActiveInstructor(request.getInstructorId());
        pisteVerification.requireOpenPiste(request.getPisteId());
        String courseId = UUID.randomUUID().toString();
        CreateCourseCommand command = new CreateCourseCommand(courseId, request.toCourseDetails());
        return commands.send(command).thenApply(result -> new CommandAcceptedResponse(courseId));
    }

    @GetMapping("/{id}")
    public CompletableFuture<CourseView> get(@PathVariable String id) {
        return queries.query(new CourseByIdQuery(id), ResponseTypes.instanceOf(CourseView.class));
    }

    @GetMapping
    public CompletableFuture<List<CourseView>> list() {
        return queries.query(new ListCoursesQuery(true), ResponseTypes.multipleInstancesOf(CourseView.class));
    }

    @PutMapping("/{id}/price")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public CompletableFuture<CommandAcceptedResponse> changePrice(
            @PathVariable String id, @Valid @RequestBody ChangePriceRequest request) {
        return commands.send(new ChangeCoursePriceCommand(id, request.getPrice()))
                .thenApply(result -> new CommandAcceptedResponse(id));
    }

    @PutMapping("/{id}")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public CompletableFuture<CommandAcceptedResponse> update(
            @PathVariable String id, @Valid @RequestBody CourseDetailsRequest request) {
        instructorVerification.requireActiveInstructor(request.getInstructorId());
        pisteVerification.requireOpenPiste(request.getPisteId());
        return commands.send(new UpdateCourseCommand(id, request.toCourseDetails()))
                .thenApply(result -> new CommandAcceptedResponse(id));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public CompletableFuture<CommandAcceptedResponse> archive(@PathVariable String id) {
        return commands.send(new ArchiveCourseCommand(id))
                .thenApply(result -> new CommandAcceptedResponse(id));
    }
}
