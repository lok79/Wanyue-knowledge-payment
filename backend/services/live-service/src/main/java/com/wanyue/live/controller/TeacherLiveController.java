package com.wanyue.live.controller;

import com.wanyue.common.api.ApiResponse;
import com.wanyue.common.auth.AuthContext;
import com.wanyue.common.dto.LiveDtos.LiveRoomPageResponse;
import com.wanyue.common.dto.LiveDtos.LiveRoomResponse;
import com.wanyue.common.dto.LiveDtos.TeacherLiveCreateRequest;
import com.wanyue.common.dto.LiveDtos.TeacherLiveUpdateRequest;
import com.wanyue.common.service.LiveService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/teacher/v1/live")
public class TeacherLiveController {
    private final LiveService liveService;

    public TeacherLiveController(LiveService liveService) {
        this.liveService = liveService;
    }

    @GetMapping("/mine")
    public ApiResponse<LiveRoomPageResponse> mine(
            @RequestParam(required = false) Integer liveStatus,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int pageSize
    ) {
        return ApiResponse.ok(liveService.getTeacherRooms(
                AuthContext.currentUserId(),
                AuthContext.current().roleType(),
                liveStatus,
                page,
                pageSize
        ));
    }

    @PostMapping("/create")
    public ApiResponse<LiveRoomResponse> create(@Valid @RequestBody TeacherLiveCreateRequest request) {
        return ApiResponse.ok(liveService.createRoom(
                AuthContext.currentUserId(),
                AuthContext.current().roleType(),
                request
        ));
    }

    @PutMapping("/{id}")
    public ApiResponse<LiveRoomResponse> update(@PathVariable long id, @Valid @RequestBody TeacherLiveUpdateRequest request) {
        return ApiResponse.ok(liveService.updateRoom(
                AuthContext.currentUserId(),
                AuthContext.current().roleType(),
                id,
                request
        ));
    }

    @PostMapping("/{id}/start")
    public ApiResponse<LiveRoomResponse> start(@PathVariable long id) {
        return ApiResponse.ok(liveService.startRoom(
                AuthContext.currentUserId(),
                AuthContext.current().roleType(),
                id
        ));
    }

    @PostMapping("/{id}/stop")
    public ApiResponse<LiveRoomResponse> stop(@PathVariable long id) {
        return ApiResponse.ok(liveService.stopRoom(
                AuthContext.currentUserId(),
                AuthContext.current().roleType(),
                id
        ));
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> cancel(@PathVariable long id) {
        liveService.cancelRoom(
                AuthContext.currentUserId(),
                AuthContext.current().roleType(),
                id
        );
        return ApiResponse.ok(null);
    }
}
