package com.wanyue.common.dto;

import java.time.LocalDate;
import java.util.List;

public final class CheckinDtos {
    private CheckinDtos() {}

    public record CheckinStatus(
            boolean checkedInToday,
            int streakDays,
            int totalDays,
            LocalDate lastCheckinDate
    ) {}

    public record CheckinResult(
            boolean alreadyCheckedIn,
            int streakDays,
            int totalDays,
            int todayLearnSeconds
    ) {}

    public record CalendarDay(
            LocalDate date,
            int learnSeconds,
            boolean isToday
    ) {}

    public record CalendarResponse(
            List<CalendarDay> days,
            int streakDays,
            int totalDays
    ) {}
}
