package project.aoop.space_sandbox.service;

import org.springframework.stereotype.Component;
import project.aoop.space_sandbox.config.UpgradeConfig;

import java.util.Arrays;

/** Local, per-game-player currency and upgrade progression. Never sent over co-op networking. */
@Component
public class PlayerProfile {

    private final int[] ranks = new int[UpgradeConfig.NodeId.values().length];
    private int scrap;
    private int alienCores;
    private boolean laserUnlocked;

    public int getScrap() { return scrap; }
    public int getAlienCores() { return alienCores; }
    public int getRank(UpgradeConfig.NodeId id) { return ranks[id.ordinal()]; }
    public boolean isLaserUnlocked() { return laserUnlocked; }

    public void addScrap(int amount) {
        if (amount < 0) throw new IllegalArgumentException("Scrap amount cannot be negative");
        scrap = Math.addExact(scrap, amount);
    }

    public void addAlienCores(int amount) {
        if (amount < 0) throw new IllegalArgumentException("Alien Core amount cannot be negative");
        alienCores = Math.addExact(alienCores, amount);
    }

    public void removeScrap(int amount) {
        if (amount < 0) throw new IllegalArgumentException("Scrap amount cannot be negative");
        scrap = Math.max(0, scrap - amount);
    }

    public void removeAlienCores(int amount) {
        if (amount < 0) throw new IllegalArgumentException("Alien Core amount cannot be negative");
        alienCores = Math.max(0, alienCores - amount);
    }

    boolean spend(int scrapCost, int coreCost) {
        if (scrap < scrapCost || alienCores < coreCost) return false;
        scrap -= scrapCost;
        alienCores -= coreCost;
        return true;
    }

    void setRank(UpgradeConfig.NodeId id, int rank) {
        ranks[id.ordinal()] = rank;
    }

    public void setLaserUnlocked(boolean unlocked) { laserUnlocked = unlocked; }

    public void reset() {
        Arrays.fill(ranks, 0);
        scrap = 0;
        alienCores = 0;
        laserUnlocked = false;
    }

}
