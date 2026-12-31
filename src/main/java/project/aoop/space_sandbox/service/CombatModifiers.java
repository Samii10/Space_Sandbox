package project.aoop.space_sandbox.service;

import org.springframework.stereotype.Component;

/** Runtime tuning hooks for combat effects; defaults preserve the current weapon balance. */
@Component
public class CombatModifiers {

    private int pierceCount;
    private double bloomSpreadMult = 1.0;
    private double bloomDecayMult = 1.0;
    private double blastDamageMult = 1.0;
    private double blastRadiusMult = 1.0;
    private int clusterBomblets;
    private double rocketTurnMult = 1.0;
    private double killRefundMult = 1.0;
    private double dodgeInvulnerability = 0.15;
    private double bonusEnergy;
    private int rocketMaxCharges = 4;
    private double rocketRechargeTime = 3.2;
    private double lockTimeMult = 1.0;
    private double comboWindow = 4.0;
    private double overdriveBonus;
    private double energyRegenMult = 1.0;

    public int pierceCount() { return pierceCount; }
    public void setPierceCount(int value) { pierceCount = Math.max(0, value); }
    public double bloomSpreadMult() { return bloomSpreadMult; }
    public void setBloomSpreadMult(double value) { bloomSpreadMult = nonNegative(value); }
    public double bloomDecayMult() { return bloomDecayMult; }
    public void setBloomDecayMult(double value) { bloomDecayMult = nonNegative(value); }
    public double blastDamageMult() { return blastDamageMult; }
    public void setBlastDamageMult(double value) { blastDamageMult = nonNegative(value); }
    public double blastRadiusMult() { return blastRadiusMult; }
    public void setBlastRadiusMult(double value) { blastRadiusMult = nonNegative(value); }
    public int clusterBomblets() { return clusterBomblets; }
    public void setClusterBomblets(int value) { clusterBomblets = Math.max(0, Math.min(12, value)); }
    public double rocketTurnMult() { return rocketTurnMult; }
    public void setRocketTurnMult(double value) { rocketTurnMult = nonNegative(value); }
    public double killRefundMult() { return killRefundMult; }
    public void setKillRefundMult(double value) { killRefundMult = nonNegative(value); }
    public double dodgeInvulnerability() { return dodgeInvulnerability; }
    public void setDodgeInvulnerability(double value) { dodgeInvulnerability = nonNegative(value); }
    public double bonusEnergy() { return bonusEnergy; }
    public void setBonusEnergy(double value) { bonusEnergy = nonNegative(value); }
    public int rocketMaxCharges() { return rocketMaxCharges; }
    public void setRocketMaxCharges(int value) { rocketMaxCharges = Math.max(1, value); }
    public double rocketRechargeTime() { return rocketRechargeTime; }
    public void setRocketRechargeTime(double value) { rocketRechargeTime = Math.max(0.01, value); }
    public double lockTimeMult() { return lockTimeMult; }
    public void setLockTimeMult(double value) { lockTimeMult = positive(value); }
    public double comboWindow() { return comboWindow; }
    public void setComboWindow(double value) { comboWindow = Math.max(1.0, finite(value, 1.0)); }
    public double overdriveBonus() { return overdriveBonus; }
    public void setOverdriveBonus(double value) { overdriveBonus = nonNegative(value); }
    public double energyRegenMult() { return energyRegenMult; }
    public void setEnergyRegenMult(double value) { energyRegenMult = nonNegative(value); }

    private static double nonNegative(double value) {
        return Double.isFinite(value) ? Math.max(0, value) : 0;
    }

    private static double positive(double value) {
        return Math.max(0.01, finite(value, 1.0));
    }

    private static double finite(double value, double fallback) {
        return Double.isFinite(value) ? value : fallback;
    }
}