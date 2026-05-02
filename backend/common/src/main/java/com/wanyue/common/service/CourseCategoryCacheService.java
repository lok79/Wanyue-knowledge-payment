package com.wanyue.common.service;

import com.wanyue.common.db.CourseCategoryRecord;
import com.wanyue.common.db.CourseRepository;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

@Service
public class CourseCategoryCacheService {
    private static final Duration TTL = Duration.ofMinutes(5);

    private final CourseRepository courseRepository;
    private volatile CacheSnapshot snapshot;

    public CourseCategoryCacheService(CourseRepository courseRepository) {
        this.courseRepository = courseRepository;
    }

    public List<CourseCategoryRecord> getActiveCategories() {
        CacheSnapshot current = snapshot;
        if (current != null && current.expireAt().isAfter(Instant.now())) {
            return current.list();
        }
        synchronized (this) {
            current = snapshot;
            if (current != null && current.expireAt().isAfter(Instant.now())) {
                return current.list();
            }
            List<CourseCategoryRecord> list = courseRepository.findActiveCategories();
            snapshot = new CacheSnapshot(list, Instant.now().plus(TTL));
            return list;
        }
    }

    public CourseCategoryRecord requireActiveCategory(long categoryId) {
        return getActiveCategories().stream()
                .filter(item -> item.id() == categoryId)
                .findFirst()
                .orElseThrow();
    }

    private record CacheSnapshot(List<CourseCategoryRecord> list, Instant expireAt) {
    }
}
