package com.example.station.course.api;

import com.example.station.course.domain.CourseDetails;
import com.example.station.course.domain.CourseType;
import com.example.station.course.domain.Support;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CourseDetailsRequestTest {
    @Test
    void mapsRequestFieldsToCourseDetails() {
        CourseDetailsRequest request = new CourseDetailsRequest();
        request.setName("Freestyle");
        request.setLevel(2);
        request.setType(CourseType.INDIVIDUAL);
        request.setSupport(Support.SNOWBOARD);
        request.setPrice(new BigDecimal("55.00"));
        request.setInstructorId(9L);
        request.setPisteId(4L);

        assertEquals("Freestyle", request.getName());
        assertEquals(2, request.getLevel());
        assertEquals(CourseType.INDIVIDUAL, request.getType());
        assertEquals(Support.SNOWBOARD, request.getSupport());
        assertEquals(new BigDecimal("55.00"), request.getPrice());
        assertEquals(9L, request.getInstructorId());
        assertEquals(4L, request.getPisteId());

        CourseDetails details = request.toCourseDetails();
        assertEquals(request.getName(), details.getName());
        assertEquals(request.getLevel(), details.getLevel());
        assertEquals(request.getType(), details.getType());
        assertEquals(request.getSupport(), details.getSupport());
        assertEquals(request.getPrice(), details.getPrice());
        assertEquals(request.getInstructorId(), details.getInstructorId());
        assertEquals(request.getPisteId(), details.getPisteId());
    }
}
