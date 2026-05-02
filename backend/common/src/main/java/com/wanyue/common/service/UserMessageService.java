package com.wanyue.common.service;

import com.wanyue.common.db.InteractionRepository;
import org.springframework.stereotype.Service;

@Service
public class UserMessageService {
    private final InteractionRepository interactionRepository;

    public UserMessageService(InteractionRepository interactionRepository) {
        this.interactionRepository = interactionRepository;
    }

    public void sendCourseMessage(long userId, long courseId, String title, String content) {
        interactionRepository.createMessage(userId, "course", courseId, title, content);
    }

    public void sendOrderMessage(long userId, long orderId, String title, String content) {
        interactionRepository.createMessage(userId, "order", orderId, title, content);
    }

    public void sendFeedbackMessage(long userId, long feedbackId, String title, String content) {
        interactionRepository.createMessage(userId, "feedback", feedbackId, title, content);
    }

    public void sendTeacherMessage(long userId, long teacherId, String title, String content) {
        interactionRepository.createMessage(userId, "teacher", teacherId, title, content);
    }

    public void sendLiveMessage(long userId, long liveRoomId, String title, String content) {
        interactionRepository.createMessage(userId, "live", liveRoomId, title, content);
    }

    public void sendReportMessage(long userId, long reportId, String title, String content) {
        interactionRepository.createMessage(userId, "report", reportId, title, content);
    }

    public void sendSystemMessage(long userId, String title, String content) {
        interactionRepository.createMessage(userId, "system", null, title, content);
    }

    public long sendSystemMessageWithId(long userId, String title, String content) {
        return interactionRepository.createMessage(userId, "system", null, title, content);
    }
}
