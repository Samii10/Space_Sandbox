package project.aoop.space_sandbox.platformer;

import project.aoop.space_sandbox.config.PhysicsConfig;
import org.springframework.stereotype.Component;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Generates deterministic Metal Slug-style courses from biome seeds.
 */
@Component
public class SeededLevelGenerator implements LevelGenerator {

    private static final double HEIGHT = PhysicsConfig.PLATFORMER_LEVEL_HEIGHT;
    private static final double SECTION_LENGTH = 900.0;
    private static final double PLATFORM_HEIGHT = 24.0;
    private static final double MAX_GROUND_STEP = 32.0;
    private static final double LEDGE_WIDTH = 180.0;
    private static final double SET_PIECE_GAP = 110.0;
    private static final double EXIT_WIDTH = 52.0;
    private static final double EXIT_HEIGHT = 104.0;

    private final Map<String, GeneratedLevel> cache = new HashMap<>();

    @Override
    public GeneratedLevel generate(Biome biome) {
        GeneratedLevel cached = cache.get(biome.name());
        if (cached != null) return cached;

        Random random = new Random(biome.levelSeed());
        List<PlatformerTile> tiles = new ArrayList<>();
        List<PlatformerDecoration> decorations = new ArrayList<>();
        double levelWidth = PhysicsConfig.platformerLevelLengthForPlanet(
                biome.name());
        double currentGroundY = 584.0;

        double cursor = 0;
        int section = 0;
        while (cursor < levelWidth) {
            double remaining = levelWidth - cursor;
            double sectionWidth = Math.min(SECTION_LENGTH, remaining);

            int stepChoice = random.nextInt(3) - 1;
            if ("Earth".equals(biome.name())) stepChoice = 0;   // flat ground for the ruins scene
            if ("Mars".equals(biome.name())) stepChoice = 0;    // flat ground for the outpost scene
            if ("Venus".equals(biome.name())) stepChoice = 0;   // flat ground for the refinery scene
            if ("Mercury".equals(biome.name())) stepChoice = 0; // flat crust for the solar stations
            if ("Uranus".equals(biome.name())) stepChoice = 0;  // flat decks for the listening posts
            double nextGroundY = currentGroundY + stepChoice * 16;
            nextGroundY = Math.max(484.0, Math.min(584.0, nextGroundY));
            if (Math.abs(nextGroundY - currentGroundY) > MAX_GROUND_STEP) {
                nextGroundY = currentGroundY
                        + Math.signum(nextGroundY - currentGroundY)
                        * MAX_GROUND_STEP;
            }

            tiles.add(new PlatformerTile(
                    cursor, nextGroundY, sectionWidth,
                    HEIGHT - nextGroundY,
                    PlatformerTile.Kind.GROUND));

            int setPiece = random.nextInt(8);
            addSetPiece(setPiece, cursor, sectionWidth,
                    currentGroundY, nextGroundY, biome,
                    tiles, decorations, random);

            cursor += sectionWidth;
            currentGroundY = nextGroundY;
            section++;
        }

        for (int i = 0; i < tiles.size(); i++) {
            PlatformerTile tile = tiles.get(i);
            if (tile.kind() != PlatformerTile.Kind.PLATFORM) continue;
            double clampedX = Math.max(0,
                    Math.min(levelWidth - tile.width(), tile.x()));
            if (clampedX != tile.x()) {
                tiles.set(i, new PlatformerTile(
                        clampedX, tile.y(), tile.width(), tile.height(),
                        tile.kind(), tile.supported()));
            }
        }

        double exitX = levelWidth - EXIT_WIDTH - 120;
        double exitGroundY = groundSurfaceAt(exitX, tiles);
        ExitPortal exitPortal = new ExitPortal(
                exitX, exitGroundY - EXIT_HEIGHT,
                EXIT_WIDTH, EXIT_HEIGHT);
        if ("Venus".equals(biome.name())) {
            addAcidPits(tiles, levelWidth, exitPortal, PIT_STARTS);
        }
        if ("Uranus".equals(biome.name())) {
            addAcidPits(tiles, levelWidth, exitPortal, URANUS_GAP_STARTS);
        }
        if ("Mars".equals(biome.name()) || "Venus".equals(biome.name())
                || "Uranus".equals(biome.name())
                || "Mercury".equals(biome.name())) {
            addGroundObstacles(tiles, levelWidth, exitPortal);
        }

        for (int i = 0; i < decorations.size(); i++) {
            PlatformerDecoration decoration = decorations.get(i);
            double anchoredX = Math.max(0,
                    Math.min(levelWidth, decoration.x()));
            double anchoredY = surfaceTopAt(anchoredX, tiles);
            decorations.set(i, new PlatformerDecoration(
                    decoration.kind(), anchoredX, anchoredY,
                    decoration.scale(), decoration.parallax()));
        }

        GeneratedLevel level = new GeneratedLevel(
                levelWidth, HEIGHT, tiles, decorations, exitPortal);
        List<String> failures = LevelReachabilityRules.validate(level);
        if (!failures.isEmpty()) {
            throw new IllegalStateException(
                    "Unreachable " + biome.name() + " level: "
                            + String.join("; ", failures));
        }

        cache.put(biome.name(), level);
        return level;
    }

    private void addSetPiece(int setPiece,
                             double sectionX, double sectionWidth,
                             double previousGroundY, double groundY,
                             Biome biome,
                             List<PlatformerTile> tiles,
                             List<PlatformerDecoration> decorations,
                             Random random) {
        double pad = Math.min(190, sectionWidth * 0.18);
        double center = sectionX + sectionWidth * 0.58;

        switch (setPiece) {
            case 0 -> ruinedWall(sectionX + pad, groundY,
                    sectionWidth, biome, tiles, decorations);
            case 1 -> crateStacks(center, groundY,
                    biome, tiles, decorations);
            case 2 -> bridgeSegment(sectionX + pad, groundY,
                    sectionWidth, biome, tiles, decorations);
            case 3 -> stairsToPlateau(sectionX + pad, groundY,
                    sectionWidth, biome, tiles, decorations);
            case 4 -> bunkerTower(center, groundY,
                    biome, tiles, decorations);
            case 5 -> rockShelfPair(sectionX + pad, groundY,
                    sectionWidth, biome, tiles, decorations);
            case 6 -> ledgeStaircase(sectionX + pad, groundY,
                    sectionWidth, biome, tiles, decorations);
            default -> archRun(sectionX + pad, groundY,
                    sectionWidth, biome, tiles, decorations);
        }
        addGroundProps(sectionX, sectionWidth, groundY,
                biome, tiles, decorations, random);
    }

    private void ruinedWall(double x, double groundY, double sectionWidth,
                            Biome biome, List<PlatformerTile> tiles,
                            List<PlatformerDecoration> decorations) {
        double ledgeY = groundY - 58;
        tiles.add(new PlatformerTile(x, ledgeY, 150, PLATFORM_HEIGHT,
                PlatformerTile.Kind.PLATFORM));
        tiles.add(new PlatformerTile(x + 150, ledgeY - 58, 150,
                PLATFORM_HEIGHT, PlatformerTile.Kind.PLATFORM));
    }

    private void crateStacks(double center, double groundY,
                             Biome biome, List<PlatformerTile> tiles,
                             List<PlatformerDecoration> decorations) {
        tiles.add(new PlatformerTile(center - 180, groundY - 48, 120,
                PLATFORM_HEIGHT, PlatformerTile.Kind.PLATFORM));
        tiles.add(new PlatformerTile(center - 30, groundY - 96, 120,
                PLATFORM_HEIGHT, PlatformerTile.Kind.PLATFORM));
    }

    private void bridgeSegment(double x, double groundY, double sectionWidth,
                               Biome biome, List<PlatformerTile> tiles,
                               List<PlatformerDecoration> decorations) {
        double bridgeY = groundY - 48;
        tiles.add(new PlatformerTile(x, bridgeY, 260,
                PLATFORM_HEIGHT, PlatformerTile.Kind.PLATFORM));
    }

    private void stairsToPlateau(double x, double groundY, double sectionWidth,
                                 Biome biome, List<PlatformerTile> tiles,
                                 List<PlatformerDecoration> decorations) {
        for (int i = 0; i < 3; i++) {
            tiles.add(new PlatformerTile(
                    x + i * 110, groundY - 36 - i * 34,
                    170, PLATFORM_HEIGHT, PlatformerTile.Kind.PLATFORM));
        }
    }

    private void bunkerTower(double center, double groundY,
                             Biome biome, List<PlatformerTile> tiles,
                             List<PlatformerDecoration> decorations) {
        tiles.add(new PlatformerTile(center - 120, groundY - 58, 240,
                PLATFORM_HEIGHT, PlatformerTile.Kind.PLATFORM));
        tiles.add(new PlatformerTile(center - 60, groundY - 116, 160,
                PLATFORM_HEIGHT, PlatformerTile.Kind.PLATFORM));
    }

    private void rockShelfPair(double x, double groundY, double sectionWidth,
                               Biome biome, List<PlatformerTile> tiles,
                               List<PlatformerDecoration> decorations) {
        tiles.add(new PlatformerTile(x, groundY - 52, 200,
                PLATFORM_HEIGHT, PlatformerTile.Kind.PLATFORM));
        tiles.add(new PlatformerTile(x + 230, groundY - 104, 200,
                PLATFORM_HEIGHT, PlatformerTile.Kind.PLATFORM));
    }

    private void ledgeStaircase(double x, double groundY, double sectionWidth,
                                Biome biome, List<PlatformerTile> tiles,
                                List<PlatformerDecoration> decorations) {
        for (int i = 0; i < 4; i++) {
            tiles.add(new PlatformerTile(
                    x + i * 115, groundY - 34 - i * 34,
                    LEDGE_WIDTH, PLATFORM_HEIGHT,
                    PlatformerTile.Kind.PLATFORM));
        }
    }

    private void archRun(double x, double groundY, double sectionWidth,
                         Biome biome, List<PlatformerTile> tiles,
                         List<PlatformerDecoration> decorations) {
        tiles.add(new PlatformerTile(x, groundY - 52, 180,
                PLATFORM_HEIGHT, PlatformerTile.Kind.PLATFORM));
        tiles.add(new PlatformerTile(x + 210, groundY - 52, 180,
                PLATFORM_HEIGHT, PlatformerTile.Kind.PLATFORM));
    }

    private void addGroundProps(double sectionX, double sectionWidth,
                                double groundY, Biome biome,
                                List<PlatformerTile> tiles,
                                List<PlatformerDecoration> decorations,
                                Random random) {
        double firstX = sectionX + sectionWidth * 0.20;
        double secondX = sectionX + sectionWidth * 0.72;
        double thirdX = sectionX + sectionWidth * 0.88;

        String primary = switch (biome.name()) {
            case "Earth" -> "tree";
            case "Venus" -> "crystal";
            case "Mercury" -> "rock";
            case "Mars" -> "rock";
            case "Jupiter" -> "wreck";
            case "Saturn" -> "ring-rock";
            case "Uranus" -> "ice";
            case "Neptune" -> "crystal";
            default -> "rock";
        };
        String secondary = switch (biome.name()) {
            case "Earth" -> "flower";
            case "Venus" -> "bush";
            case "Mercury" -> "dust-rock";
            case "Mars" -> "bush";
            case "Jupiter" -> "crate";
            case "Saturn" -> "bush";
            case "Uranus" -> "moss";
            case "Neptune" -> "vine";
            default -> "rock";
        };

        decorations.add(new PlatformerDecoration(
                themeName(biome, primary), firstX,
                surfaceTopAt(firstX, tiles),
                0.8 + random.nextDouble() * 0.35,
                biome.parallaxNear()));
        decorations.add(new PlatformerDecoration(
                themeName(biome, secondary), secondX,
                surfaceTopAt(secondX, tiles),
                0.7 + random.nextDouble() * 0.30,
                biome.parallaxNear()));
        if (random.nextBoolean()) {
            decorations.add(new PlatformerDecoration(
                    themeName(biome, "rock"), thirdX,
                    surfaceTopAt(thirdX, tiles),
                    0.55 + random.nextDouble() * 0.25,
                    biome.parallaxFar()));
        }
    }

    // Acid pools line up with the Venus backdrop: its art repeats every
    // 1344 * groundY / 500 = 1570 units and the refineries leave these gaps free.
    private static final double PIT_PERIOD = 1570.0;
    private static final double[] PIT_STARTS = {397.0, 1069.0};
    private static final double PIT_WIDTH = 131.0;
    // Uranus uses the same period; its gaps sit between the floating islands.
    private static final double[] URANUS_GAP_STARTS = {830.0, 1215.0};

    /** Cuts acid pits into the ground; a pit that breaks reachability is dropped. */
    private void addAcidPits(List<PlatformerTile> tiles, double levelWidth,
                             ExitPortal exitPortal, double[] starts) {
        for (double base = 0; base < levelWidth; base += PIT_PERIOD) {
            for (double start : starts) {
                double gx = base + start;
                if (gx < 300 || gx + PIT_WIDTH > levelWidth - 320) continue;
                List<PlatformerTile> before = new ArrayList<>(tiles);
                carveGround(tiles, gx, PIT_WIDTH);
                GeneratedLevel trial = new GeneratedLevel(levelWidth, HEIGHT,
                        tiles, new ArrayList<>(), exitPortal);
                if (!LevelReachabilityRules.validate(trial).isEmpty()) {
                    tiles.clear();
                    tiles.addAll(before);
                }
            }
        }
    }

    private void carveGround(List<PlatformerTile> tiles, double gx, double width) {
        double end = gx + width;
        List<PlatformerTile> result = new ArrayList<>();
        for (PlatformerTile tile : tiles) {
            double right = tile.x() + tile.width();
            boolean hit = tile.kind() == PlatformerTile.Kind.GROUND
                    && tile.x() < end && right > gx;
            if (!hit) {
                result.add(tile);
                continue;
            }
            if (gx - tile.x() > 1) {
                result.add(new PlatformerTile(tile.x(), tile.y(), gx - tile.x(),
                        tile.height(), PlatformerTile.Kind.GROUND));
            }
            if (right - end > 1) {
                result.add(new PlatformerTile(end, tile.y(), right - end,
                        tile.height(), PlatformerTile.Kind.GROUND));
            }
        }
        tiles.clear();
        tiles.addAll(result);
    }

    /** Low obstacles on the ground, spaced out and clear of ledges and pits. */
    private void addGroundObstacles(List<PlatformerTile> tiles,
                                    double levelWidth, ExitPortal exitPortal) {
        double width = 64;
        double height = 34;
        double nextAllowed = 420;
        for (double x = 420; x < levelWidth - 400; x += 10) {
            if (x < nextAllowed || !isClear(x, width, tiles)) continue;
            tiles.add(new PlatformerTile(x, groundSurfaceAt(x, tiles) - height,
                    width, height, PlatformerTile.Kind.PLATFORM));
            GeneratedLevel trial = new GeneratedLevel(levelWidth, HEIGHT,
                    tiles, new ArrayList<>(), exitPortal);
            if (!LevelReachabilityRules.validate(trial).isEmpty()) {
                tiles.remove(tiles.size() - 1);
                continue;
            }
            nextAllowed = x + 520;
        }
    }

    private boolean isClear(double x, double width, List<PlatformerTile> tiles) {
        boolean solid = false;
        for (PlatformerTile tile : tiles) {
            if (tile.kind() == PlatformerTile.Kind.GROUND
                    && x - 40 >= tile.x()
                    && x + width + 40 <= tile.x() + tile.width()) {
                solid = true;
            }
        }
        if (!solid) return false;
        double ground = groundSurfaceAt(x, tiles);
        for (PlatformerTile tile : tiles) {
            if (tile.kind() == PlatformerTile.Kind.PLATFORM
                    && tile.y() > ground - 130
                    && x < tile.x() + tile.width() + 40
                    && x + width + 40 > tile.x()) {
                return false;
            }
        }
        return true;
    }

    private String setPieceName(int setPiece) {
        return switch (setPiece) {
            case 0 -> "ruined-wall";
            case 1 -> "crate-stack";
            case 2 -> "bridge";
            case 3 -> "plateau-stairs";
            case 4 -> "bunker";
            case 5 -> "rock-shelf";
            case 6 -> "ledge-staircase";
            default -> "arch-run";
        };
    }

    private String themeName(Biome biome, String kind) {
        return switch (biome.name()) {
            case "Earth" -> "ruin-" + kind;
            case "Venus" -> "volcanic-" + kind;
            case "Mercury" -> "dust-" + kind;
            case "Mars" -> "redrock-" + kind;
            case "Jupiter" -> "storm-metal-" + kind;
            case "Saturn" -> "ring-metal-" + kind;
            case "Uranus" -> "ice-ruin-" + kind;
            case "Neptune" -> "deep-sea-" + kind;
            default -> kind;
        };
    }

    private double groundSurfaceAt(double x, List<PlatformerTile> tiles) {
        double surface = 584.0;
        for (PlatformerTile tile : tiles) {
            if (tile.kind() == PlatformerTile.Kind.GROUND
                    && x >= tile.x()
                    && x <= tile.x() + tile.width()) {
                surface = tile.y();
            }
        }
        return surface;
    }

    private double surfaceTopAt(double x, List<PlatformerTile> tiles) {
        double surface = Double.MAX_VALUE;
        for (PlatformerTile tile : tiles) {
            if (tile.kind() == PlatformerTile.Kind.GROUND
                    || tile.kind() == PlatformerTile.Kind.PLATFORM) {
                if (x >= tile.x() && x <= tile.x() + tile.width()) {
                    surface = Math.min(surface, tile.y());
                }
            }
        }
        return surface == Double.MAX_VALUE ? 584.0 : surface;
    }

    public int getCachedLevelCount() {
        return cache.size();
    }
}