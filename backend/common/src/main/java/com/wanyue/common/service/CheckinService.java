package com.wanyue.common.service;

import com.wanyue.common.db.CheckinRepository;
import com.wanyue.common.dto.CheckinDtos;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class CheckinService {
    private final CheckinRepository checkinRepository;

    public CheckinService(CheckinRepository checkinRepository) {
        this.checkinRepository = checkinRepository;
    }

    public CheckinDtos.CheckinResult checkin(long userId, int learnSeconds) {
        boolean already = checkinRepository.findTodayCheckin(userId) != null;
        checkinRepository.upsertTodayCheckin(userId, Math.max(learnSeconds, 1));
        int streak = checkinRepository.computeStreakDays(userId);
        int total = checkinRepository.countTotalCheckinDays(userId);
        var today = checkinRepository.findTodayCheckin(userId);
        int todaySec = today != null ? today.learnSeconds() : 0;
        return new CheckinDtos.CheckinResult(already, streak, total, todaySec);
    }

    public CheckinDtos.CheckinStatus getStatus(long userId) {
        boolean today = checkinRepository.findTodayCheckin(userId) != null;
        int streak = checkinRepository.computeStreakDays(userId);
        int total = checkinRepository.countTotalCheckinDays(userId);
        LocalDate last = checkinRepository.findLastCheckinDate(userId);
        return new CheckinDtos.CheckinStatus(today, streak, total, last);
    }

    public CheckinDtos.CalendarResponse getCalendar(long userId) {
        LocalDate today = LocalDate.now();
        LocalDate from = today.minusDays(60);
        LocalDate to = today;

        var rows = checkinRepository.findCalendarRows(userId, from, to);
        Set<LocalDate> dateSet = rows.stream()
                .map(r -> r.checkinDate())
                .collect(Collectors.toSet());
        java.util.Map<LocalDate, Integer> secMap = rows.stream()
                .collect(Collectors.toMap(r -> r.checkinDate(), r -> r.learnSeconds(), (a, b) -> a + b));

        List<CheckinDtos.CalendarDay> days = new ArrayList<>();
        for (LocalDate d = from; !d.isAfter(to); d = d.plusDays(1)) {
            days.add(new CheckinDtos.CalendarDay(
                    d,
                    dateSet.contains(d) ? secMap.getOrDefault(d, 0) : 0,
                    d.equals(today)));
        }

        int streak = checkinRepository.computeStreakDays(userId);
        int total = checkinRepository.countTotalCheckinDays(userId);
        return new CheckinDtos.CalendarResponse(days, streak, total);
    }
}
