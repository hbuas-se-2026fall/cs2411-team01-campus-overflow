package com.campusoverflow.reputation.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** 记录与枚举的访问器/语义覆盖：流水、徽章授予、声誉原因分类。 */
class ReputationDomainStructuresTest {

    private static final Instant NOW = Instant.parse("2026-10-08T06:00:00Z");

    @Test
    @DisplayName("流水记录携带用户、事件、原因、增量与引用对象")
    void ledgerEntryCarriesAllFields() {
        LedgerEntry entry = LedgerEntry.of(7L, "evt-1", ReputationReason.ANSWER_VOTE, 3, "ANSWER", 101L, NOW);

        assertThat(entry.userId()).isEqualTo(7L);
        assertThat(entry.eventId()).isEqualTo("evt-1");
        assertThat(entry.reason()).isEqualTo(ReputationReason.ANSWER_VOTE);
        assertThat(entry.delta()).isEqualTo(3);
        assertThat(entry.refType()).isEqualTo("ANSWER");
        assertThat(entry.refId()).isEqualTo(101L);
        assertThat(entry.createdAt()).isEqualTo(NOW);
    }

    @Test
    @DisplayName("徽章授予记录携带用户、类型与授予时间")
    void badgeAwardCarriesFields() {
        BadgeAward award = new BadgeAward(7L, BadgeType.FIRST_ACCEPTED, NOW);

        assertThat(award.userId()).isEqualTo(7L);
        assertThat(award.type()).isEqualTo(BadgeType.FIRST_ACCEPTED);
        assertThat(award.awardedAt()).isEqualTo(NOW);
    }

    @Test
    @DisplayName("声誉原因区分投票类与非投票类，并提供中文标签")
    void reasonClassifiesVoteAndProvidesLabel() {
        assertThat(ReputationReason.QUESTION_VOTE.isVote()).isTrue();
        assertThat(ReputationReason.ANSWER_VOTE.isVote()).isTrue();
        assertThat(ReputationReason.ANSWER_ACCEPTED.isVote()).isFalse();
        assertThat(ReputationReason.BOUNTY_AWARDED.isVote()).isFalse();
        assertThat(ReputationReason.ANSWER_ACCEPTED.label()).isNotBlank();
    }
}
