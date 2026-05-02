package com.wanyue.course.controller;

import com.wanyue.common.api.ApiResponse;
import com.wanyue.common.auth.AuthContext;
import com.wanyue.common.dto.CourseDtos.TeacherCourseDetailResponse;
import com.wanyue.common.dto.CourseDtos.TeacherCourseOffShelfRequest;
import com.wanyue.common.dto.CourseDtos.TeacherCoursePageResponse;
import com.wanyue.common.dto.CourseDtos.TeacherCourseUpsertRequest;
import com.wanyue.common.dto.CourseDtos.TeacherLessonUpsertRequest;
import com.wanyue.common.dto.CourseDtos.TeacherLessonVideoUploadResponse;
import com.wanyue.common.service.CourseService;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/teacher/v1/course")
public class TeacherCourseController {
    private final CourseService courseService;

    public TeacherCourseController(CourseService courseService) {
        this.courseService = courseService;
    }

    @GetMapping("/mine")
    public ApiResponse<TeacherCoursePageResponse> mine(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Integer status,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int pageSize
    ) {
        return ApiResponse.ok(courseService.getTeacherCoursePage(
                AuthContext.currentUserId(),
                AuthContext.current().roleType(),
                keyword,
                status,
                page,
                pageSize
        ));
    }

    @GetMapping("/{id}")
    public ApiResponse<TeacherCourseDetailResponse> detail(@PathVariable long id) {
        return ApiResponse.ok(courseService.getTeacherCourseDetail(
                AuthContext.currentUserId(),
                AuthContext.current().roleType(),
                id
        ));
    }

    @PostMapping("/create")
    public ApiResponse<TeacherCourseDetailResponse> create(@Valid @RequestBody TeacherCourseUpsertRequest request) {
        return ApiResponse.ok(courseService.createCourse(
                AuthContext.currentUserId(),
                AuthContext.current().roleType(),
                request
        ));
    }

    @PutMapping("/{id}")
    public ApiResponse<TeacherCourseDetailResponse> update(@PathVariable long id, @Valid @RequestBody TeacherCourseUpsertRequest request) {
        return ApiResponse.ok(courseService.updateCourse(
                AuthContext.currentUserId(),
                AuthContext.current().roleType(),
                id,
                request
        ));
    }

    @PostMapping("/{id}/submit-audit")
    public ApiResponse<TeacherCourseDetailResponse> submitAudit(@PathVariable long id) {
        return ApiResponse.ok(courseService.submitAudit(
                AuthContext.currentUserId(),
                AuthContext.current().roleType(),
                id
        ));
    }

    @PostMapping("/{id}/submit-off-shelf")
    public ApiResponse<TeacherCourseDetailResponse> submitOffShelf(@PathVariable long id, @Valid @RequestBody TeacherCourseOffShelfRequest request) {
        return ApiResponse.ok(courseService.submitOffShelf(
                AuthContext.currentUserId(),
                AuthContext.current().roleType(),
                id,
                request
        ));
    }

    @PostMapping("/{id}/lesson/create")
    public ApiResponse<TeacherCourseDetailResponse> createLesson(
            @PathVariable long id,
            @Valid @RequestBody TeacherLessonUpsertRequest request
    ) {
        return ApiResponse.ok(courseService.createLesson(
                AuthContext.currentUserId(),
                AuthContext.current().roleType(),
                id,
                request
        ));
    }

    @PutMapping("/{id}/lesson/{lessonId}")
    public ApiResponse<TeacherCourseDetailResponse> updateLesson(
            @PathVariable long id,
            @PathVariable long lessonId,
            @Valid @RequestBody TeacherLessonUpsertRequest request
    ) {
        return ApiResponse.ok(courseService.updateLesson(
                AuthContext.currentUserId(),
                AuthContext.current().roleType(),
                id,
                lessonId,
                request
        ));
    }

    @DeleteMapping("/{id}/lesson/{lessonId}")
    public ApiResponse<TeacherCourseDetailResponse> deleteLesson(
            @PathVariable long id,
            @PathVariable long lessonId
    ) {
        return ApiResponse.ok(courseService.deleteLesson(
                AuthContext.currentUserId(),
                AuthContext.current().roleType(),
                id,
                lessonId
        ));
    }

    @PostMapping(value = "/{id}/lesson/upload-video", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<TeacherLessonVideoUploadResponse> uploadLessonVideo(
            @PathVariable long id,
            @RequestParam("file") MultipartFile file,
            @RequestParam(required = false) String title
    ) {
        return ApiResponse.ok(courseService.uploadLessonVideo(
                AuthContext.currentUserId(),
                AuthContext.current().roleType(),
                id,
                file,
                title
        ));
    }
}
