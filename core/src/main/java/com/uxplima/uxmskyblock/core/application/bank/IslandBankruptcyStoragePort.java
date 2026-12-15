package com.uxplima.uxmskyblock.core.application.bank;

import java.util.List;
import java.util.Optional;

import com.uxplima.uxmskyblock.core.domain.bank.IslandBankruptcyRecord;
import com.uxplima.uxmskyblock.core.domain.identity.IslandId;

public interface IslandBankruptcyStoragePort {

    Optional<IslandBankruptcyRecord> findByIslandId(IslandId islandId);

    void save(IslandBankruptcyRecord record);

    List<IslandBankruptcyRecord> findAllBankruptcies();

    void deleteByIslandId(IslandId islandId);
}
