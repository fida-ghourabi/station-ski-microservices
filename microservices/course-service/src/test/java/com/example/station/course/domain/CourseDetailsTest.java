package com.example.station.course.domain;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CourseDetailsTest {
    @Test
    void exposesAllValuesAndReturnsItselfAsTheSharedDetailsObject() {
        CourseDetails details = details("  Freestyle  ");

        assertSame(details, details.courseDetails());
        assertEquals("  Freestyle  ", details.getName());
        assertEquals(2, details.getLevel());
        assertEquals(CourseType.INDIVIDUAL, details.getType());
        assertEquals(Support.SNOWBOARD, details.getSupport());
        assertEquals(new BigDecimal("55.00"), details.getPrice());
        assertEquals(9L, details.getInstructorId());
        assertEquals(4L, details.getPisteId());
    }

    @Test
    void trimsOnlyTheNameWhenCreatingNormalizedDetails() {
        CourseDetails original = details("  Freestyle  ");

        CourseDetails trimmed = original.withTrimmedName();

        assertNotSame(original, trimmed);
        assertEquals("Freestyle", trimmed.getName());
        assertEquals(original.getLevel(), trimmed.getLevel());
        assertEquals(original.getType(), trimmed.getType());
        assertEquals(original.getSupport(), trimmed.getSupport());
        assertEquals(original.getPrice(), trimmed.getPrice());
        assertEquals(original.getInstructorId(), trimmed.getInstructorId());
        assertEquals(original.getPisteId(), trimmed.getPisteId());
    }

    @Test
    void comparesValuesAndProducesMatchingHashCodes() {
        CourseDetails first = details("Freestyle");
        CourseDetails equal = details("Freestyle");

        assertTrue(first.equals(first));
        assertEquals(first, equal);
        assertEquals(first.hashCode(), equal.hashCode());
        assertFalse(first.equals(null));
        assertFalse(first.equals("Freestyle"));
        assertNotEquals(first, details("Different"));
    }

    private CourseDetails details(String name) {
        return new CourseDetails(name, 2, CourseType.INDIVIDUAL, Support.SNOWBOARD,
                new BigDecimal("55.00"), 9L, 4L);
    }
}
