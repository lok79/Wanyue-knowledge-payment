package com.wanyue.common.service;

import com.wanyue.common.dto.LiveDtos.LiveChatMessageResponse;
import com.wanyue.common.dto.LiveDtos.LiveChatMuteResponse;
import com.wanyue.common.dto.LiveDtos.LiveChatNoticeResponse;

public interface LiveChatEventPublisher {
    void publishMessageCreated(LiveChatMessageResponse message);

    void publishMessageDeleted(long roomId, long messageId);

    void publishUserMuted(LiveChatMuteResponse mute);

    void publishNoticeUpdated(LiveChatNoticeResponse notice);
}
