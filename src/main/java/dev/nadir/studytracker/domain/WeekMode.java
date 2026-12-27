package dev.nadir.studytracker.domain;

public enum WeekMode {
    TERM("Term Capacity"),
    SUMMER("Summer Capacity"),
    EXAM_PREP("DAW Exam Prep (Review Only)"),
    BUFFER("Post-Exam Recovery Buffer");

    private final String label;

    WeekMode(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
