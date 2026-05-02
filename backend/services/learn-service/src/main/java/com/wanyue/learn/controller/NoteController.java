package com.wanyue.learn.controller;

import com.wanyue.common.api.ApiResponse;
import com.wanyue.common.auth.AuthContext;
import com.wanyue.common.dto.NoteDtos;
import com.wanyue.common.service.NoteService;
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
@RequestMapping("/api/note/v1")
public class NoteController {
    private final NoteService noteService;

    public NoteController(NoteService noteService) {
        this.noteService = noteService;
    }

    @PostMapping("/create")
    public ApiResponse<NoteDtos.NoteItem> create(@Valid @RequestBody NoteDtos.NoteCreateRequest request) {
        return ApiResponse.ok(noteService.create(AuthContext.currentUserId(), request));
    }

    @PutMapping("/{noteId}")
    public ApiResponse<NoteDtos.NoteItem> update(@PathVariable long noteId, @Valid @RequestBody NoteDtos.NoteUpdateRequest request) {
        return ApiResponse.ok(noteService.update(AuthContext.currentUserId(), noteId, request));
    }

    @DeleteMapping("/{noteId}")
    public ApiResponse<Void> delete(@PathVariable long noteId) {
        noteService.delete(AuthContext.currentUserId(), noteId);
        return ApiResponse.ok(null);
    }

    @GetMapping("/my-lesson")
    public ApiResponse<NoteDtos.NoteListResponse> myNotesByLesson(@RequestParam long lessonId) {
        return ApiResponse.ok(noteService.getMyNotesByLesson(AuthContext.currentUserId(), lessonId));
    }

    @GetMapping("/my-course")
    public ApiResponse<NoteDtos.NoteListResponse> myNotesByCourse(
            @RequestParam long courseId,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int pageSize
    ) {
        return ApiResponse.ok(noteService.getMyNotesByCourse(AuthContext.currentUserId(), courseId, page, pageSize));
    }

    @GetMapping("/public-lesson")
    public ApiResponse<NoteDtos.NoteListResponse> publicNotesByLesson(
            @RequestParam long lessonId,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int pageSize
    ) {
        return ApiResponse.ok(noteService.getPublicNotesByLesson(AuthContext.currentUserId(), lessonId, page, pageSize));
    }
}
