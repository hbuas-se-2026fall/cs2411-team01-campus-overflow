package com.campusoverflow.discovery.interfaces;

import com.campusoverflow.discovery.application.NotificationView;
import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * 站内通知 SSE 连接登记表。按接收人维护活动连接；新通知产生时由端口适配器推送，
 * 断线/超时/异常即摘除连接。前端在 SSE 不可用时回退到轮询兜底（见 useNotificationStream）。
 */
@Component
public class NotificationStreamRegistry {

    private static final long TIMEOUT_MILLIS = 1_800_000L;

    private final Map<Long, SseEmitter> emitters = new ConcurrentHashMap<>();

    /** 建立当前登录用户的 SSE 连接，并在结束/超时/出错时自动清理。 */
    public SseEmitter register(long userId) {
        SseEmitter emitter = new SseEmitter(TIMEOUT_MILLIS);
        emitters.put(userId, emitter);
        Runnable cleanup = () -> emitters.remove(userId, emitter);
        emitter.onCompletion(cleanup);
        emitter.onTimeout(cleanup);
        emitter.onError(error -> cleanup.run());
        try {
            emitter.send(SseEmitter.event().name("ready").data("ok"));
        } catch (IOException | IllegalStateException ignored) {
            cleanup.run();
        }
        return emitter;
    }

    /** 向指定接收人推送一条通知；连接已失效则摘除。 */
    public void push(long userId, NotificationView notification) {
        SseEmitter emitter = emitters.get(userId);
        if (emitter == null) {
            return;
        }
        try {
            emitter.send(SseEmitter.event().name("notification").data(notification));
        } catch (IOException | IllegalStateException e) {
            emitters.remove(userId, emitter);
        }
    }
}
