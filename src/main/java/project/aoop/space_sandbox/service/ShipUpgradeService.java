package project.aoop.space_sandbox.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import project.aoop.space_sandbox.config.UpgradeConfig;

/** Validates purchases and owns the local profile's upgrade transaction rules. */
@Service
public class ShipUpgradeService {

    public enum PurchaseStatus {
        READY, MAX_RANK, LEVEL_TOO_LOW, PREREQUISITE_MISSING, LASER_LOCKED,
        NOT_ENOUGH_SCRAP, NOT_ENOUGH_CORES
    }

    private final PlayerProfile profile;
    private final ShipStats stats;
    private final int[] grantedLevelScrap = new int[UpgradeConfig.CAMPAIGN_GRANT_LEVEL_COUNT + 1];
    private final int[] grantedLevelCores = new int[UpgradeConfig.CAMPAIGN_GRANT_LEVEL_COUNT + 1];
    private final boolean[] levelGrantApplied = new boolean[UpgradeConfig.CAMPAIGN_GRANT_LEVEL_COUNT + 1];

    @Autowired
    public ShipUpgradeService(PlayerProfile profile, ShipStats stats) {
        this.profile = profile;
        this.stats = stats;
    }

    public ShipUpgradeService() {
        PlayerProfile localProfile = new PlayerProfile();
        LevelService levels = new LevelService(localProfile);
        this.profile = localProfile;
        this.stats = new ShipStats(localProfile, levels);
    }

    public ShipStats getStats() { return stats; }
    public int getRank(UpgradeConfig.NodeId id) { return profile.getRank(id); }
    public int getScrap() { return profile.getScrap(); }
    public int getAlienCores() { return profile.getAlienCores(); }
    public boolean isLaserUnlocked() { return profile.isLaserUnlocked(); }
    public int getNextScrapCost(UpgradeConfig.NodeId id) {
        return nextCost(id, UpgradeConfig.SCRAP_COSTS);
    }

    public int getNextCoreCost(UpgradeConfig.NodeId id) {
        return nextCost(id, UpgradeConfig.CORE_COSTS);
    }

    private int nextCost(UpgradeConfig.NodeId id, int[] costs) {
        int nextRank = profile.getRank(id) + 1;
        return nextRank < costs.length ? costs[nextRank] : 0;
    }

    public PurchaseStatus getPurchaseStatus(UpgradeConfig.NodeId id, int playerLevel) {
        UpgradeConfig.Definition definition = UpgradeConfig.definition(id);
        int rank = profile.getRank(id);
        if (rank >= definition.maxRank()) return PurchaseStatus.MAX_RANK;
        if (definition.laserLocked() && !profile.isLaserUnlocked()) {
            return PurchaseStatus.LASER_LOCKED;
        }
        int nextRank = rank + 1;
        if (playerLevel < nextRank + 1) return PurchaseStatus.LEVEL_TOO_LOW;
        UpgradeConfig.NodeId prerequisite = definition.prerequisite();
        if (prerequisite != null && profile.getRank(prerequisite) < 1) {
            return PurchaseStatus.PREREQUISITE_MISSING;
        }
        if (profile.getScrap() < getNextScrapCost(id)) return PurchaseStatus.NOT_ENOUGH_SCRAP;
        if (profile.getAlienCores() < getNextCoreCost(id)) return PurchaseStatus.NOT_ENOUGH_CORES;
        return PurchaseStatus.READY;
    }

    public boolean buy(UpgradeConfig.NodeId id, int playerLevel) {
        if (getPurchaseStatus(id, playerLevel) != PurchaseStatus.READY) return false;
        int scrapCost = getNextScrapCost(id);
        int coreCost = getNextCoreCost(id);
        if (!profile.spend(scrapCost, coreCost)) return false;
        profile.setRank(id, profile.getRank(id) + 1);
        stats.recalculate();
        return true;
    }

    /** Funds one next-rank purchase for each weapon upgrade available at this level. */
    public void grantLevelResources(int level) {
        if (level < 2 || level > UpgradeConfig.CAMPAIGN_GRANT_LEVEL_COUNT
                || levelGrantApplied[level]) return;

        int scrapGrant = 0;
        int coreGrant = 0;
        for (UpgradeConfig.Definition definition : UpgradeConfig.definitions()) {
            if (definition.branch() != UpgradeConfig.Branch.WEAPONS
                    || (definition.laserLocked() && !profile.isLaserUnlocked())) continue;

            int nextRank = profile.getRank(definition.id()) + 1;
            if (nextRank > definition.maxRank() || nextRank + 1 > level) continue;
            if (nextRank >= UpgradeConfig.SCRAP_COSTS.length
                    || nextRank >= UpgradeConfig.CORE_COSTS.length) continue;
            scrapGrant += UpgradeConfig.SCRAP_COSTS[nextRank];
            coreGrant += UpgradeConfig.CORE_COSTS[nextRank];
        }
        grantedLevelScrap[level] = scrapGrant;
        grantedLevelCores[level] = coreGrant;
        levelGrantApplied[level] = true;
        profile.addScrap(scrapGrant);
        profile.addAlienCores(coreGrant);
    }

    /** Removes the currencies granted for the level being left. */
    public void removeLevelResources(int level) {
        if (level < 2 || level > UpgradeConfig.CAMPAIGN_GRANT_LEVEL_COUNT
                || !levelGrantApplied[level]) return;
        profile.removeScrap(grantedLevelScrap[level]);
        profile.removeAlienCores(grantedLevelCores[level]);
        grantedLevelScrap[level] = 0;
        grantedLevelCores[level] = 0;
        levelGrantApplied[level] = false;
    }

    public void reset() {
        profile.reset();
        java.util.Arrays.fill(grantedLevelScrap, 0);
        java.util.Arrays.fill(grantedLevelCores, 0);
        java.util.Arrays.fill(levelGrantApplied, false);
        stats.recalculate();
    }

    public static String reason(PurchaseStatus status) {
        return switch (status) {
            case READY -> "Ready to buy";
            case MAX_RANK -> "Maximum rank reached";
            case LEVEL_TOO_LOW -> "Complete the previous level";
            case PREREQUISITE_MISSING -> "Prerequisite needs rank 1";
            case LASER_LOCKED -> "Locked until the Warden is defeated";
            case NOT_ENOUGH_SCRAP -> "Not enough scrap";
            case NOT_ENOUGH_CORES -> "Not enough Alien Cores";
        };
    }
}
