package com.campusoverflow.reputation.application;

import static org.assertj.core.api.Assertions.assertThat;

import com.campusoverflow.reputation.api.event.ReputationChangedEvent;
import com.campusoverflow.reputation.application.fake.ReputationFixtures.InMemoryAccounts;
import com.campusoverflow.reputation.application.fake.ReputationFixtures.InMemoryBadges;
import com.campusoverflow.reputation.application.fake.ReputationFixtures.InMemoryLedger;
import com.campusoverflow.reputation.application.fake.ReputationFixtures.RecordingEvents;
import com.campusoverflow.reputation.domain.BadgeType;
import com.campusoverflow.reputation.domain.ReputationReason;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** 记账核心测试：幂等去重、余额变更、流水追加、事件发布与阈值徽章授予。 */
class ReputationLedgerServiceTest {

    private static final Instant NOW = Instant.parse("2026-10-08T06:00:00Z");
    private final Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);

    private final InMemoryAccounts accounts = new InMemoryAccounts();
    private final InMemoryLedger ledger = new InMemoryLedger();
    private final InMemoryBadges badges = new InMemoryBadges();
    private final RecordingEvents events = new RecordingEvents();

    private ReputationLedgerService service;

    @BeforeEach
    void setUp() {
        BadgeService badgeService = new BadgeService(badges, events, clock);
        service = new ReputationLedgerService(accounts, ledger, badgeService, events, clock);
    }

    @Test
    @DisplayName("首次记账：变更余额、追加流水并发布 ReputationChanged")
    void recordAppliesDeltaAndPublishesEvent() {
        boolean applied = service.record(7L, "evt-1", ReputationReason.ANSWER_ACCEPTED, 10, "ANSWER", 1001L);

        assertThat(applied).isTrue();
        assertThat(accounts.store.get(7L).reputation()).isEqualTo(10);
        assertThat(ledger.entries).hasSize(1);
        List<ReputationChangedEvent> changed = events.ofType(ReputationChangedEvent.class);
        assertThat(changed).hasSize(1);
        assertThat(changed.get(0).delta()).isEqualTo(10);
        assertThat(changed.get(0).reputation()).isEqualTo(10);
    }

    @Test
    @DisplayName("同一事件重复投递：幂等忽略，不重复记账")
    void duplicateEventIsIgnored() {
        service.record(7L, "evt-dup", ReputationReason.ANSWER_VOTE, 2, "ANSWER", 1002L);
        boolean second = service.record(7L, "evt-dup", ReputationReason.ANSWER_VOTE, 2, "ANSWER", 1002L);

        assertThat(second).isFalse();
        assertThat(ledger.entries).hasSize(1);
        assertThat(events.ofType(ReputationChangedEvent.class)).hasSize(1);
        assertThat(accounts.store.get(7L).reputation()).isEqualTo(2);
    }

    @Test
    @DisplayName("增量为 0：直接忽略，不产生流水")
    void zeroDeltaIsIgnored() {
        boolean applied = service.record(7L, "evt-zero", ReputationReason.QUESTION_VOTE, 0, "QUESTION", 1003L);

        assertThat(applied).isFalse();
        assertThat(ledger.entries).isEmpty();
    }

    @Test
    @DisplayName("账户不存在时自动开立再记账")
    void missingAccountIsAutoOpened() {
        boolean applied = service.record(9L, "evt-new", ReputationReason.ANSWER_VOTE, 5, "ANSWER", 1004L);

        assertThat(applied).isTrue();
        assertThat(accounts.store).containsKey(9L);
        assertThat(accounts.store.get(9L).reputation()).isEqualTo(5);
    }

    @Test
    @DisplayName("声誉达到 100：授予小有名气徽章")
    void badgeGrantedAtReputationThreshold() {
        service.record(7L, "evt-a", ReputationReason.ANSWER_ACCEPTED, 50, "ANSWER", 1005L);
        service.record(7L, "evt-b", ReputationReason.ANSWER_ACCEPTED, 50, "ANSWER", 1006L);

        assertThat(badges.has(7L, BadgeType.REPUTATION_100)).isTrue();
    }
}
