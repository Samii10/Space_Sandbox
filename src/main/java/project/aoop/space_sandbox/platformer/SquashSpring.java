package project.aoop.space_sandbox.platformer;

/** Spring-damped squash and stretch for the player sprite. */
public final class SquashSpring {

    private static final double STIFFNESS = 300;
    private static final double DAMPING = 22;

    private double sx = 1, sy = 1, vx, vy;

    public void reset() { sx = sy = 1; vx = vy = 0; }

    public void punch(double scaleX, double scaleY) {
        sx = scaleX;
        sy = scaleY;
        vx = vy = 0;
    }

    public void update(double dt) {
        if (dt <= 0) return;
        int steps = Math.max(1, (int) Math.ceil(dt * 120));
        double h = dt / steps;
        for (int i = 0; i < steps; i++) {
            vx += (-STIFFNESS * (sx - 1) - DAMPING * vx) * h;
            vy += (-STIFFNESS * (sy - 1) - DAMPING * vy) * h;
            sx += vx * h;
            sy += vy * h;
        }
    }

    public double getScaleX() { return sx; }
    public double getScaleY() { return sy; }
}