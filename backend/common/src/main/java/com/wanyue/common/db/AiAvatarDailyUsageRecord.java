package com.wanyue.common.db;

import java.time.LocalDate;

public record AiAvatarDailyUsageRecord(
        long userId,
        LocalDate usageDate,
        int totalCount,
        int freeCount,
        int paidCount,
        int paidCredit
) {
}
