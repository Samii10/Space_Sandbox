package project.aoop.space_sandbox.service;

public final class SlingshotGeometry {
    public enum Verdict { VALID, WRONG_SIDE, TOO_SLOW, NOT_INBOUND }

    private SlingshotGeometry() {}

    public static double[] entryDirection(double px, double py, double tx, double ty) {
        double dx = tx - px;
        double dy = ty - py;
        double length = Math.hypot(dx, dy);
        if (length < 1e-12) return new double[]{0, 0};
        return new double[]{-dx / length, -dy / length};
    }

    public static double angleBetweenDeg(double ax, double ay, double bx, double by) {
        double denominator = Math.hypot(ax, ay) * Math.hypot(bx, by);
        if (denominator < 1e-12) return 180;
        double dot = (ax * bx + ay * by) / denominator;
        return Math.toDegrees(Math.acos(Math.max(-1, Math.min(1, dot))));
    }

    public static Verdict classify(SlingshotRoute route,
                                  double px, double py,
                                  double tx, double ty,
                                  double sx, double sy,
                                  double vx, double vy) {
        double rx = sx - px;
        double ry = sy - py;
        double distance = Math.hypot(rx, ry);
        double speed = Math.hypot(vx, vy);
        if (speed < route.minSpeed()) return Verdict.TOO_SLOW;
        if (distance < 1e-12) return Verdict.NOT_INBOUND;
        double inbound = -(rx * vx + ry * vy) / (distance * speed);
        if (inbound < Math.cos(Math.toRadians(80))) return Verdict.NOT_INBOUND;
        double[] entry = entryDirection(px, py, tx, ty);
        if (angleBetweenDeg(rx, ry, entry[0], entry[1]) > route.entryHalfAngleDeg()) {
            return Verdict.WRONG_SIDE;
        }
        return Verdict.VALID;
    }
}