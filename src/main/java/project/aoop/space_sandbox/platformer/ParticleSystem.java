package project.aoop.space_sandbox.platformer;

import java.util.Random;

/** Pooled particle simulation; JavaFX drawing is handled by ParticleRenderer. */
public final class ParticleSystem {

    public static final byte DUST = 0, SPARK = 1, SMOKE = 2, DEBRIS = 3, RING = 4;
    public static final byte PAL_DUST = 0, PAL_YELLOW = 1, PAL_WHITE = 2, PAL_RED = 3,
            PAL_CYAN = 4, PAL_SMOKE = 5, PAL_DEBRIS = 6, PAL_GREEN = 7, PAL_ORANGE = 8;
    public static final int PALETTE_SIZE = 9;

    private final int capacity;
    private int count;
    private final double[] x, y, vx, vy, life, maxLife, size, gravity, drag;
    private final byte[] kind, palette;
    private final Random random = new Random(12345);

    public ParticleSystem(int capacity) {
        if (capacity <= 0) throw new IllegalArgumentException("Particle capacity must be positive");
        this.capacity = capacity;
        x = new double[capacity];
        y = new double[capacity];
        vx = new double[capacity];
        vy = new double[capacity];
        life = new double[capacity];
        maxLife = new double[capacity];
        size = new double[capacity];
        gravity = new double[capacity];
        drag = new double[capacity];
        kind = new byte[capacity];
        palette = new byte[capacity];
    }

    public void clear() { count = 0; }
    public int liveCount() { return count; }
    public byte kind(int i) { return kind[i]; }
    public byte palette(int i) { return palette[i]; }
    public double x(int i) { return x[i]; }
    public double y(int i) { return y[i]; }
    public double vx(int i) { return vx[i]; }
    public double vy(int i) { return vy[i]; }
    public double size(int i) { return size[i]; }
    public double age(int i) { return 1 - life[i] / maxLife[i]; }

    private void set(int i, byte particleKind, byte particlePalette, double px, double py,
                     double pvx, double pvy, double lifeSeconds, double particleSize,
                     double particleGravity, double particleDrag) {
        kind[i] = particleKind;
        palette[i] = particlePalette;
        x[i] = px;
        y[i] = py;
        vx[i] = pvx;
        vy[i] = pvy;
        life[i] = lifeSeconds;
        maxLife[i] = lifeSeconds;
        size[i] = particleSize;
        gravity[i] = particleGravity;
        drag[i] = particleDrag;
    }

    private void emit(byte particleKind, byte particlePalette, double px, double py,
                      double pvx, double pvy, double lifeSeconds, double particleSize,
                      double particleGravity, double particleDrag) {
        int i = count < capacity ? count++ : random.nextInt(capacity);
        set(i, particleKind, particlePalette, px, py, pvx, pvy, lifeSeconds,
                particleSize, particleGravity, particleDrag);
    }

    public void update(double dt) {
        if (dt <= 0) return;
        for (int i = 0; i < count; ) {
            life[i] -= dt;
            if (life[i] <= 0) {
                int last = --count;
                if (i != last) {
                    set(i, kind[last], palette[last], x[last], y[last], vx[last], vy[last],
                            life[last], size[last], gravity[last], drag[last]);
                    maxLife[i] = maxLife[last];
                }
                continue;
            }
            vy[i] += gravity[i] * dt;
            double damping = Math.exp(-drag[i] * dt);
            vx[i] *= damping;
            vy[i] *= damping;
            x[i] += vx[i] * dt;
            y[i] += vy[i] * dt;
            i++;
        }
    }

    private double random(double min, double max) { return min + random.nextDouble() * (max - min); }

    public void dust(double px, double py, int direction, int amount) {
        for (int i = 0; i < amount; i++) {
            emit(DUST, PAL_DUST, px + random(-6, 6), py - random(0, 3),
                    -direction * random(20, 90) + random(-25, 25), -random(10, 55),
                    random(0.25, 0.5), random(3, 6), -25, 3);
        }
    }

    public void landDust(double px, double py, double strength) {
        int amount = 4 + (int) (strength * 10);
        for (int i = 0; i < amount; i++) {
            int side = i % 2 == 0 ? 1 : -1;
            emit(DUST, PAL_DUST, px + side * random(2, 10), py - random(0, 3),
                    side * random(50, 140 + 120 * strength), -random(8, 50),
                    random(0.3, 0.6), random(3, 7), -20, 3.5);
        }
    }

    public void sparks(double px, double py, double dirX, double dirY, double spread,
                       int amount, byte particlePalette) {
        double base = Math.atan2(dirY, dirX);
        for (int i = 0; i < amount; i++) {
            double angle = base + random(-spread, spread);
            double speed = random(120, 380);
            emit(SPARK, particlePalette, px, py, Math.cos(angle) * speed,
                    Math.sin(angle) * speed, random(0.12, 0.3), random(1.5, 2.6), 500, 1.5);
        }
    }

    public void muzzle(double px, double py, int facing) {
        sparks(px, py, facing, 0, 0.45, 5, PAL_YELLOW);
    }

    public void explosion(double px, double py, int scale) {
        sparks(px, py, 0, -1, Math.PI, 10 + scale * 6, PAL_ORANGE);
        sparks(px, py, 0, -1, Math.PI, 6 + scale * 3, PAL_YELLOW);
        for (int i = 0; i < 6 + scale * 3; i++) {
            emit(DEBRIS, PAL_DEBRIS, px + random(-6, 6), py + random(-6, 6),
                    random(-200, 200), -random(60, 280), random(0.35, 0.7),
                    random(2.5, 5), 800, 0.6);
        }
        for (int i = 0; i < 4 + scale * 2; i++) {
            emit(SMOKE, PAL_SMOKE, px + random(-8, 8), py + random(-8, 8),
                    random(-40, 40), -random(20, 70), random(0.5, 0.9),
                    random(8, 14), -30, 1.5);
        }
    }

    public void healBurst(double px, double py) {
        for (int i = 0; i < 8; i++) {
            emit(SPARK, PAL_GREEN, px + random(-8, 8), py + random(-4, 8),
                    random(-40, 40), -random(80, 190), random(0.35, 0.6),
                    random(1.8, 2.8), -80, 2);
        }
    }

    public void checkpoint(double px, double py) {
        for (int i = 0; i < 18; i++) {
            emit(SPARK, PAL_CYAN, px + random(-14, 14), py + random(-6, 0),
                    random(-60, 60), -random(140, 300), random(0.5, 0.9),
                    random(2, 3), -60, 1.2);
        }
        emit(RING, PAL_CYAN, px, py - 4, 0, 0, 0.45, 34, 0, 0);
    }

    public void jetExhaust(double px, double py) {
        emit(SPARK, PAL_ORANGE, px + random(-3, 3), py, random(-30, 30), random(120, 240),
                random(0.12, 0.22), random(2, 3), 0, 2);
        if (random.nextInt(3) == 0) {
            emit(SMOKE, PAL_SMOKE, px, py, random(-15, 15), random(40, 90),
                    random(0.3, 0.5), random(4, 7), -10, 1.5);
        }
    }

    public void dashBurst(double px, double py, int direction) {
        for (int i = 0; i < 8; i++) {
            emit(SPARK, PAL_WHITE, px - direction * random(0, 14), py + random(-18, 14),
                    -direction * random(80, 260), random(-20, 20), random(0.1, 0.22),
                    random(1.5, 2.4), 0, 3);
        }
        landDust(px, py + 22, 0.3);
    }

    public void deathBurst(double px, double py) {
        explosion(px, py, 2);
        sparks(px, py, 0, -1, Math.PI, 16, PAL_RED);
    }
}