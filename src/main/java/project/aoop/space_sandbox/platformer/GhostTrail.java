package project.aoop.space_sandbox.platformer;

/** Short ring buffer of past player positions, drawn as fading dash afterimages. */
public final class GhostTrail {

    public static final int CAPACITY = 8;
    public static final double LIFETIME = 0.24;

    private final double[] x = new double[CAPACITY];
    private final double[] y = new double[CAPACITY];
    private final int[] facing = new int[CAPACITY];
    private final double[] age = new double[CAPACITY];
    private int head;
    private int count;

    public void clear() { head = 0; count = 0; }

    public void record(double px, double py, int face) {
        x[head] = px;
        y[head] = py;
        facing[head] = face;
        age[head] = 0;
        head = (head + 1) % CAPACITY;
        count = Math.min(CAPACITY, count + 1);
    }

    public void update(double dt) {
        if (dt <= 0) return;
        for (int i = 0; i < count; i++) age[index(i)] += dt;
        while (count > 0 && age[index(0)] > LIFETIME) count--;
    }

    private int index(int i) { return ((head - count + i) % CAPACITY + CAPACITY) % CAPACITY; }

    public int size() { return count; }
    public double getX(int i) { return x[index(i)]; }
    public double getY(int i) { return y[index(i)]; }
    public int getFacing(int i) { return facing[index(i)]; }
    public double getAlpha(int i) { return Math.max(0, 1 - age[index(i)] / LIFETIME); }
}