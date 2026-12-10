package com.example.station.course.domain;

import com.example.station.course.command.ArchiveCourseCommand;
import com.example.station.course.command.ChangeCoursePriceCommand;
import com.example.station.course.command.CreateCourseCommand;
import com.example.station.course.command.UpdateCourseCommand;
import com.example.station.course.event.CourseArchivedEvent;
import com.example.station.course.event.CourseCreatedEvent;
import com.example.station.course.event.CoursePriceChangedEvent;
import com.example.station.course.event.CourseUpdatedEvent;
import org.axonframework.commandhandling.CommandHandler;
import org.axonframework.eventsourcing.EventSourcingHandler;
import org.axonframework.modelling.command.AggregateIdentifier;
import org.axonframework.spring.stereotype.Aggregate;

import java.math.BigDecimal;

import static org.axonframework.modelling.command.AggregateLifecycle.apply;

@Aggregate
public class CourseAggregate {
    @AggregateIdentifier
    private String courseId;
    private boolean archived;

    protected CourseAggregate() {
    }

    @CommandHandler
    public CourseAggregate(CreateCourseCommand command) {
        CourseDetails details = command.courseDetails();
        if (command.getCourseId() == null || command.getCourseId().trim().isEmpty()) {
            throw new IllegalArgumentException("L'identifiant du cours est obligatoire");
        }
        if (details == null || details.getName() == null || details.getName().trim().isEmpty()) {
            throw new IllegalArgumentException("Le nom du cours est obligatoire");
        }
        if (details.getLevel() <= 0 || details.getType() == null || details.getSupport() == null
                || details.getInstructorId() == null || details.getInstructorId() <= 0
                || details.getPisteId() == null || details.getPisteId() <= 0) {
            throw new IllegalArgumentException("Les informations du cours, du moniteur et de la piste sont invalides");
        }
        validatePrice(details.getPrice());
        apply(new CourseCreatedEvent(command.getCourseId(), details.withTrimmedName()));
    }

    @CommandHandler
    public void handle(ChangeCoursePriceCommand command) {
        ensureActive();
        validatePrice(command.getPrice());
        apply(new CoursePriceChangedEvent(courseId, command.getPrice()));
    }

    @CommandHandler
    public void handle(UpdateCourseCommand command) {
        ensureActive();
        CourseDetails details = command.courseDetails();
        validateCourseDetails(details);
        validatePrice(details.getPrice());
        apply(new CourseUpdatedEvent(courseId, details.withTrimmedName()));
    }

    @CommandHandler
    public void handle(ArchiveCourseCommand command) {
        ensureActive();
        apply(new CourseArchivedEvent(courseId));
    }

    @EventSourcingHandler
    public void on(CourseCreatedEvent event) {
        courseId = event.getCourseId();
        archived = false;
    }

    @EventSourcingHandler
    public void on(CourseArchivedEvent event) {
        archived = true;
    }

    private void ensureActive() {
        if (archived) {
            throw new IllegalStateException("Un cours archivé ne peut plus être modifié");
        }
    }

    private static void validateCourseDetails(CourseDetails details) {
        if (details == null || details.getName() == null || details.getName().trim().isEmpty()
                || details.getName().trim().length() > 120 || details.getLevel() <= 0
                || details.getType() == null || details.getSupport() == null
                || details.getInstructorId() == null || details.getInstructorId() <= 0
                || details.getPisteId() == null || details.getPisteId() <= 0) {
            throw new IllegalArgumentException("Les informations du cours, du moniteur et de la piste sont invalides");
        }
    }

    private static void validatePrice(BigDecimal price) {
        if (price == null || price.signum() < 0 || price.scale() > 2 || price.precision() > 12) {
            throw new IllegalArgumentException("Le prix doit être positif ou nul, avec deux décimales maximum");
        }
    }
}
