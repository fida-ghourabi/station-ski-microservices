package com.example.station.course.query;

import com.example.station.course.domain.CourseType;
import com.example.station.course.domain.CourseDetails;
import com.example.station.course.domain.Support;
import com.example.station.course.event.CourseArchivedEvent;
import com.example.station.course.event.CourseCreatedEvent;
import com.example.station.course.event.CoursePriceChangedEvent;
import com.example.station.course.event.CourseUpdatedEvent;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CourseProjectionTest {
    @Test
    void turnsCourseCreatedEventIntoReadModel() {
        CourseViewRepository repository = mock(CourseViewRepository.class);
        CourseProjection projection = new CourseProjection(repository);
        CourseCreatedEvent event = createdEvent("Ski débutant", 1, CourseType.INDIVIDUAL,
                Support.SKI, "45.00", 12L, 3L);

        projection.on(event);

        verify(repository).save(org.mockito.ArgumentMatchers.argThat(course ->
                course.getCourseId().equals("course-1")
                        && course.getPrice().equals(new BigDecimal("45.00"))
                        && course.getPisteId().equals(3L)
                        && !course.isArchived()));
    }

    @Test
    void appliesPriceAndArchiveEventsToTheReadModel() {
        CourseViewRepository repository = mock(CourseViewRepository.class);
        CourseProjection projection = new CourseProjection(repository);
        CourseView course = courseView("Ski débutant", 1, CourseType.INDIVIDUAL, Support.SKI,
                "45.00", 12L, 3L);
        when(repository.findById("course-1")).thenReturn(Optional.of(course));

        projection.on(new CoursePriceChangedEvent("course-1", new BigDecimal("50.00")));
        projection.on(new CourseArchivedEvent("course-1"));

        assertTrue(course.isArchived());
        verify(repository, org.mockito.Mockito.times(2)).save(course);
    }

    @Test
    void appliesCourseUpdateEventToTheReadModel() {
        CourseViewRepository repository = mock(CourseViewRepository.class);
        CourseProjection projection = new CourseProjection(repository);
        CourseView course = courseView("Ski débutant", 1, CourseType.INDIVIDUAL, Support.SKI,
                "45.00", 12L, 3L);
        when(repository.findById("course-1")).thenReturn(Optional.of(course));

        projection.on(new CourseUpdatedEvent("course-1", details("Ski avancé", 3, CourseType.COLLECTIVE_ADULT,
                Support.SNOWBOARD, "55.00", 14L, 5L)));

        assertEquals("Ski avancé", course.getName());
        assertEquals(3, course.getLevel());
        assertEquals(CourseType.COLLECTIVE_ADULT, course.getType());
        assertEquals(Support.SNOWBOARD, course.getSupport());
        assertEquals(new BigDecimal("55.00"), course.getPrice());
        assertEquals(14L, course.getInstructorId());
        assertEquals(5L, course.getPisteId());
        verify(repository).save(course);
    }

    private CourseCreatedEvent createdEvent(String name, int level, CourseType type, Support support,
                                            String price, long instructorId, long pisteId) {
        return new CourseCreatedEvent("course-1", details(name, level, type, support, price, instructorId, pisteId));
    }

    private CourseView courseView(String name, int level, CourseType type, Support support, String price,
                                  long instructorId, long pisteId) {
        return new CourseView("course-1", details(name, level, type, support, price, instructorId, pisteId), false);
    }

    private CourseDetails details(String name, int level, CourseType type, Support support, String price,
                                  long instructorId, long pisteId) {
        return new CourseDetails(name, level, type, support, new BigDecimal(price), instructorId, pisteId);
    }
}
