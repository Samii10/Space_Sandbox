package project.aoop.space_sandbox.service;

import org.springframework.stereotype.Component;
import project.aoop.space_sandbox.config.PhysicsConfig;
import project.aoop.space_sandbox.config.UpgradeConfig;

/** Cached final player-ship stats, recalculated only when an upgrade is purchased or reset. */
@Component
public class ShipStats {

    private final PlayerProfile profile;
    private final LevelService levels;

    private double topSpeed;
    private double boostSpeedMultiplier;
    private double brakePower;
    private double coastDownTime;
    private int maxHull;
    private double damageTakenMultiplier;
    private double shieldBonus;
    private double shieldRegenRate;
    private double hullRegenRate;
    private double plasmaDamage;
    private double fireCooldown;
    private double laserDamageMultiplier;
    private double laserChargeTime;

    public ShipStats(PlayerProfile profile, LevelService levels) {
        this.profile = profile;
        this.levels = levels;
        recalculate();
    }

    public void recalculate() {
        int thrusters = profile.getRank(UpgradeConfig.NodeId.THRUSTERS);
        int dampers = profile.getRank(UpgradeConfig.NodeId.DAMPERS);
        int hull = profile.getRank(UpgradeConfig.NodeId.HULL_PLATING);
        int armor = profile.getRank(UpgradeConfig.NodeId.ARMOR_LAYER);
        int shield = profile.getRank(UpgradeConfig.NodeId.SHIELD_GENERATOR);
        int repairs = profile.getRank(UpgradeConfig.NodeId.REPAIR_NANITES);
        int cannon = profile.getRank(UpgradeConfig.NodeId.PLASMA_CANNON);
        int fire = profile.getRank(UpgradeConfig.NodeId.FIRE_CONTROL);
        int lens = profile.getRank(UpgradeConfig.NodeId.LASER_LENS);
        int capacitor = profile.getRank(UpgradeConfig.NodeId.LASER_CAPACITOR);

        topSpeed = levels.getSpeedLimitForRank(thrusters);
        boostSpeedMultiplier = PhysicsConfig.BOOST_FACTOR;
        double stopTime = value(UpgradeConfig.NodeId.DAMPERS, dampers, 0);
        brakePower = topSpeed / stopTime;
        coastDownTime = value(UpgradeConfig.NodeId.DAMPERS, dampers, 1);
        maxHull = (int) value(UpgradeConfig.NodeId.HULL_PLATING, hull, 0);
        damageTakenMultiplier = value(UpgradeConfig.NodeId.ARMOR_LAYER, armor, 0);
        shieldBonus = value(UpgradeConfig.NodeId.SHIELD_GENERATOR, shield, 0);
        shieldRegenRate = value(UpgradeConfig.NodeId.SHIELD_GENERATOR, shield, 1);
        hullRegenRate = value(UpgradeConfig.NodeId.REPAIR_NANITES, repairs, 0);
        plasmaDamage = value(UpgradeConfig.NodeId.PLASMA_CANNON, cannon, 0);
        fireCooldown = levels.getFireRateForRank(fire);
        laserDamageMultiplier = value(UpgradeConfig.NodeId.LASER_LENS, lens, 0);
        laserChargeTime = levels.getLaserChargeTimeForRank(capacitor);
    }

    private static double value(UpgradeConfig.NodeId id, int rank, int column) {
        return UpgradeConfig.definition(id).value(rank, column);
    }

    public double previewValue(UpgradeConfig.NodeId id, int rank) {
        return switch (UpgradeConfig.definition(id).effect()) {
            case TOP_SPEED -> levels.getSpeedLimitForRank(rank);
            case AFTERBURNER -> (1.0 - value(id, rank, 0)) * 100.0;
            case REACTOR_COOLING -> value(id, rank, 0);
            case FUEL_CAPACITY, FUEL_EFFICIENCY -> 0;
            case DAMPERS -> value(id, rank, 1);
            case HULL -> value(id, rank, 0);
            case ARMOR -> (1.0 - value(id, rank, 0)) * 100.0;
            case SHIELD -> value(id, rank, 0);
            case HULL_REGEN -> value(id, rank, 0);
            case PLASMA_DAMAGE -> value(id, rank, 0);
            case FIRE_CONTROL -> levels.getFireRateForRank(rank);
            case LASER_DAMAGE -> value(id, rank, 0);
            case LASER_CAPACITOR -> levels.getLaserChargeTimeForRank(rank);
        };
    }

    public String previewUnit(UpgradeConfig.NodeId id) {
        return switch (UpgradeConfig.definition(id).effect()) {
            case TOP_SPEED -> "u/s";
            case AFTERBURNER -> "% less drain";
            case REACTOR_COOLING -> "fuel capacity";
            case DAMPERS, LASER_CAPACITOR -> "s";
            case FUEL_CAPACITY, FUEL_EFFICIENCY -> "legacy";
            case HULL, SHIELD, PLASMA_DAMAGE -> "points";
            case ARMOR -> "% reduction";
            case HULL_REGEN -> "hull/s";
            case FIRE_CONTROL -> "s/shot";
            case LASER_DAMAGE -> "x damage";
        };
    }

    public double getTopSpeed() { return topSpeed; }
    public double getBoostSpeedMultiplier() { return boostSpeedMultiplier; }
    public int getAfterburnerRank() { return profile.getRank(UpgradeConfig.NodeId.AFTERBURNER); }
    public int getReactorCoolingRank() { return profile.getRank(UpgradeConfig.NodeId.REACTOR_COOLING); }
    public double getBrakePower() { return brakePower; }
    public double getCoastDownTime() { return coastDownTime; }
    public int getMaxHull() { return maxHull; }
    public double getDamageTakenMultiplier() { return damageTakenMultiplier; }
    public double getDamageReduction() { return 1.0 - damageTakenMultiplier; }
    public double getShieldBonus() { return shieldBonus; }
    public double getShieldRegenRate() { return shieldRegenRate; }
    public double getHullRegenRate() { return hullRegenRate; }
    public double getPlasmaDamage() { return plasmaDamage; }
    public double getFireCooldown() { return fireCooldown; }
    public double getLaserDamageMultiplier() { return laserDamageMultiplier; }
    public double getLaserChargeTime() { return laserChargeTime; }

}
