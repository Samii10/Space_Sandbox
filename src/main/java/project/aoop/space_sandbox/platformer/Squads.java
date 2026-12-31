package project.aoop.space_sandbox.platformer;

import java.util.ArrayList;
import java.util.List;

/** Groups sorted spawn candidates into squads separated by calmer stretches. */
public final class Squads {

    private Squads() {}

    /** Returns the requested candidates grouped into slices, or null if too few are available. */
    public static <T> List<T> select(List<T> sortedCandidates, int count, int squadSize) {
        if (count <= 0) return List.of();
        int n = sortedCandidates.size();
        if (squadSize < 2 || n < count) return null;
        int squads = (int) Math.ceil(count / (double) squadSize);
        int base = count / squads;
        int extra = count % squads;
        double stride = (double) n / squads;
        List<T> picked = new ArrayList<>(count);
        for (int i = 0; i < squads; i++) {
            int size = base + (i < extra ? 1 : 0);
            int sliceStart = (int) Math.floor(i * stride);
            int sliceEnd = i == squads - 1 ? n : (int) Math.floor((i + 1) * stride);
            if (sliceEnd - sliceStart < size) return null;
            int start = sliceStart + (sliceEnd - sliceStart - size) / 2;
            for (int k = 0; k < size; k++) picked.add(sortedCandidates.get(start + k));
        }
        return picked;
    }
}