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

    public PlayerProfile getProfile() { return profile; }
    public ShipStats getStats() { return stats; }
    public int getRank(UpgradeConfig.NodeId id) { return profile.getRank(id); }
    public int getScrap() { return profile.getScrap(); }
    public int getAlienCores() { return profile.getAlienCores(); }
    public boolean isLaserUnlocked() { return profile.isLaserUnlocked(); }
    public void setLaserUnlocked(boolean unlocked) { profile.setLaserUnlocked(unlocked); }
    public void addScrap(int amount) { profile.addScrap(amount); }
    public void addAlienCores(int amount) { profile.addAlienCores(amount); }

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
        if (playerLevel < nextRank) return PurchaseStatus.LEVEL_TOO_LOW;
        UpgradeConfig.NodeId prerequisite = definition.prerequisite();
        if (prerequisite != null && profile.getRank(prerequisite) < 2) {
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

    /** Development shortcut: adds a fixed test grant to the local player. */
    public void debugGrant() {
        profile.addScrap(500);
        profile.addAlienCores(5);
    }

    /** Grants the currencies needed to reach the upgrade tier for a campaign level. */
    public void grantLevelResources(int level) {
        int tier = Math.max(0, Math.min(level, UpgradeConfig.SCRAP_COSTS.length - 1));
        profile.addScrap(UpgradeConfig.SCRAP_COSTS[tier]);
        profile.addAlienCores(UpgradeConfig.CORE_COSTS[tier]);
    }

    /** Removes the currencies granted for the level being left. */
    public void removeLevelResources(int level) {
        int tier = Math.max(0, Math.min(level, UpgradeConfig.SCRAP_COSTS.length - 1));
        profile.removeScrap(UpgradeConfig.SCRAP_COSTS[tier]);
        profile.removeAlienCores(UpgradeConfig.CORE_COSTS[tier]);
    }

    public void reset() {
        profile.reset();
        stats.recalculate();
    }

    public static String reason(PurchaseStatus status) {
        return switch (status) {
            case READY -> "Ready to buy";
            case MAX_RANK -> "Maximum rank reached";
            case LEVEL_TOO_LOW -> "Level too low";
            case PREREQUISITE_MISSING -> "Prerequisite needs rank 2";
            case LASER_LOCKED -> "Locked until the Warden is defeated";
            case NOT_ENOUGH_SCRAP -> "Not enough scrap";
            case NOT_ENOUGH_CORES -> "Not enough Alien Cores";
        };
    }
}
