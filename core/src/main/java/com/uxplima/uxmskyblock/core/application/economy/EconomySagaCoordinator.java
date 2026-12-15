package com.uxplima.uxmskyblock.core.application.economy;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import com.uxplima.uxmskyblock.core.application.bank.IslandBankService;
import com.uxplima.uxmskyblock.core.domain.bank.BankTransactionOutcome;
import com.uxplima.uxmskyblock.core.domain.economy.EconomySagaRecord;
import com.uxplima.uxmskyblock.core.domain.economy.SagaId;
import com.uxplima.uxmskyblock.core.domain.economy.SagaState;
import com.uxplima.uxmskyblock.core.domain.economy.SagaType;
import com.uxplima.uxmskyblock.core.domain.identity.IslandId;
import com.uxplima.uxmskyblock.core.domain.identity.PlayerUuid;
import com.uxplima.uxmskyblock.core.domain.identity.ProfileId;
import com.uxplima.uxmskyblock.core.domain.session.ServerNodeId;

public final class EconomySagaCoordinator {

    private static final java.util.logging.Logger LOGGER =
            java.util.logging.Logger.getLogger(EconomySagaCoordinator.class.getName());

    private final EconomySagaPort sagaPort;
    private final WalletDirectory wallets;
    private final IslandBankService bankService;
    private final Duration sagaTimeout;

    public EconomySagaCoordinator(
            EconomySagaPort sagaPort,
            ExternalWalletPort walletPort,
            IslandBankService bankService,
            Duration sagaTimeout) {
        this(sagaPort, WalletDirectory.only(walletPort), bankService, sagaTimeout);
    }

    public EconomySagaCoordinator(
            EconomySagaPort sagaPort, WalletDirectory wallets, IslandBankService bankService, Duration sagaTimeout) {
        this.sagaPort = Objects.requireNonNull(sagaPort, "sagaPort");
        this.wallets = Objects.requireNonNull(wallets, "wallets");
        this.bankService = Objects.requireNonNull(bankService, "bankService");
        this.sagaTimeout = Objects.requireNonNull(sagaTimeout, "sagaTimeout");
    }

    public BankTransactionOutcome executeDeposit(
            SagaId sagaId,
            PlayerUuid playerUuid,
            ProfileId profileId,
            IslandId islandId,
            long amountMinorUnits,
            String currency,
            ServerNodeId nodeId,
            Instant now) {
        if (amountMinorUnits <= 0) {
            return new BankTransactionOutcome.AuthorityRejected(
                    BankTransactionOutcome.AuthorityRejected.Kind.INVALID_AMOUNT, "Deposit amount must be positive.");
        }

        Optional<ExternalWalletPort> found = wallets.walletFor(currency);
        if (found.isEmpty()) {
            return noWallet(currency);
        }
        ExternalWalletPort walletPort = found.get();
        Instant expiresAt = now.plus(sagaTimeout);
        EconomySagaRecord saga = EconomySagaRecord.start(
                sagaId, playerUuid, profileId, islandId, SagaType.DEPOSIT, amountMinorUnits, currency, expiresAt, now);

        sagaPort.createSaga(saga);

        if (!walletPort.withdraw(playerUuid, amountMinorUnits)) {
            sagaPort.updateState(sagaId, SagaState.FAILED, now);
            return new BankTransactionOutcome.AuthorityRejected(
                    BankTransactionOutcome.AuthorityRejected.Kind.WALLET_REFUSED,
                    "Failed to withdraw funds from your wallet.");
        }
        sagaPort.updateState(sagaId, SagaState.WALLET_DEBITED, now);

        BankTransactionOutcome outcome;
        try {
            outcome = bankService.moveOnce(
                    profileId, playerUuid, currency, amountMinorUnits, "Player deposit", nodeId, forwardKey(sagaId));
        } catch (RuntimeException unanswered) {
            return unknown(sagaId, unanswered);
        }
        if (outcome instanceof BankTransactionOutcome.Success) {
            sagaPort.updateState(sagaId, SagaState.COMMITTED, now);
            return outcome;
        }

        sagaPort.updateState(sagaId, SagaState.REFUNDING_WALLET, now);
        boolean refunded = walletPort.deposit(playerUuid, amountMinorUnits);
        if (refunded) {
            sagaPort.updateState(sagaId, SagaState.ROLLED_BACK, now);
        } else {
            sagaPort.updateState(sagaId, SagaState.FAILED, now);
        }
        return outcome;
    }

    public BankTransactionOutcome executeWithdraw(
            SagaId sagaId,
            PlayerUuid playerUuid,
            ProfileId profileId,
            IslandId islandId,
            long amountMinorUnits,
            String currency,
            ServerNodeId nodeId,
            Instant now) {
        if (amountMinorUnits <= 0) {
            return new BankTransactionOutcome.AuthorityRejected(
                    BankTransactionOutcome.AuthorityRejected.Kind.INVALID_AMOUNT, "Withdraw amount must be positive.");
        }

        Optional<ExternalWalletPort> found = wallets.walletFor(currency);
        if (found.isEmpty()) {
            return noWallet(currency);
        }
        ExternalWalletPort walletPort = found.get();
        Instant expiresAt = now.plus(sagaTimeout);
        EconomySagaRecord saga = EconomySagaRecord.start(
                sagaId, playerUuid, profileId, islandId, SagaType.WITHDRAW, amountMinorUnits, currency, expiresAt, now);

        sagaPort.createSaga(saga);

        BankTransactionOutcome outcome;
        try {
            outcome = bankService.moveOnce(
                    profileId,
                    playerUuid,
                    currency,
                    -amountMinorUnits,
                    "Player withdrawal",
                    nodeId,
                    forwardKey(sagaId));
        } catch (RuntimeException unanswered) {
            return unknown(sagaId, unanswered);
        }
        if (!(outcome instanceof BankTransactionOutcome.Success)) {
            sagaPort.updateState(sagaId, SagaState.FAILED, now);
            return outcome;
        }

        sagaPort.updateState(sagaId, SagaState.CREDITING_WALLET, now);
        boolean deposited = walletPort.deposit(playerUuid, amountMinorUnits);
        if (deposited) {
            sagaPort.updateState(sagaId, SagaState.COMMITTED, now);
            return outcome;
        }

        sagaPort.updateState(sagaId, SagaState.COMPENSATING, now);
        BankTransactionOutcome refundOutcome = bankService.moveOnce(
                profileId, playerUuid, currency, amountMinorUnits, "Withdrawal refund", nodeId, refundKey(sagaId));
        if (IslandBankService.landed(refundOutcome)) {
            sagaPort.updateState(sagaId, SagaState.ROLLED_BACK, now);
        } else {
            sagaPort.updateState(sagaId, SagaState.FAILED, now);
        }
        return new BankTransactionOutcome.AuthorityRejected(
                BankTransactionOutcome.AuthorityRejected.Kind.WALLET_REFUSED,
                "Failed to deposit funds into your personal wallet. Bank funds refunded.");
    }

    public int recoverIncompleteSagas(Instant now, ServerNodeId nodeId) {
        List<EconomySagaRecord> incomplete = sagaPort.findIncompleteSagas(now);
        int recovered = 0;
        for (EconomySagaRecord saga : incomplete) {
            switch (saga.state()) {
                case REFUNDING_WALLET -> {
                    LOGGER.warning(() -> "Economy saga " + saga.sagaId() + " was giving " + saga.amountMinorUnits()
                            + " back to the wallet of " + saga.playerUuid() + " when the server stopped. The"
                            + " wallet cannot say whether it was paid, so it is not paid again. Check it by hand.");
                    sagaPort.updateState(saga.sagaId(), SagaState.FAILED, now);
                    recovered++;
                }
                case COMPENSATING -> {
                    if (saga.sagaType() == SagaType.DEPOSIT) {
                        sagaPort.updateState(saga.sagaId(), SagaState.REFUNDING_WALLET, now);
                        boolean refunded = repay(saga);
                        sagaPort.updateState(saga.sagaId(), refunded ? SagaState.ROLLED_BACK : SagaState.FAILED, now);
                    } else {
                        BankTransactionOutcome refund = bankService.moveOnce(
                                saga.profileId(),
                                saga.playerUuid(),
                                saga.currency(),
                                saga.amountMinorUnits(),
                                "Withdrawal refund",
                                nodeId,
                                refundKey(saga.sagaId()));
                        sagaPort.updateState(
                                saga.sagaId(),
                                IslandBankService.landed(refund) ? SagaState.ROLLED_BACK : SagaState.FAILED,
                                now);
                    }
                    recovered++;
                }
                case WALLET_DEBITED -> {
                    finishDeposit(saga, nodeId, now);
                    recovered++;
                }
                case CREDITING_WALLET -> {
                    LOGGER.warning(() -> "Economy saga " + saga.sagaId() + " was paying " + saga.amountMinorUnits()
                            + " into the wallet of " + saga.playerUuid() + " when the server stopped. The wallet"
                            + " cannot say whether it was paid, so nothing is moved again. Check it by hand.");
                    sagaPort.updateState(saga.sagaId(), SagaState.FAILED, now);
                    recovered++;
                }
                case STARTED -> {
                    if (saga.sagaType() == SagaType.WITHDRAW) {
                        undoWithdrawal(saga, nodeId, now);
                    } else {
                        LOGGER.warning(() -> "Economy saga " + saga.sagaId() + " was taking " + saga.amountMinorUnits()
                                + " from the wallet of " + saga.playerUuid() + " when the server stopped. Check it"
                                + " by hand.");
                        sagaPort.updateState(saga.sagaId(), SagaState.FAILED, now);
                    }
                    recovered++;
                }
                default -> {}
            }
        }
        return recovered;
    }

    private void finishDeposit(EconomySagaRecord saga, ServerNodeId nodeId, Instant now) {
        BankTransactionOutcome deposit = bankService.moveOnce(
                saga.profileId(),
                saga.playerUuid(),
                saga.currency(),
                saga.amountMinorUnits(),
                "Player deposit",
                nodeId,
                forwardKey(saga.sagaId()));
        if (IslandBankService.landed(deposit)) {
            sagaPort.updateState(saga.sagaId(), SagaState.COMMITTED, now);
            return;
        }
        sagaPort.updateState(saga.sagaId(), SagaState.REFUNDING_WALLET, now);
        boolean refunded = repay(saga);
        sagaPort.updateState(saga.sagaId(), refunded ? SagaState.ROLLED_BACK : SagaState.FAILED, now);
    }

    private boolean repay(EconomySagaRecord saga) {
        Optional<ExternalWalletPort> wallet = wallets.walletFor(saga.currency());
        if (wallet.isEmpty()) {
            LOGGER.warning(() -> "Economy saga " + saga.sagaId() + " owes " + saga.amountMinorUnits() + " "
                    + saga.currency() + " back to " + saga.playerUuid() + ", and this server has no wallet for that"
                    + " currency. Check it by hand.");
            return false;
        }
        return wallet.get().deposit(saga.playerUuid(), saga.amountMinorUnits());
    }

    private static BankTransactionOutcome noWallet(String currency) {
        return new BankTransactionOutcome.AuthorityRejected(
                BankTransactionOutcome.AuthorityRejected.Kind.WALLET_REFUSED,
                "This server has no wallet for " + currency + ".");
    }

    private void undoWithdrawal(EconomySagaRecord saga, ServerNodeId nodeId, Instant now) {
        BankTransactionOutcome taken = bankService.moveOnce(
                saga.profileId(),
                saga.playerUuid(),
                saga.currency(),
                -saga.amountMinorUnits(),
                "Player withdrawal",
                nodeId,
                forwardKey(saga.sagaId()));
        if (!IslandBankService.landed(taken)) {
            sagaPort.updateState(saga.sagaId(), SagaState.FAILED, now);
            return;
        }
        BankTransactionOutcome refund = bankService.moveOnce(
                saga.profileId(),
                saga.playerUuid(),
                saga.currency(),
                saga.amountMinorUnits(),
                "Withdrawal refund",
                nodeId,
                refundKey(saga.sagaId()));
        sagaPort.updateState(
                saga.sagaId(), IslandBankService.landed(refund) ? SagaState.ROLLED_BACK : SagaState.FAILED, now);
    }

    public Duration sagaTimeout() {
        return sagaTimeout;
    }

    private static BankTransactionOutcome unknown(SagaId sagaId, RuntimeException unanswered) {
        LOGGER.log(
                java.util.logging.Level.WARNING,
                "The bank did not say whether economy saga " + sagaId + " moved its money. Recovery settles it"
                        + " from the saga journal.",
                unanswered);
        return new BankTransactionOutcome.AuthorityRejected(
                BankTransactionOutcome.AuthorityRejected.Kind.OUTCOME_UNKNOWN,
                "The bank did not say whether saga " + sagaId + " landed; it is settled from the journal.");
    }

    static String forwardKey(SagaId sagaId) {
        return "saga:" + sagaId.value();
    }

    static String refundKey(SagaId sagaId) {
        return "saga-refund:" + sagaId.value();
    }
}
