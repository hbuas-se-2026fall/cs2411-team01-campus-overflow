package com.campusoverflow.identity.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.campusoverflow.identity.api.event.UserRegisteredEvent;
import com.campusoverflow.identity.domain.PasswordHasher;
import com.campusoverflow.identity.domain.User;
import com.campusoverflow.identity.domain.UserRepository;
import com.campusoverflow.shared.audit.AuditTrail;
import com.campusoverflow.shared.domain.BusinessRuleException;
import com.campusoverflow.shared.domain.ConflictException;
import com.campusoverflow.shared.event.IntegrationEvent;
import com.campusoverflow.shared.event.IntegrationEventPublisher;
import com.campusoverflow.shared.page.PageRequest;
import com.campusoverflow.shared.page.PageResult;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** 注册用例编排测试：唯一性校验、事件发布与审计留痕（不依赖 Spring 容器与数据库）。 */
class UserRegistrationServiceTest {

    private static final Instant NOW = Instant.parse("2026-10-08T06:00:00Z");
    private final Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);

    private final InMemoryUsers users = new InMemoryUsers();
    private final StubHasher hasher = new StubHasher();
    private final RecordingEvents events = new RecordingEvents();
    private final RecordingAudit audit = new RecordingAudit();

    private UserRegistrationService service;

    @BeforeEach
    void setUp() {
        service = new UserRegistrationService(users, hasher, events, audit, clock);
    }

    private static RegisterUserCommand command(String username, String displayName, String email) {
        return new RegisterUserCommand(username, displayName, email, "Passw0rd!", "计算机工程学院", "计科2411");
    }

    @Test
    @DisplayName("注册成功：保存用户、发布注册事件并记录审计")
    void registerSuccessPublishesEventAndAudit() {
        long id = service.register(command("2023001217", "小明", "ming@campus.edu"));

        assertThat(id).isPositive();
        assertThat(users.store).hasSize(1);
        List<UserRegisteredEvent> registered = events.ofType(UserRegisteredEvent.class);
        assertThat(registered).hasSize(1);
        assertThat(registered.get(0).userId()).isEqualTo(id);
        assertThat(registered.get(0).displayName()).isEqualTo("小明");
        assertThat(audit.actions).contains("USER_REGISTERED");
    }

    @Test
    @DisplayName("学号已注册：抛出 ID-2001 冲突")
    void rejectsDuplicateUsername() {
        service.register(command("2023001217", "小明", "ming@campus.edu"));

        assertThatThrownBy(() -> service.register(command("2023001217", "小红", "hong@campus.edu")))
                .isInstanceOf(ConflictException.class)
                .extracting(ex -> ((ConflictException) ex).code()).isEqualTo("ID-2001");
    }

    @Test
    @DisplayName("昵称已被使用：抛出 ID-2002 冲突")
    void rejectsDuplicateDisplayName() {
        service.register(command("2023001217", "小明", "ming@campus.edu"));

        assertThatThrownBy(() -> service.register(command("2023001218", "小明", "hong@campus.edu")))
                .isInstanceOf(ConflictException.class)
                .extracting(ex -> ((ConflictException) ex).code()).isEqualTo("ID-2002");
    }

    @Test
    @DisplayName("邮箱已被使用：抛出 ID-2003 冲突")
    void rejectsDuplicateEmail() {
        service.register(command("2023001217", "小明", "ming@campus.edu"));

        assertThatThrownBy(() -> service.register(command("2023001218", "小红", "ming@campus.edu")))
                .isInstanceOf(ConflictException.class)
                .extracting(ex -> ((ConflictException) ex).code()).isEqualTo("ID-2003");
    }

    @Test
    @DisplayName("弱密码：未达字母+数字复杂度，抛出 ID-1004 业务规则异常")
    void rejectsWeakPassword() {
        RegisterUserCommand weak = new RegisterUserCommand("2023001219", "小刚", "gang@campus.edu",
                "onlyletters", "计算机工程学院", "计科2411");

        assertThatThrownBy(() -> service.register(weak))
                .isInstanceOf(BusinessRuleException.class)
                .extracting(ex -> ((BusinessRuleException) ex).code()).isEqualTo("ID-1004");
    }

    static final class InMemoryUsers implements UserRepository {
        private final Map<Long, User> store = new HashMap<>();
        private final AtomicLong sequence = new AtomicLong();

        @Override
        public Optional<User> findById(long id) {
            return Optional.ofNullable(store.get(id));
        }

        @Override
        public Optional<User> findByUsername(String username) {
            return store.values().stream().filter(u -> u.username().equals(username)).findFirst();
        }

        @Override
        public Optional<User> findByDisplayName(String displayName) {
            return store.values().stream().filter(u -> u.displayName().equals(displayName)).findFirst();
        }

        @Override
        public boolean existsByUsername(String username) {
            return store.values().stream().anyMatch(u -> u.username().equals(username));
        }

        @Override
        public boolean existsByDisplayName(String displayName) {
            return store.values().stream().anyMatch(u -> u.displayName().equals(displayName));
        }

        @Override
        public boolean existsByEmail(String email) {
            return store.values().stream().anyMatch(u -> u.email().equals(email));
        }

        @Override
        public List<User> findAllById(Collection<Long> ids) {
            return store.values().stream().filter(u -> ids.contains(u.id())).toList();
        }

        @Override
        public List<User> findByKeyword(String keyword, int limit) {
            return store.values().stream()
                    .filter(u -> u.displayName().contains(keyword) || u.username().contains(keyword))
                    .limit(limit)
                    .toList();
        }

        @Override
        public PageResult<User> findByVerified(boolean verified, PageRequest page) {
            return PageResult.empty(page.page(), page.size());
        }

        @Override
        public User save(User user) {
            if (user.id() == null) {
                user.assignId(sequence.incrementAndGet());
            }
            store.put(user.id(), user);
            return user;
        }
    }

    static final class StubHasher implements PasswordHasher {
        @Override
        public String hash(String raw) {
            return "hash:" + raw;
        }

        @Override
        public boolean matches(String raw, String hash) {
            return ("hash:" + raw).equals(hash);
        }
    }

    static final class RecordingEvents implements IntegrationEventPublisher {
        private final List<IntegrationEvent> published = new ArrayList<>();

        @Override
        public void publish(IntegrationEvent event) {
            published.add(event);
        }

        @SuppressWarnings("unchecked")
        <T extends IntegrationEvent> List<T> ofType(Class<T> type) {
            return published.stream().filter(type::isInstance).map(type::cast).toList();
        }
    }

    static final class RecordingAudit implements AuditTrail {
        private final List<String> actions = new ArrayList<>();

        @Override
        public void record(String action, Long actorId, String targetType, String targetId, String detail) {
            actions.add(action);
        }
    }
}
