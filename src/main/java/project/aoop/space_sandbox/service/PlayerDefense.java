package project.aoop.space_sandbox.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * The player's protection layers, in front of the hull (Ship.health):
 * a shield, hit grace for discrete damage, and dash invulnerability.
 */
@Component
public class PlayerDefense {

    public static final double BASE_SHIELD_MAX = 0.0;
    private static final double REGEN_DELAY = 3.5; // seconds without damage before shields regenerate
    private static final double HIT_GRACE = 0.25;
    private final ShipStats stats;

    private double shield = BASE_SHIELD_MAX;
    private double sinceHit = REGEN_DELAY;
    private double grace;
    private double invuln;
    private double hitFlash;

    @Autowired
    public PlayerDefense(ShipUpgradeService upgrades) {
        this.stats = upgrades.getStats();
        shield = getShieldMax();
    }

    public PlayerDefense() {
        this(new ShipUpgradeService());
    }

    public void update(double dt) {
        update(dt, true);
    }

    public void update(double dt, boolean safeToRegenerate) {
        if (grace > 0) grace -= dt;
        if (invuln > 0) invuln -= dt;
        if (hitFlash > 0) hitFlash = Math.max(0, hitFlash - dt * 3.0);
        sinceHit += dt;
        double maxShield = getShieldMax();
        if (safeToRegenerate && sinceHit >= REGEN_DELAY && shield < maxShield) {
            shield = Math.min(maxShield, shield + stats.getShieldRegenRate() * dt);
        }
    }

    /** Returns the part of the damage that gets through to the hull. */
    public double absorb(double amount, boolean continuous) {
        if (amount <= 0 || invuln > 0) return 0;
        if (!continuous) {
            if (grace > 0) return 0;
            grace = HIT_GRACE;
        }
        sinceHit = 0;
        hitFlash = 1.0;
        double taken = Math.min(amount, shield);
        shield -= taken;
        return amount - taken;
    }

    public void grantInvulnerability(double seconds) {
        invuln = Math.max(invuln, seconds);
    }

    public boolean isInvulnerable() { return invuln > 0; }
    public double getShield() { return shield; }
    public double getShieldMax() { return BASE_SHIELD_MAX + stats.getShieldBonus(); }
    public double getShieldFraction() {
        double maxShield = getShieldMax();
        return maxShield <= 0 ? 0 : shield / maxShield;
    }
    public double getHitFlash() { return hitFlash; }

    public void reset() {
        shield = getShieldMax();
        sinceHit = REGEN_DELAY;
        grace = 0;
        invuln = 0;
        hitFlash = 0;
    }
}
