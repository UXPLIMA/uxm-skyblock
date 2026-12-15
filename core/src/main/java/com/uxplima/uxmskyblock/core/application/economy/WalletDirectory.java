package com.uxplima.uxmskyblock.core.application.economy;

import java.util.Objects;
import java.util.Optional;

@FunctionalInterface
public interface WalletDirectory {

    Optional<ExternalWalletPort> walletFor(String currency);

    static WalletDirectory only(ExternalWalletPort wallet) {
        Objects.requireNonNull(wallet, "wallet must not be null");
        return currency -> Optional.of(wallet);
    }
}
