package com.bajimandi.pjb.model;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;

/**
 * Filter intervals for dashboard financial period metrics.
 */
public enum DateFilterOption {

    TODAY("Today"),
    YESTERDAY("Yesterday"),
    THIS_WEEK("This Week"),
    THIS_MONTH("This Month"),
    CUSTOM("Custom Date Range");

    private final String displayName;

    DateFilterOption(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }

    /**
     * Calculates the [startDate, endDate] inclusive range for this filter option.
     *
     * @param reference Reference date (usually today).
     * @return 2-element array [start, end]. For CUSTOM, returns [reference, reference] as fallback.
     */
    public LocalDate[] getDateRange(LocalDate reference) {
        LocalDate base = (reference != null) ? reference : LocalDate.now();
        switch (this) {
            case TODAY:
                return new LocalDate[]{base, base};
            case YESTERDAY:
                LocalDate yesterday = base.minusDays(1);
                return new LocalDate[]{yesterday, yesterday};
            case THIS_WEEK:
                LocalDate startOfWeek = base.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
                return new LocalDate[]{startOfWeek, base};
            case THIS_MONTH:
                LocalDate startOfMonth = base.with(TemporalAdjusters.firstDayOfMonth());
                return new LocalDate[]{startOfMonth, base};
            case CUSTOM:
            default:
                return new LocalDate[]{base, base};
        }
    }

    @Override
    public String toString() {
        return displayName;
    }
}

