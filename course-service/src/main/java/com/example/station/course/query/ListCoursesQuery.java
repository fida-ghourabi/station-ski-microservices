package com.example.station.course.query;

public class ListCoursesQuery {
    private final boolean includeArchived;

    public ListCoursesQuery(boolean includeArchived) {
        this.includeArchived = includeArchived;
    }

    public boolean isIncludeArchived() {
        return includeArchived;
    }
}
