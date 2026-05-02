package com.wanyue.admin.controller;

import com.wanyue.common.api.ApiResponse;
import com.wanyue.common.auth.AuthContext;
import com.wanyue.common.dto.CourseDtos.AdminCourseAuditRequest;
import com.wanyue.common.dto.CourseDtos.AdminCourseReviewPageResponse;
import com.wanyue.common.dto.CourseDtos.AdminPendingCoursePageResponse;
import com.wanyue.common.dto.CourseDtos.TeacherCourseDetailResponse;
import com.wanyue.common.dto.LearnDtos.LessonPlayAuthResponse;
import com.wanyue.common.service.CourseService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/v1/courses")
public class CourseAdminController {
    private final CourseService courseService;

    public CourseAdminController(CourseService courseService) {
        this.courseService = courseService;
    }

    @GetMapping("/pending")
    public ApiResponse<AdminPendingCoursePageResponse> pending(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int pageSize
    ) {
        return ApiResponse.ok(courseService.getPendingCourses(AuthContext.current().roleType(), page, pageSize));
    }

    @GetMapping("/review-list")
    public ApiResponse<AdminCourseReviewPageResponse> reviewList(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "50") int pageSize
    ) {
        return ApiResponse.ok(courseService.getAdminCourseReviews(AuthContext.current().roleType(), page, pageSize));
    }

    @GetMapping("/{id}")
    public ApiResponse<TeacherCourseDetailResponse> detail(@PathVariable long id) {
        return ApiResponse.ok(courseService.getAdminCourseDetail(AuthContext.current().roleType(), id));
    }

    @GetMapping("/{courseId}/lessons/{lessonId}/play-auth")
    public ApiResponse<LessonPlayAuthResponse> lessonPlayAuth(@PathVariable long courseId, @PathVariable long lessonId) {
        return ApiResponse.ok(courseService.getAdminLessonPlayAuth(AuthContext.current().roleType(), courseId, lessonId));
    }

    @PostMapping("/{id}/audit")
    public ApiResponse<TeacherCourseDetailResponse> audit(@PathVariable long id, @Valid @RequestBody AdminCourseAuditRequest request) {
        return ApiResponse.ok(courseService.auditCourse(
                AuthContext.currentUserId(),
                AuthContext.current().roleType(),
                id,
                request
        ));
    }
}
