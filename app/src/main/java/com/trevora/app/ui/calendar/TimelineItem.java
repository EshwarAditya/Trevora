package com.trevora.app.ui.calendar;

public class TimelineItem {
    private String time;
    private String title;
    private String description;
    private String type; // "START" | "CHECKPOINT" | "PHOTO" | "NOTE" | "END"

    public TimelineItem() {}

    public TimelineItem(String time, String title, String description, String type) {
        this.time = time;
        this.title = title;
        this.description = description;
        this.type = type;
    }

    public String getTime() {
        return time;
    }

    public void setTime(String time) {
        this.time = time;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }
}
