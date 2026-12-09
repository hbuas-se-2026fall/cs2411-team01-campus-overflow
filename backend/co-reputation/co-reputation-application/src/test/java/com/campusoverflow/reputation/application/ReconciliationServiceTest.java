package com.campusoverflow.reputation.application;

import static org.assertj.core.api.Assertions.assertThat;

import com.campusoverflow.reputation.application.fake.ReputationFixtures.InMemoryAccounts;
import com.campusoverflow.reputation.application.fake.ReputationFixtures.InMemoryLedger;
import com.campusoverflow.reputation.domain.LedgerEntry;
import com.campusoverflow.reputation.domain.ReputationAccount;
import com.campusoverflow.reputation.domain.ReputationReason;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** 对账测试：账户余额等于流水和时无偏差，否则列出偏差账户与两侧数值。 */
class ReconciliationServiceTest {

    private static final Instant NOW = Instant.parse("2026-10-08T06:00:00Z");

    @Test
    @DisplayName("余额与流水和一致：无偏差")
    void balancedAccountHasNoMismatch() {
        InMemoryAccounts accounts = new InMemoryAccounts();
        InMemoryLedger ledger = new InMemoryLedger();
        accounts.save(ReputationAccount.reconstitute(7L, 10, 10, 0, 0));
        ledger.append(LedgerEntry.of(7L, "evt-1", ReputationReason.ANSWER_ACCEPTED, 6, "ANSWER", 1L, NOW));
        ledger.append(LedgerEntry.of(7L, "evt-2", ReputationReason.ANSWER_VOTE, 4, "ANSWER", 2L, NOW));

        List<ReconciliationService.Mismatch> mismatches = new ReconciliationService(accounts, ledger).reconcile();

        assertThat(mismatches).isEmpty();
    }

    @Test
    @DisplayName("余额与流水和不一致：记录偏差及两侧数值")
    void mismatchIsReportedWithBothSides() {
        InMemoryAccounts accounts = new InMemoryAccounts();
        InMemoryLedger ledger = new InMemoryLedger();
        accounts.save(ReputationAccount.reconstitute(7L, 10, 10, 0, 0));
        ledger.append(LedgerEntry.of(7L, "evt-1", ReputationReason.ANSWER_VOTE, 7, "ANSWER", 3L, NOW));

        List<ReconciliationService.Mismatch> mismatches = new ReconciliationService(accounts, ledger).reconcile();

        assertThat(mismatches).hasSize(1);
        ReconciliationService.Mismatch mismatch = mismatches.get(0);
        assertThat(mismatch.userId()).isEqualTo(7L);
        assertThat(mismatch.accountReputation()).isEqualTo(10);
        assertThat(mismatch.ledgerSum()).isEqualTo(7);
    }
}
