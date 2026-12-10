package com.example.station.course.query;

import com.example.station.course.domain.CourseDetails;
import com.example.station.course.domain.CourseType;
import com.example.station.course.domain.Support;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class CourseQueryHandlerTest {
    @Test
    void canExcludeArchivedCoursesFromTheReadModel() {
        CourseViewRepository repository = mock(CourseViewRepository.class);
        CourseView active = course("active-course", false);
        CourseView archived = course("archived-course", true);
        when(repository.findAll()).thenReturn(Arrays.asList(active, archived));
        CourseQueryHandler handler = new CourseQueryHandler(repository);

        List<CourseView> results = handler.handle(new ListCoursesQuery(false));

        assertEquals(Arrays.asList(active), results);
    }

    @Test
    void canIncludeArchivedCoursesInTheReadModel() {
        CourseViewRepository repository = mock(CourseViewRepository.class);
        List<CourseView> courses = Arrays.asList(course("active-course", false), course("archived-course", true));
        when(repository.findAll()).thenReturn(courses);
        CourseQueryHandler handler = new CourseQueryHandler(repository);

        assertEquals(courses, handler.handle(new ListCoursesQuery(true)));
    }

    private CourseView course(String courseId, boolean archived) {
        CourseDetails details = new CourseDetails("Cours", 1, CourseType.INDIVIDUAL, Support.SKI,
                new BigDecimal("45.00"), 12L, 3L);
        return new CourseView(courseId, details, archived);
    }
}
