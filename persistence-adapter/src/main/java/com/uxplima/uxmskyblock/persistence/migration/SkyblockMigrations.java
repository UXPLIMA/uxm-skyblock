package com.uxplima.uxmskyblock.persistence.migration;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import com.uxplima.uxmlib.storage.migration.Migration;
import com.uxplima.uxmlib.storage.sql.Dialect;

public final class SkyblockMigrations {

    public static final int LATEST_VERSION = 73;

    public static final String V28_DESCRIPTION = "create profile cosmetics and island recycle operations";

    public static final String V29_DESCRIPTION = "record an inventory purge a reset still owes";

    public static final String V30_DESCRIPTION = "record the last upkeep period an island was charged for";

    public static final String V31_DESCRIPTION = "let an account's active profile be checked at commit";

    public static final String V34_DESCRIPTION = "record what a lifecycle event still owes a player who was away";

    public static final String V35_DESCRIPTION = "record which nodes are alive, the world each serves and its load";

    public static final String V36_DESCRIPTION = "record the chunks each ChunkBlock island has open, in order";

    public static final String V37_DESCRIPTION = "record which islands are AcidIsland islands and their sea level";

    public static final String V38_DESCRIPTION =
            "lease the single writer of a game mode instance and of a root a mode owns";

    public static final String V40_DESCRIPTION = "record which islands are Poseidon islands";

    public static final String V41_DESCRIPTION = "record which islands are StrangerRealms islands";

    public static final String V42_DESCRIPTION = "record the Parkour courses and each runner's best time";

    public static final String V43_DESCRIPTION = "record which islands are Brix plots";

    public static final String V44_DESCRIPTION =
            "record the TradeWinds vessels, their cargo holds and trade, and their standing in each port";

    public static final String V45_DESCRIPTION =
            "record where each TradeWinds vessel is bound and the orders placed at the ports' markets";

    public static final String V46_DESCRIPTION = "remove the rows a deleted island left behind on SQLite";

    public static final String V47_DESCRIPTION = "keep each currency the operator lists in the island bank";

    public static final String V48_DESCRIPTION = "order each bank's history by the version each move reached";

    public static final String V49_DESCRIPTION = "keep where each island wrote blocks past its border";

    public static final String V50_DESCRIPTION = "pay for chunkblock chunks a part at a time and keep chunk points";

    public static final String V51_DESCRIPTION = "keep how each island's edge is drawn";

    public static final String V52_DESCRIPTION = "keep who did each feed line and what a bank line moved";

    public static final String V53_DESCRIPTION = "keep what a player put down in each group of worlds";

    public static final String V54_DESCRIPTION = "keep what each oneblock island has been paid";

    public static final String V55_DESCRIPTION = "keep which oneblock islands wait before a phase";

    public static final String V56_DESCRIPTION = "keep the phase each oneblock island picked to follow a branch";

    public static final String V57_DESCRIPTION = "count the blocks each player broke on a oneblock island";

    public static final String V58_DESCRIPTION = "keep the push trade left on each tradewinds price";

    public static final String V59_DESCRIPTION = "keep the contracts each tradewinds vessel took";

    public static final String V60_DESCRIPTION = "keep the events each tradewinds voyage holds";

    public static final String V61_DESCRIPTION = "write down every tradewinds plunder at sea";

    public static final String V62_DESCRIPTION = "keep how far each boxed island's template land is copied";

    public static final String V63_DESCRIPTION = "keep how far each boxed island's box was moved";

    public static final String V64_DESCRIPTION = "keep the side each boxed island's box grows toward";

    public static final String V65_DESCRIPTION = "keep each runner's best Parkour run as its ghost replays it";

    public static final String V66_DESCRIPTION = "keep the split times of each runner's best Parkour run";

    public static final String V67_DESCRIPTION = "keep when each runner was last paid each Parkour reward list";

    public static final String V68_DESCRIPTION = "keep each Parkour course's tags and the stars its runners give it";

    public static final String V69_DESCRIPTION = "keep each runner's best time on each Parkour course in each season";

    public static final String V70_DESCRIPTION = "keep the time and weather each Brix plot's team set";

    public static final String V71_DESCRIPTION =
            "keep the Brix build contests, their entries, their votes and what each placed member is owed";

    public static final String V72_DESCRIPTION =
            "keep the chunks a ChunkBlock island opens in its Nether and its End, and what is paid toward them";

    public static final String V73_DESCRIPTION = "keep the fee each island charges a visitor";

    public static final String V39_DESCRIPTION =
            "record which islands are Boxed islands and the advancements each earned";

    public static final String V33_DESCRIPTION =
            "record where each OneBlock island's block stands and how often it broke";

    public static final String V32_DESCRIPTION = "record each unit a restore puts back";

    public static final String V27_DESCRIPTION =
            "create island dimensions table for durable multi-world platform state";

    public static final String V26_DESCRIPTION =
            "create enterprise activity events notifications and island homes tables";

    public static final String V25_DESCRIPTION = "create game mode instances and canonical gameplay root references";

    public static final String V24_DESCRIPTION = "create island bankruptcies table";

    public static final String V23_DESCRIPTION = "create island boosters table";

    public static final String V22_DESCRIPTION = "create player anti abuse records and island quarantines";

    public static final String V21_DESCRIPTION = "create spiral slot pool for coordinate recycling";

    public static final String V20_DESCRIPTION = "create island missions and quest progress";

    public static final String V19_DESCRIPTION =
            "create island vault pages edit sessions escrow transfers and audit logs";

    public static final String V18_DESCRIPTION = "create island warps and island bans";

    public static final String V1_DESCRIPTION = "create player accounts profiles and sessions";

    public static final String V2_DESCRIPTION = "create profile inventories";

    public static final String V3_DESCRIPTION = "create inventory mutation journals";

    public static final String V4_DESCRIPTION = "create profile switch operations";

    public static final String V5_DESCRIPTION = "create islands and island authority structures";

    public static final String V6_DESCRIPTION = "create island banks bank transactions and processed operations";

    public static final String V7_DESCRIPTION = "create island upgrades and leaderboard indexes";

    public static final String V8_DESCRIPTION = "create backup operations catalog";

    public static final String V9_DESCRIPTION = "create outbox events and consumer inbox";

    public static final String V10_DESCRIPTION = "create world grid allocations";

    public static final String V11_DESCRIPTION = "create economy sagas";

    public static final String V12_DESCRIPTION = "create island creation unique constraints";

    public static final String V13_DESCRIPTION = "create island seasons snapshots and payouts";

    public static final String V14_DESCRIPTION = "create social ratings guestbook subject visits and bookmarks";

    public static final String V15_DESCRIPTION = "create island alliances and invites";

    public static final String V16_DESCRIPTION = "create temporary access grants and permissions";

    public static final String V17_DESCRIPTION = "create reward grants and components";

    private SkyblockMigrations() {}

    public static List<Migration> getMigrations(Dialect dialect) {
        Objects.requireNonNull(dialect, "dialect");
        List<Migration> all = new ArrayList<>(LATEST_VERSION);
        all.addAll(CoreSchemaMigrations.migrations(dialect));
        all.addAll(GameplaySchemaMigrations.migrations(dialect));
        all.addAll(OperationsSchemaMigrations.migrations(dialect));
        return List.copyOf(all);
    }
}
