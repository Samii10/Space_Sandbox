package project.aoop.space_sandbox.service;

import org.springframework.stereotype.Component;
import project.aoop.space_sandbox.config.UpgradeConfig;

/** Cached final player-ship stats, recalculated only when an upgrade is purchased or reset. */
@Component
public class ShipStats {

    private final PlayerProfile profile;
    private final LevelService levels;

    private double topSpeed;
    private double boostDuration;
    private double boostSpeedMultiplier;
    private double fuelCapacity;
    private double fuelEfficiency;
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
        int afterburner = profile.getRank(UpgradeConfig.NodeId.AFTERBURNER);
        int fuelTank = profile.getRank(UpgradeConfig.NodeId.FUEL_CAPACITY);
        int efficiency = profile.getRank(UpgradeConfig.NodeId.FUEL_EFFICIENCY);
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
        boostDuration = value(UpgradeConfig.NodeId.AFTERBURNER, afterburner, 0);
        boostSpeedMultiplier = value(UpgradeConfig.NodeId.AFTERBURNER, afterburner, 1);
        fuelCapacity = value(UpgradeConfig.NodeId.FUEL_CAPACITY, fuelTank, 0);
        fuelEfficiency = value(UpgradeConfig.NodeId.FUEL_EFFICIENCY, efficiency, 0);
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
            case AFTERBURNER -> value(id, rank, 0);
            case FUEL_CAPACITY -> value(id, rank, 0);
            case FUEL_EFFICIENCY -> (1.0 - value(id, rank, 0)) * 100.0;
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
            case AFTERBURNER, DAMPERS, LASER_CAPACITOR -> "s";
            case FUEL_CAPACITY -> "units";
            case FUEL_EFFICIENCY -> "% less";
            case HULL, SHIELD, PLASMA_DAMAGE -> "points";
            case ARMOR -> "% reduction";
            case HULL_REGEN -> "hull/s";
            case FIRE_CONTROL -> "s/shot";
            case LASER_DAMAGE -> "x damage";
        };
    }

    public double getTopSpeed() { return topSpeed; }
    public double getBoostDuration() { return boostDuration; }
    public double getBoostSpeedMultiplier() { return boostSpeedMultiplier; }
    public double getFuelCapacity() { return fuelCapacity; }
    public double getFuelEfficiency() { return fuelEfficiency; }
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

    public double getStatValue(UpgradeConfig.NodeId id) {
        return switch (UpgradeConfig.definition(id).effect()) {
            case TOP_SPEED -> topSpeed;
            case AFTERBURNER -> boostDuration;
            case FUEL_CAPACITY -> fuelCapacity;
            case FUEL_EFFICIENCY -> (1.0 - fuelEfficiency) * 100.0;
            case DAMPERS -> coastDownTime;
            case HULL -> maxHull;
            case ARMOR -> getDamageReduction() * 100.0;
            case SHIELD -> shieldBonus;
            case HULL_REGEN -> hullRegenRate;
            case PLASMA_DAMAGE -> plasmaDamage;
            case FIRE_CONTROL -> fireCooldown;
            case LASER_DAMAGE -> laserDamageMultiplier;
            case LASER_CAPACITOR -> laserChargeTime;
        };
    }
}
