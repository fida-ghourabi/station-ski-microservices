package com.example.station.course.domain;

import com.example.station.course.command.ArchiveCourseCommand;
import com.example.station.course.command.ChangeCoursePriceCommand;
import com.example.station.course.command.CreateCourseCommand;
import com.example.station.course.command.UpdateCourseCommand;
import com.example.station.course.event.CourseArchivedEvent;
import com.example.station.course.event.CourseCreatedEvent;
import com.example.station.course.event.CoursePriceChangedEvent;
import com.example.station.course.event.CourseUpdatedEvent;
import org.axonframework.test.aggregate.AggregateTestFixture;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

class CourseAggregateTest {
    private AggregateTestFixture<CourseAggregate> fixture;

    @BeforeEach
    void setUp() {
        fixture = new AggregateTestFixture<>(CourseAggregate.class);
    }

    @Test
    void createsCourseAndEmitsDomainEvent() {
        fixture.givenNoPriorActivity()
                .when(new CreateCourseCommand("course-1", details("Ski débutant", 1,
                        CourseType.INDIVIDUAL, Support.SKI, "45.00", 12L, 3L)))
                .expectSuccessfulHandlerExecution()
                .expectEvents(created("Ski débutant", 1, CourseType.INDIVIDUAL, Support.SKI, "45.00", 12L, 3L));
    }

    @Test
    void changesPriceOfAnExistingCourse() {
        fixture.given(created("Ski débutant", 1, CourseType.INDIVIDUAL, Support.SKI, "45.00", 12L, 3L))
                .when(new ChangeCoursePriceCommand("course-1", new BigDecimal("50.00")))
                .expectSuccessfulHandlerExecution()
                .expectEvents(new CoursePriceChangedEvent("course-1", new BigDecimal("50.00")));
    }

    @Test
    void updatesCourseDetailsAndEmitsDomainEvent() {
        fixture.given(created("Ski débutant", 1, CourseType.INDIVIDUAL, Support.SKI, "45.00", 12L, 3L))
                .when(new UpdateCourseCommand("course-1", details("Ski avancé", 3, CourseType.COLLECTIVE_ADULT,
                        Support.SNOWBOARD, "55.00", 14L, 5L)))
                .expectSuccessfulHandlerExecution()
                .expectEvents(updated("Ski avancé", 3, CourseType.COLLECTIVE_ADULT,
                        Support.SNOWBOARD, "55.00", 14L, 5L));
    }

    @Test
    void archivedCourseCannotBeUpdated() {
        fixture.given(created("Ski débutant", 1, CourseType.INDIVIDUAL, Support.SKI, "45.00", 12L, 3L),
                        new CourseArchivedEvent("course-1"))
                .when(new UpdateCourseCommand("course-1", details("Ski avancé", 3, CourseType.COLLECTIVE_ADULT,
                        Support.SNOWBOARD, "55.00", 14L, 5L)))
                .expectException(IllegalStateException.class);
    }

    @Test
    void archivedCourseCannotChangePrice() {
        fixture.given(created("Ski débutant", 1, CourseType.INDIVIDUAL, Support.SKI, "45.00", 12L, 3L),
                        new CourseArchivedEvent("course-1"))
                .when(new ChangeCoursePriceCommand("course-1", new BigDecimal("50.00")))
                .expectException(IllegalStateException.class);
    }

    @Test
    void rejectsNegativePrice() {
        fixture.givenNoPriorActivity()
                .when(new CreateCourseCommand("course-1", details("Ski débutant", 1,
                        CourseType.INDIVIDUAL, Support.SKI, "-1.00", 12L, 3L)))
                .expectException(IllegalArgumentException.class);
    }

    @Test
    void rejectsCourseWithoutPositivePisteId() {
        fixture.givenNoPriorActivity()
                .when(new CreateCourseCommand("course-1", details("Ski débutant", 1,
                        CourseType.INDIVIDUAL, Support.SKI, "45.00", 12L, 0L)))
                .expectException(IllegalArgumentException.class);
    }

    @Test
    void archivesAnExistingCourse() {
        fixture.given(created("Ski débutant", 1, CourseType.INDIVIDUAL, Support.SKI, "45.00", 12L, 3L))
                .when(new ArchiveCourseCommand("course-1"))
                .expectSuccessfulHandlerExecution()
                .expectEvents(new CourseArchivedEvent("course-1"));
    }

    private CourseDetails details(String name, int level, CourseType type, Support support, String price,
                                  long instructorId, long pisteId) {
        return new CourseDetails(name, level, type, support, new BigDecimal(price), instructorId, pisteId);
    }

    private CourseCreatedEvent created(String name, int level, CourseType type, Support support, String price,
                                       long instructorId, long pisteId) {
        return new CourseCreatedEvent("course-1", details(name, level, type, support, price, instructorId, pisteId));
    }

    private CourseUpdatedEvent updated(String name, int level, CourseType type, Support support, String price,
                                       long instructorId, long pisteId) {
        return new CourseUpdatedEvent("course-1", details(name, level, type, support, price, instructorId, pisteId));
    }
}
