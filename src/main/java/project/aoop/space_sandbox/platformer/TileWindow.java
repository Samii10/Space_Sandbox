package project.aoop.space_sandbox.platformer;

import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

/** Sorted tile index used to query only the world region needed for simulation. */
public final class TileWindow {

    private final PlatformerTile[] tiles;
    private final double[] prefixMaxRight;

    public TileWindow(List<PlatformerTile> source) {
        tiles = source.toArray(new PlatformerTile[0]);
        Arrays.sort(tiles, Comparator.comparingDouble(PlatformerTile::x));
        prefixMaxRight = new double[tiles.length];
        double max = Double.NEGATIVE_INFINITY;
        for (int i = 0; i < tiles.length; i++) {
            max = Math.max(max, tiles[i].x() + tiles[i].width());
            prefixMaxRight[i] = max;
        }
    }

    public int size() { return tiles.length; }

    /** Fills {@code out} with tiles intersecting the horizontal range [left, right]. */
    public void query(double left, double right, List<PlatformerTile> out) {
        out.clear();
        if (tiles.length == 0 || right < left) return;
        int lo = 0;
        int hi = tiles.length;
        while (lo < hi) {
            int mid = (lo + hi) >>> 1;
            if (prefixMaxRight[mid] >= left) hi = mid;
            else lo = mid + 1;
        }
        for (int i = lo; i < tiles.length && tiles[i].x() <= right; i++) {
            PlatformerTile tile = tiles[i];
            if (tile.x() + tile.width() >= left) out.add(tile);
        }
    }
}