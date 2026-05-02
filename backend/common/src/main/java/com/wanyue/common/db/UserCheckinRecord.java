package com.wanyue.common.db;

import java.time.LocalDate;
import java.time.LocalDateTime;

public record UserCheckinRecord(
        long id,
        long userId,
        LocalDate checkinDate,
        int learnSeconds,
        LocalDateTime createdAt
) {
}
