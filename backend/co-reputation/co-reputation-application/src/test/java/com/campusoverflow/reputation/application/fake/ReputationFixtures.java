package com.campusoverflow.reputation.application.fake;

import com.campusoverflow.reputation.domain.BadgeAward;
import com.campusoverflow.reputation.domain.BadgeRepository;
import com.campusoverflow.reputation.domain.BadgeType;
import com.campusoverflow.reputation.domain.Bounty;
import com.campusoverflow.reputation.domain.BountyRepository;
import com.campusoverflow.reputation.domain.LedgerEntry;
import com.campusoverflow.reputation.domain.LedgerRepository;
import com.campusoverflow.reputation.domain.ReputationAccount;
import com.campusoverflow.reputation.domain.ReputationAccountRepository;
import com.campusoverflow.reputation.domain.ReputationReason;
import com.campusoverflow.shared.audit.AuditTrail;
import com.campusoverflow.shared.event.IntegrationEvent;
import com.campusoverflow.shared.event.IntegrationEventPublisher;
import com.campusoverflow.shared.page.PageRequest;
import com.campusoverflow.shared.page.PageResult;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;

/** Reputation 上下文应用层测试替身：内存仓储 + 事件/审计记录，不依赖 Spring 与数据库。 */
public final class ReputationFixtures {

    private ReputationFixtures() {
    }

    public static class InMemoryAccounts implements ReputationAccountRepository {
        public final Map<Long, ReputationAccount> store = new HashMap<>();

        @Override
        public Optional<ReputationAccount> findByUserId(long userId) {
            return Optional.ofNullable(store.get(userId));
        }

        @Override
        public List<ReputationAccount> findAllByUserId(Collection<Long> userIds) {
            return store.values().stream().filter(a -> userIds.contains(a.userId())).toList();
        }

        @Override
        public List<ReputationAccount> topByReputation(int limit) {
            return store.values().stream()
                    .sorted(Comparator.comparingInt(ReputationAccount::reputation).reversed())
                    .limit(limit).toList();
        }

        @Override
        public List<ReputationAccount> findAll() {
            return List.copyOf(store.values());
        }

        @Override
        public ReputationAccount save(ReputationAccount account) {
            store.put(account.userId(), account);
            return account;
        }
    }

    public static class InMemoryLedger implements LedgerRepository {
        public final List<LedgerEntry> entries = new ArrayList<>();
        private final Set<String> keys = new HashSet<>();

        private static String key(String eventId, long userId, ReputationReason reason) {
            return eventId + ":" + userId + ":" + reason;
        }

        @Override
        public boolean exists(String eventId, long userId, ReputationReason reason) {
            return keys.contains(key(eventId, userId, reason));
        }

        @Override
        public void append(LedgerEntry entry) {
            entries.add(entry);
            keys.add(key(entry.eventId(), entry.userId(), entry.reason()));
        }

        @Override
        public PageResult<LedgerEntry> findByUser(long userId, PageRequest page) {
            return PageResult.empty(page.page(), page.size());
        }

        @Override
        public long countByUserAndReason(long userId, ReputationReason reason) {
            return entries.stream().filter(e -> e.userId() == userId && e.reason() == reason).count();
        }

        @Override
        public int sumPositiveVoteDeltaSince(long userId, Instant since) {
            return 0;
        }

        @Override
        public Map<Long, Long> sumByUser() {
            Map<Long, Long> sums = new HashMap<>();
            entries.forEach(e -> sums.merge(e.userId(), (long) e.delta(), Long::sum));
            return sums;
        }
    }

    public static class InMemoryBadges implements BadgeRepository {
        private final Map<Long, Set<BadgeType>> owned = new HashMap<>();
        public final List<BadgeAward> awards = new ArrayList<>();

        @Override
        public boolean has(long userId, BadgeType type) {
            return owned.getOrDefault(userId, Set.of()).contains(type);
        }

        @Override
        public void award(BadgeAward award) {
            owned.computeIfAbsent(award.userId(), k -> new HashSet<>()).add(award.type());
            awards.add(award);
        }

        @Override
        public List<BadgeAward> findByUser(long userId) {
            return awards.stream().filter(a -> a.userId() == userId).toList();
        }
    }

    public static class InMemoryBounties implements BountyRepository {
        public final Map<Long, Bounty> store = new HashMap<>();
        private final AtomicLong sequence = new AtomicLong();

        @Override
        public Optional<Bounty> findOpenByQuestion(long questionId) {
            return store.values().stream()
                    .filter(b -> b.questionId() == questionId && b.status() == com.campusoverflow.reputation.domain.BountyStatus.OPEN)
                    .findFirst();
        }

        @Override
        public Optional<Bounty> findLatestByQuestion(long questionId) {
            return store.values().stream().filter(b -> b.questionId() == questionId).reduce((a, b) -> b);
        }

        @Override
        public List<Bounty> findDue(Instant now, int limit) {
            return store.values().stream().filter(b -> b.isDue(now)).limit(limit).toList();
        }

        @Override
        public Bounty save(Bounty bounty) {
            if (bounty.id() == null) {
                bounty.assignId(sequence.incrementAndGet());
            }
            store.put(bounty.id(), bounty);
            return bounty;
        }
    }

    public static class RecordingEvents implements IntegrationEventPublisher {
        public final List<IntegrationEvent> published = new ArrayList<>();

        @Override
        public void publish(IntegrationEvent event) {
            published.add(event);
        }

        @SuppressWarnings("unchecked")
        public <T extends IntegrationEvent> List<T> ofType(Class<T> type) {
            return published.stream().filter(type::isInstance).map(type::cast).toList();
        }
    }

    public static class RecordingAudit implements AuditTrail {
        public final List<String> actions = new ArrayList<>();

        @Override
        public void record(String action, Long actorId, String targetType, String targetId, String detail) {
            actions.add(action);
        }
    }
}
