package com.wanyue.course.controller;

import com.wanyue.common.api.ApiResponse;
import com.wanyue.common.dto.CourseDtos.CourseDetailResponse;
import com.wanyue.common.dto.CourseDtos.CourseLessonCatalogResponse;
import com.wanyue.common.dto.CourseDtos.CourseListResponse;
import com.wanyue.common.dto.CourseDtos.HomeResponse;
import com.wanyue.common.dto.LearnDtos.LessonPlayAuthResponse;
import com.wanyue.common.service.CourseService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/course/v1")
public class CourseQueryController {
    private final CourseService courseService;

    public CourseQueryController(CourseService courseService) {
        this.courseService = courseService;
    }

    @GetMapping("/home")
    public ApiResponse<HomeResponse> home() {
        return ApiResponse.ok(courseService.getHome());
    }

    @GetMapping("/list")
    public ApiResponse<CourseListResponse> list(
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) String contentType,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "new") String sort,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int pageSize
    ) {
        return ApiResponse.ok(courseService.getPublishedList(categoryId, contentType, keyword, sort, page, pageSize));
    }

    @GetMapping("/{courseId}")
    public ApiResponse<CourseDetailResponse> detail(@PathVariable long courseId) {
        return ApiResponse.ok(courseService.getPublishedDetail(courseId));
    }

    @GetMapping("/teacher/{teacherId}/courses")
    public ApiResponse<CourseListResponse> teacherCourses(
            @PathVariable long teacherId,
            @RequestParam(required = false) Long excludeCourseId,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "4") int pageSize
    ) {
        return ApiResponse.ok(courseService.getPublishedTeacherCourses(teacherId, excludeCourseId, page, pageSize));
    }

    @GetMapping("/{courseId}/lessons")
    public ApiResponse<CourseLessonCatalogResponse> lessons(@PathVariable long courseId) {
        return ApiResponse.ok(courseService.getPublishedLessons(courseId));
    }

    @GetMapping("/{courseId}/trial-lessons")
    public ApiResponse<CourseLessonCatalogResponse> trialLessons(@PathVariable long courseId) {
        return ApiResponse.ok(courseService.getPublishedTrialLessons(courseId));
    }

    @GetMapping("/trial/lesson/{lessonId}/play-auth")
    public ApiResponse<LessonPlayAuthResponse> trialLessonPlayAuth(@PathVariable long lessonId) {
        return ApiResponse.ok(courseService.getPublishedTrialLessonPlayAuth(lessonId));
    }
}
