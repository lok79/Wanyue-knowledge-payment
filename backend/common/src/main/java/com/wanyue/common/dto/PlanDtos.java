package com.wanyue.common.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

import java.time.LocalDateTime;
import java.util.List;

public final class PlanDtos {
    private PlanDtos() {
    }

    public record PlanCourseItem(
            long courseId,
            long teacherId,
            String title,
            String coverUrl,
            String teacherName,
            String contentForm,
            boolean owned,
            int lessonCount,
            int learnedLessonCount,
            int overallProgressPercent,
            double overallProgressPercentDecimal,
            Long continueLessonId,
            String continueLessonTitle,
            LocalDateTime lastLearnAt,
            LocalDateTime queuedAt,
            String sourceLabel
    ) {
    }

    public record LearningPlanOverviewResponse(
            int weeklyTargetMinutes,
            int weekLearnedMinutes,
            int todayLearnMinutes,
            int todaySuggestedMinutes,
            int weeklyProgressPercent,
            int remainingMinutes,
            int remainingDays,
            boolean reminderEnabled,
            String reminderTime,
            long queueCount,
            List<PlanCourseItem> todayPlan,
            List<PlanCourseItem> queue,
            PlanCourseItem focusCourse
    ) {
    }

    public record PlanSettingsUpdateRequest(
            @Min(30) @Max(6000) int weeklyTargetMinutes,
            boolean reminderEnabled,
            @NotBlank
            @Pattern(regexp = "^([01]\\d|2[0-3]):[0-5]\\d$", message = "提醒时间格式不合法")
            String reminderTime
    ) {
    }
}
