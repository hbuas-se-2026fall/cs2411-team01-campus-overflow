package com.campusoverflow.discovery.interfaces;

import com.campusoverflow.discovery.application.NotificationStreamSink;
import com.campusoverflow.discovery.application.NotificationView;
import org.springframework.stereotype.Component;

/** 应用层出站端口的 SSE 适配：把落库后的通知转发给活动 SSE 连接。 */
@Component
public class RegistryNotificationStreamSink implements NotificationStreamSink {

    private final NotificationStreamRegistry registry;

    public RegistryNotificationStreamSink(NotificationStreamRegistry registry) {
        this.registry = registry;
    }

    @Override
    public void push(long userId, NotificationView notification) {
        registry.push(userId, notification);
    }
}
