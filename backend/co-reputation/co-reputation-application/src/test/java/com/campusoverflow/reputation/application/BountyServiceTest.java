package com.campusoverflow.reputation.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.campusoverflow.identity.api.IdentityApi;
import com.campusoverflow.identity.api.UserSummary;
import com.campusoverflow.qa.api.QaQueryApi;
import com.campusoverflow.qa.api.QuestionRef;
import com.campusoverflow.reputation.api.event.BountyAwardedEvent;
import com.campusoverflow.reputation.api.event.BountyClosedEvent;
import com.campusoverflow.reputation.api.event.BountyOpenedEvent;
import com.campusoverflow.reputation.application.fake.ReputationFixtures.InMemoryAccounts;
import com.campusoverflow.reputation.application.fake.ReputationFixtures.InMemoryBadges;
import com.campusoverflow.reputation.application.fake.ReputationFixtures.InMemoryBounties;
import com.campusoverflow.reputation.application.fake.ReputationFixtures.InMemoryLedger;
import com.campusoverflow.reputation.application.fake.ReputationFixtures.RecordingAudit;
import com.campusoverflow.reputation.application.fake.ReputationFixtures.RecordingEvents;
import com.campusoverflow.reputation.domain.Bounty;
import com.campusoverflow.reputation.domain.BountyStatus;
import com.campusoverflow.reputation.domain.ReputationAccount;
import com.campusoverflow.reputation.domain.ReputationReason;
import com.campusoverflow.shared.domain.ConflictException;
import com.campusoverflow.shared.domain.ForbiddenException;
import com.campusoverflow.shared.security.Actor;
import com.campusoverflow.shared.security.Role;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** 悬赏用例测试：积分冻结、结算给获胜者、到期退款、重复悬赏与权限边界。 */
class BountyServiceTest {

    private static final Instant NOW = Instant.parse("2026-10-08T06:00:00Z");
    private final Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);

    private final InMemoryAccounts accounts = new InMemoryAccounts();
    private final InMemoryLedger ledger = new InMemoryLedger();
    private final InMemoryBadges badges = new InMemoryBadges();
    private final InMemoryBounties bounties = new InMemoryBounties();
    private final RecordingEvents events = new RecordingEvents();
    private final RecordingAudit audit = new RecordingAudit();

    private final Actor teacher = new Actor(9, "王老师", Role.TEACHER);
    private final Actor student = new Actor(2, "小红", Role.STUDENT);

    private BountyService service;

    @BeforeEach
    void setUp() {
        BadgeService badgeService = new BadgeService(badges, events, clock);
        ReputationLedgerService ledgerService =
                new ReputationLedgerService(accounts, ledger, badgeService, events, clock);

        QaQueryApi qa = questionId -> Optional.of(
                new QuestionRef(questionId, 2, 100L, "红黑树为什么要旋转？", null, false));
        IdentityApi identity = new IdentityApi() {
            @Override
            public Optional<UserSummary> findUser(long userId) {
                return Optional.empty();
            }

            @Override
            public Map<Long, UserSummary> findUsers(Collection<Long> userIds) {
                return Map.of();
            }

            @Override
            public Optional<UserSummary> findByDisplayName(String displayName) {
                return Optional.empty();
            }

            @Override
            public Optional<com.campusoverflow.identity.api.CourseSummary> findCourse(long courseId) {
                return Optional.empty();
            }

            @Override
            public boolean canManageCourse(long userId, Long courseId) {
                return userId == 9;
            }
        };

        service = new BountyService(bounties, accounts, ledgerService, qa, identity, events, audit, clock);
        accounts.save(ReputationAccount.open(9L, 100));
    }

    @Test
    @DisplayName("发起悬赏：冻结可用积分并发布悬赏开启事件")
    void openBountyFreezesPointsAndPublishesEvent() {
        long bountyId = service.open(teacher, 1L, 30, 7);

        ReputationAccount sponsor = accounts.store.get(9L);
        assertThat(sponsor.availablePoints()).isEqualTo(70);
        assertThat(sponsor.frozenPoints()).isEqualTo(30);
        List<BountyOpenedEvent> opened = events.ofType(BountyOpenedEvent.class);
        assertThat(opened).hasSize(1);
        assertThat(opened.get(0).bountyId()).isEqualTo(bountyId);
        assertThat(opened.get(0).points()).isEqualTo(30);
        assertThat(audit.actions).contains("BOUNTY_OPENED");
    }

    @Test
    @DisplayName("结算：冻结积分转出给获胜者，并记录悬赏发放流水")
    void settleOnAcceptAwardsWinner() {
        service.open(teacher, 1L, 30, 7);

        service.settleOnAccept(1L, 5L, student.userId(), "evt-acc-1");

        Bounty bounty = bounties.findLatestByQuestion(1L).orElseThrow();
        assertThat(bounty.status()).isEqualTo(BountyStatus.AWARDED);
        assertThat(bounty.winnerId()).isEqualTo(student.userId());
        ReputationAccount sponsor = accounts.store.get(9L);
        assertThat(sponsor.frozenPoints()).isZero();
        ReputationAccount winner = accounts.store.get(student.userId());
        assertThat(winner.reputation()).isEqualTo(30);
        assertThat(ledger.entries).anyMatch(e -> e.reason() == ReputationReason.BOUNTY_AWARDED && e.delta() == 30);
        assertThat(events.ofType(BountyAwardedEvent.class)).hasSize(1);
    }

    @Test
    @DisplayName("问题没有进行中的悬赏：结算为无操作")
    void settleWithoutBountyIsNoOp() {
        service.settleOnAccept(1L, 5L, student.userId(), "evt-acc-2");

        assertThat(ledger.entries).isEmpty();
        assertThat(events.ofType(BountyAwardedEvent.class)).isEmpty();
    }

    @Test
    @DisplayName("到期未采纳：关闭悬赏并把冻结积分退回可用")
    void expireDueRefundsFrozenPoints() {
        Bounty expired = Bounty.reconstitute(1L, 1L, 9L, 30, BountyStatus.OPEN, NOW,
                NOW.minus(Duration.ofDays(1)), null, null, null);
        bounties.save(expired);
        accounts.save(ReputationAccount.reconstitute(9L, 0, 70, 30, 0));

        int closed = service.expireDue();

        assertThat(closed).isEqualTo(1);
        ReputationAccount sponsor = accounts.store.get(9L);
        assertThat(sponsor.availablePoints()).isEqualTo(100);
        assertThat(sponsor.frozenPoints()).isZero();
        assertThat(events.ofType(BountyClosedEvent.class)).hasSize(1);
    }

    @Test
    @DisplayName("同一问题已有进行中悬赏：再次发起抛出 REP-2003")
    void duplicateOpenBountyRejected() {
        service.open(teacher, 1L, 30, 7);

        assertThatThrownBy(() -> service.open(teacher, 1L, 20, 5))
                .isInstanceOf(ConflictException.class)
                .extracting(ex -> ((ConflictException) ex).code()).isEqualTo("REP-2003");
    }

    @Test
    @DisplayName("非课程管理者发起悬赏：抛出 REP-3001 禁止")
    void nonManagerRejected() {
        assertThatThrownBy(() -> service.open(student, 1L, 30, 7))
                .isInstanceOf(ForbiddenException.class)
                .extracting(ex -> ((ForbiddenException) ex).code()).isEqualTo("REP-3001");
    }
}
