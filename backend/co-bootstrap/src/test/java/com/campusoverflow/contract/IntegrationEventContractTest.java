package com.campusoverflow.contract;

import static org.assertj.core.api.Assertions.assertThat;

import com.campusoverflow.shared.event.IntegrationEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import java.lang.reflect.Constructor;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * 跨限界上下文集成事件的消费者驱动契约测试。
 * <p>生产者（Identity / Q&A / Reputation）发布的事件必须是不可变 record，且能被
 * Jackson 按共享 schema 序列化并反序列化回来；事件标识 {@code eventId} 与时间戳
 * {@code occurredAt} 在往返后不得丢失，供消费者幂等处理。</p>
 */
class IntegrationEventContractTest {

    private static final Instant NOW = Instant.parse("2026-10-08T06:00:00Z");
    private final ObjectMapper mapper = new ObjectMapper().registerModule(new JavaTimeModule());

    private static final List<Class<? extends IntegrationEvent>> EVENT_CLASSES = List.of(
            com.campusoverflow.identity.api.event.UserRegisteredEvent.class,
            com.campusoverflow.qa.api.event.AnswerAcceptedEvent.class,
            com.campusoverflow.qa.api.event.AnswerEndorsedEvent.class,
            com.campusoverflow.qa.api.event.AnswerSubmittedEvent.class,
            com.campusoverflow.qa.api.event.CommentPostedEvent.class,
            com.campusoverflow.qa.api.event.ContentDeletedEvent.class,
            com.campusoverflow.qa.api.event.QuestionEditedEvent.class,
            com.campusoverflow.qa.api.event.QuestionPostedEvent.class,
            com.campusoverflow.qa.api.event.VoteCastEvent.class,
            com.campusoverflow.reputation.api.event.BadgeAwardedEvent.class,
            com.campusoverflow.reputation.api.event.BountyAwardedEvent.class,
            com.campusoverflow.reputation.api.event.BountyClosedEvent.class,
            com.campusoverflow.reputation.api.event.BountyOpenedEvent.class,
            com.campusoverflow.reputation.api.event.ReputationChangedEvent.class);

    @Test
    @DisplayName("所有集成事件均为 record，并实现 IntegrationEvent 发布语言接口")
    void eventsAreRecordsImplementingIntegrationEvent() {
        for (Class<? extends IntegrationEvent> type : EVENT_CLASSES) {
            assertThat(type.isRecord()).as("%s 应为 record", type.getSimpleName()).isTrue();
            assertThat(IntegrationEvent.class.isAssignableFrom(type)).isTrue();
        }
    }

    @Test
    @DisplayName("事件 JSON 往返：序列化后可反序列化，标识与时间戳不丢失")
    void eventRoundTripsThroughJackson() throws Exception {
        for (Class<? extends IntegrationEvent> type : EVENT_CLASSES) {
            IntegrationEvent sample = sampleInstance(type);
            String json = mapper.writeValueAsString(sample);
            IntegrationEvent restored = mapper.readValue(json, type);

            assertThat(restored).isEqualTo(sample);
            assertThat(restored.eventId()).isEqualTo(sample.eventId());
            assertThat(restored.occurredAt()).isEqualTo(sample.occurredAt());
        }
    }

    @SuppressWarnings("unchecked")
    private <T> T sampleInstance(Class<T> type) throws Exception {
        Constructor<?> ctor = type.getDeclaredConstructors()[0];
        Class<?>[] params = ctor.getParameterTypes();
        Object[] args = new Object[params.length];
        for (int i = 0; i < params.length; i++) {
            args[i] = defaultValue(params[i]);
        }
        ctor.setAccessible(true);
        return (T) ctor.newInstance(args);
    }

    private static Object defaultValue(Class<?> type) {
        if (type == String.class) {
            return "evt-contract";
        }
        if (type == Instant.class) {
            return NOW;
        }
        if (type == long.class || type == Long.class) {
            return 1L;
        }
        if (type == int.class || type == Integer.class) {
            return 1;
        }
        if (type == boolean.class || type == Boolean.class) {
            return false;
        }
        if (type.isEnum()) {
            return type.getEnumConstants()[0];
        }
        return null;
    }
}
