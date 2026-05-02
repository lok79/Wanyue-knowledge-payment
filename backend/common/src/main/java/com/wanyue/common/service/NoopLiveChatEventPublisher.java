package com.wanyue.common.service;

import com.wanyue.common.dto.LiveDtos.LiveChatMessageResponse;
import com.wanyue.common.dto.LiveDtos.LiveChatMuteResponse;
import com.wanyue.common.dto.LiveDtos.LiveChatNoticeResponse;
import org.springframework.stereotype.Service;

@Service
public class NoopLiveChatEventPublisher implements LiveChatEventPublisher {
    @Override
    public void publishMessageCreated(LiveChatMessageResponse message) {
    }

    @Override
    public void publishMessageDeleted(long roomId, long messageId) {
    }

    @Override
    public void publishUserMuted(LiveChatMuteResponse mute) {
    }

    @Override
    public void publishNoticeUpdated(LiveChatNoticeResponse notice) {
    }
}
