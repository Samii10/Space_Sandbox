package project.aoop.space_sandbox.platformer;

import java.util.ArrayList;
import java.util.List;

/** Finds safe ground checkpoints and tracks the latest activated point. */
public final class CheckpointTracker {

    public record Checkpoint(double x, double groundY) {}

    private final List<Checkpoint> points = new ArrayList<>();
    private final double startX;
    private final double startY;
    private final double playerWidth;
    private final double playerHeight;
    private int active = -1;

    private CheckpointTracker(double startX, double startY,
                              double playerWidth, double playerHeight) {
        this.startX = startX;
        this.startY = startY;
        this.playerWidth = playerWidth;
        this.playerHeight = playerHeight;
    }

    public static CheckpointTracker build(List<PlatformerTile> tiles, double levelWidth,
                                          double spacing, double playerWidth,
                                          double playerHeight, double startX, double startY) {
        CheckpointTracker tracker = new CheckpointTracker(startX, startY, playerWidth, playerHeight);
        if (spacing <= 0) return tracker;
        for (double base = spacing; base < levelWidth - 1500; base += spacing) {
            for (double shift = 0; shift <= 1200; shift += 40) {
                double cx = base + shift;
                double ground = flatGroundAt(tiles, cx, playerWidth + 40);
                if (Double.isNaN(ground)) continue;
                double top = ground - playerHeight - 1;
                if (blocked(tiles, cx - playerWidth / 2 - 24, top,
                        playerWidth + 48, playerHeight)) continue;
                tracker.points.add(new Checkpoint(cx, ground));
                break;
            }
        }
        return tracker;
    }

    private static double flatGroundAt(List<PlatformerTile> tiles, double centerX, double span) {
        double left = Double.NaN;
        double right = Double.NaN;
        for (PlatformerTile tile : tiles) {
            if (tile.kind() != PlatformerTile.Kind.GROUND) continue;
            if (centerX - span / 2 >= tile.x() && centerX - span / 2 <= tile.x() + tile.width()) {
                left = tile.y();
            }
            if (centerX + span / 2 >= tile.x() && centerX + span / 2 <= tile.x() + tile.width()) {
                right = tile.y();
            }
        }
        if (Double.isNaN(left) || Double.isNaN(right) || Math.abs(left - right) > 0.5) {
            return Double.NaN;
        }
        return left;
    }

    private static boolean blocked(List<PlatformerTile> tiles, double x, double y,
                                   double width, double height) {
        for (PlatformerTile tile : tiles) {
            if (x < tile.x() + tile.width() && x + width > tile.x()
                    && y < tile.y() + tile.height() && y + height > tile.y()) return true;
        }
        return false;
    }

    public boolean update(double playerCenterX) {
        boolean advanced = false;
        while (active + 1 < points.size() && playerCenterX >= points.get(active + 1).x()) {
            active++;
            advanced = true;
        }
        return advanced;
    }

    public double[] respawnPosition() {
        if (active < 0) return new double[]{startX, startY};
        Checkpoint checkpoint = points.get(active);
        return new double[]{checkpoint.x() - playerWidth / 2,
                checkpoint.groundY() - playerHeight - 1};
    }

    public int activeIndex() { return active; }
    public int count() { return points.size(); }
    public Checkpoint get(int index) { return points.get(index); }
    public List<Checkpoint> all() { return List.copyOf(points); }
}