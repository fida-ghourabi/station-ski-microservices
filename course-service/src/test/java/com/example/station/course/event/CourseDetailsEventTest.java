package com.example.station.course.event;

import com.example.station.course.domain.CourseDetails;
import com.example.station.course.domain.CourseType;
import com.example.station.course.domain.Support;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CourseDetailsEventTest {
    @Test
    void eventEqualityUsesEventTypeCourseIdAndDetails() {
        CourseCreatedEvent first = new CourseCreatedEvent("course-1", details("Freestyle"));
        CourseCreatedEvent equal = new CourseCreatedEvent("course-1", details("Freestyle"));
        CourseCreatedEvent anotherId = new CourseCreatedEvent("course-2", details("Freestyle"));
        CourseCreatedEvent otherDetails = new CourseCreatedEvent("course-1", details("Slalom"));
        CourseUpdatedEvent otherEventType = new CourseUpdatedEvent("course-1", details("Freestyle"));

        assertTrue(first.equals(first));
        assertEquals(first, equal);
        assertEquals(first.hashCode(), equal.hashCode());
        assertFalse(first.equals(null));
        assertFalse(first.equals(anotherId));
        assertFalse(first.equals(otherDetails));
        assertFalse(first.equals(otherEventType));
        assertNotEquals(first.hashCode(), anotherId.hashCode());
    }

    @Test
    void eventExposesItsCourseDetailsThroughTheSharedAccessor() {
        CourseCreatedEvent event = new CourseCreatedEvent("course-1", details("Freestyle"));

        assertEquals("course-1", event.getCourseId());
        assertEquals(details("Freestyle"), event.courseDetails());
        assertEquals("Freestyle", event.getName());
        assertEquals(2, event.getLevel());
        assertEquals(CourseType.INDIVIDUAL, event.getType());
        assertEquals(Support.SNOWBOARD, event.getSupport());
        assertEquals(new BigDecimal("55.00"), event.getPrice());
        assertEquals(9L, event.getInstructorId());
        assertEquals(4L, event.getPisteId());
    }

    private CourseDetails details(String name) {
        return new CourseDetails(name, 2, CourseType.INDIVIDUAL, Support.SNOWBOARD,
                new BigDecimal("55.00"), 9L, 4L);
    }
}
