package com.trevora.app.ui.calendar;

/**
 * Model class representing a single cell in the Travel Calendar grid.
 */
public class CalendarDayModel {

    private final int dayNumber;
    private final int month;         // 0-indexed (0 = Jan, 11 = Dec)
    private final int year;
    private final String dateString; // "yyyy-MM-dd"
    private final boolean isCurrentMonth;
    private final boolean isToday;
    private boolean hasTrip;
    private boolean isSelected;

    public CalendarDayModel(int dayNumber, int month, int year, String dateString,
                            boolean isCurrentMonth, boolean isToday, boolean hasTrip, boolean isSelected) {
        this.dayNumber = dayNumber;
        this.month = month;
        this.year = year;
        this.dateString = dateString;
        this.isCurrentMonth = isCurrentMonth;
        this.isToday = isToday;
        this.hasTrip = hasTrip;
        this.isSelected = isSelected;
    }

    public int getDayNumber() {
        return dayNumber;
    }

    public int getMonth() {
        return month;
    }

    public int getYear() {
        return year;
    }

    public String getDateString() {
        return dateString;
    }

    public boolean isCurrentMonth() {
        return isCurrentMonth;
    }

    public boolean isToday() {
        return isToday;
    }

    public boolean hasTrip() {
        return hasTrip;
    }

    public void setHasTrip(boolean hasTrip) {
        this.hasTrip = hasTrip;
    }

    public boolean isSelected() {
        return isSelected;
    }

    public void setSelected(boolean selected) {
        isSelected = selected;
    }
}
