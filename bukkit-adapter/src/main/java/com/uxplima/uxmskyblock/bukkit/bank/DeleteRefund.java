package com.uxplima.uxmskyblock.bukkit.bank;

import java.nio.charset.StandardCharsets;
import java.util.Objects;
import java.util.UUID;
import java.util.function.BiPredicate;
import java.util.function.DoubleSupplier;
import java.util.logging.Logger;

import com.uxplima.uxmskyblock.core.application.bank.IslandBankPort;
import com.uxplima.uxmskyblock.core.application.bank.IslandBankService;
import com.uxplima.uxmskyblock.core.application.recycle.IslandRecycleService;
import com.uxplima.uxmskyblock.core.domain.bank.BankTransactionOutcome;
import com.uxplima.uxmskyblock.core.domain.bank.IslandBank;
import com.uxplima.uxmskyblock.core.domain.identity.PlayerUuid;
import com.uxplima.uxmskyblock.core.domain.island.Island;
import com.uxplima.uxmskyblock.core.domain.session.ServerNodeId;

public final class DeleteRefund implements IslandRecycleService.BeforeDelete {

    private static final Logger LOGGER = Logger.getLogger(DeleteRefund.class.getName());

    private final IslandBankPort banks;
    private final IslandBankService bank;
    private final DoubleSupplier share;
    private final BiPredicate<PlayerUuid, Long> wallet;
    private final ServerNodeId node;

    public DeleteRefund(
            IslandBankPort banks,
            IslandBankService bank,
            DoubleSupplier share,
            BiPredicate<PlayerUuid, Long> wallet,
            ServerNodeId node) {
        this.banks = Objects.requireNonNull(banks, "banks must not be null");
        this.bank = Objects.requireNonNull(bank, "bank must not be null");
        this.share = Objects.requireNonNull(share, "share must not be null");
        this.wallet = Objects.requireNonNull(wallet, "wallet must not be null");
        this.node = Objects.requireNonNull(node, "node must not be null");
    }

    @Override
    public void run(Island island, boolean byItsOwner) {
        if (!byItsOwner) {
            return;
        }
        double part = Math.max(0.0, Math.min(1.0, share.getAsDouble()));
        long held = banks.findBankByIslandId(island.id())
                .map(IslandBank::primaryBalanceMinorUnits)
                .orElse(0L);
        long amount = (long) Math.floor(held * part);
        if (amount <= 0) {
            return;
        }
        PlayerUuid owner = island.ownerPlayerUuid();
        String key = "delete-refund-" + island.id().value();
        BankTransactionOutcome taken = move(island, owner, -amount, "Island deleted: refund to the owner", key);
        if (!(taken instanceof BankTransactionOutcome.Success)) {
            LOGGER.warning(() -> "The delete refund for island " + island.id().value() + " did not leave the bank on"
                    + " this ask, so none is paid: " + taken);
            return;
        }
        if (!wallet.test(owner, amount)) {
            BankTransactionOutcome back =
                    move(island, owner, amount, "Island deleted: refund not taken", key + "-back");
            LOGGER.warning(() -> "The owner's wallet of island " + island.id().value() + " did not take the refund of "
                    + amount + " minor units; put back into the bank: " + back);
        }
    }

    private BankTransactionOutcome move(Island island, PlayerUuid owner, long delta, String reason, String key) {
        return bank.depositToIsland(
                island.id(),
                owner,
                delta,
                reason,
                node,
                UUID.nameUUIDFromBytes(key.getBytes(StandardCharsets.UTF_8)),
                key,
                "DELETE_REFUND");
    }
}
