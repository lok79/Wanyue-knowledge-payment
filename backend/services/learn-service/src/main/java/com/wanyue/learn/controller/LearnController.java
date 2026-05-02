package com.wanyue.learn.controller;

import com.wanyue.common.api.ApiResponse;
import com.wanyue.common.auth.AuthContext;
import com.wanyue.common.dto.LearnDtos.CourseProgressResponse;
import com.wanyue.common.dto.LearnDtos.CertificateItem;
import com.wanyue.common.dto.LearnDtos.CertificateListResponse;
import com.wanyue.common.dto.LearnDtos.LearnCourseLessonsResponse;
import com.wanyue.common.dto.LearnDtos.LearnLessonDetailResponse;
import com.wanyue.common.dto.LearnDtos.LessonAiAssetResponse;
import com.wanyue.common.dto.LearnDtos.LessonPlayAuthResponse;
import com.wanyue.common.dto.LearnDtos.MyCourseListResponse;
import com.wanyue.common.dto.LearnDtos.ProgressReportRequest;
import com.wanyue.common.dto.LearnDtos.ProgressReportResponse;
import com.wanyue.common.service.CertificateService;
import com.wanyue.common.service.LearnService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/learn/v1")
public class LearnController {
    private final LearnService learnService;
    private final CertificateService certificateService;

    public LearnController(LearnService learnService, CertificateService certificateService) {
        this.learnService = learnService;
        this.certificateService = certificateService;
    }

    @GetMapping("/my-courses")
    public ApiResponse<MyCourseListResponse> myCourses() {
        return ApiResponse.ok(learnService.getMyCourses(AuthContext.currentUserId()));
    }

    @GetMapping("/course/{courseId}/lessons")
    public ApiResponse<LearnCourseLessonsResponse> courseLessons(@PathVariable long courseId) {
        return ApiResponse.ok(learnService.getCourseLessons(AuthContext.currentUserId(), courseId));
    }

    @GetMapping("/lesson/{lessonId}")
    public ApiResponse<LearnLessonDetailResponse> lesson(@PathVariable long lessonId) {
        return ApiResponse.ok(learnService.getLessonDetail(AuthContext.currentUserId(), lessonId));
    }

    @GetMapping("/lesson/{lessonId}/play-auth")
    public ApiResponse<LessonPlayAuthResponse> lessonPlayAuth(@PathVariable long lessonId) {
        return ApiResponse.ok(learnService.getLessonPlayAuth(AuthContext.currentUserId(), lessonId));
    }

    @GetMapping("/lesson/{lessonId}/ai-asset")
    public ApiResponse<LessonAiAssetResponse> lessonAiAsset(@PathVariable long lessonId) {
        return ApiResponse.ok(learnService.getLessonAiAsset(AuthContext.currentUserId(), lessonId));
    }

    @PostMapping("/progress/report")
    public ApiResponse<ProgressReportResponse> report(@Valid @RequestBody ProgressReportRequest request) {
        return ApiResponse.ok(learnService.reportProgress(AuthContext.currentUserId(), request));
    }

    @GetMapping("/progress/{courseId}")
    public ApiResponse<CourseProgressResponse> progress(@PathVariable long courseId) {
        return ApiResponse.ok(learnService.getCourseProgress(AuthContext.currentUserId(), courseId));
    }

    @GetMapping("/certificates")
    public ApiResponse<CertificateListResponse> certificates() {
        return ApiResponse.ok(certificateService.getMyCertificates(AuthContext.currentUserId()));
    }

    @GetMapping("/certificate/{id}")
    public ApiResponse<CertificateItem> certificate(@PathVariable long id) {
        return ApiResponse.ok(certificateService.getCertificate(AuthContext.currentUserId(), id));
    }
}
