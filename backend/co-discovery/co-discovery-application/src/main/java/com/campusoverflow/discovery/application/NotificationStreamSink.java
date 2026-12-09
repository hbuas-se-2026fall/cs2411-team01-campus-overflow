package com.campusoverflow.discovery.application;

/**
 * 通知实时推送出站端口：应用层在通知落库后调用，由接口层接入 SSE 连接登记表实现。
 * 连接不存在（离线）时静默忽略；前端在 SSE 不可用时回退轮询。
 */
public interface NotificationStreamSink {

    void push(long userId, NotificationView notification);
}
