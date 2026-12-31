package project.aoop.space_sandbox.platformer;

/** Time, camera and damage feedback state for the surface game. */
public final class GameFeel {

    private static final double MAX_SHAKE = 14.0;
    private static final double TRAUMA_DECAY = 1.7;

    private double intensity = 1;
    private double trauma;
    private double time;
    private double hitStop;
    private double damageFlash;
    private double checkpointBanner;
    private double lookX, lookY, lookTargetX, lookTargetY;

    public void reset() {
        trauma = 0;
        hitStop = 0;
        damageFlash = 0;
        checkpointBanner = 0;
        lookX = lookY = lookTargetX = lookTargetY = 0;
    }

    public void setIntensity(double value) {
        intensity = Math.max(0, Math.min(1, value));
        if (intensity == 0) {
            trauma = 0;
            hitStop = 0;
        }
    }

    public double getIntensity() { return intensity; }

    public void addTrauma(double amount) {
        trauma = Math.min(1, trauma + Math.max(0, amount) * intensity);
    }

    public void hitStop(double seconds) {
        if (intensity > 0) hitStop = Math.max(hitStop, Math.max(0, seconds));
    }

    public void flashDamage() { damageFlash = 1; }
    public void showCheckpoint() { checkpointBanner = 2.2; }

    public void setLookTarget(double x, double y) {
        lookTargetX = x;
        lookTargetY = y;
    }

    /** Returns the simulation delta, which is zero while hit-stop is active. */
    public double update(double dt) {
        if (dt <= 0) return 0;
        time += dt;
        trauma = Math.max(0, trauma - TRAUMA_DECAY * dt);
        damageFlash = Math.max(0, damageFlash - 2.8 * dt);
        checkpointBanner = Math.max(0, checkpointBanner - dt);
        double smoothing = 1 - Math.exp(-5 * dt);
        lookX += (lookTargetX - lookX) * smoothing;
        lookY += (lookTargetY - lookY) * smoothing;
        if (hitStop > 0) {
            hitStop = Math.max(0, hitStop - dt);
            return 0;
        }
        return dt;
    }

    private static double noise(double value) {
        return Math.sin(value) * 0.6 + Math.sin(value * 2.31 + 1.7) * 0.4;
    }

    public double getShakeX() { return intensity * MAX_SHAKE * trauma * trauma * noise(time * 38 + 17.3); }
    public double getShakeY() { return intensity * MAX_SHAKE * trauma * trauma * noise(time * 41 + 91.1); }
    public double getTrauma() { return trauma; }
    public double getDamageFlash() { return damageFlash; }
    public double getCheckpointBanner() { return checkpointBanner; }
    public double getLookX() { return lookX; }
    public double getLookY() { return lookY; }
    public boolean isHitStopped() { return hitStop > 0; }
}