package project.aoop.space_sandbox.render;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Random;
import java.util.function.Consumer;
import javafx.scene.SnapshotParameters;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.Image;
import javafx.scene.image.WritableImage;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.RadialGradient;
import javafx.scene.paint.Stop;
import javafx.scene.shape.StrokeLineCap;
import org.springframework.stereotype.Component;
import project.aoop.space_sandbox.engine.PlatformerState;
import project.aoop.space_sandbox.platformer.BiomeTheme;
import project.aoop.space_sandbox.platformer.PlatformerTile;

/**
 * Renders terrain for every biome from shared theme data.
 * Earth, Mars and Venus have their own day/night artwork.
 */
@Component
public class TerrainPainter {

    private static final double BRICK_WIDTH = 32;
    private static final double BRICK_HEIGHT = 18;
    private static final double TUFT_SPACING = 54;
    private static final double HANGING_HEIGHT = 22;

    /** Ground with an explicit night factor, so cached chunks never change. */
    public void paintGround(GraphicsContext gc, double x, double y,
                            double width, double viewHeight,
                            BiomeTheme theme, double night) {
        gc.save();
        double bottom = viewHeight + 800;
        if ("Venus".equals(theme.name())) {
            paintVenusSoil(gc, x, y, width, viewHeight, night);
            gc.restore();
            return;
        }
        if ("Mercury".equals(theme.name())) {
            paintMercurySoil(gc, x, y, width, viewHeight, night);
            gc.restore();
            return;
        }
        if ("Uranus".equals(theme.name())) {
            paintUranusDeck(gc, x, y, width, night);
            gc.restore();
            return;
        }
        if ("Mars".equals(theme.name())) {
            paintMarsSoil(gc, x, y, width, viewHeight, night);
            gc.restore();
            return;
        }
        if ("Earth".equals(theme.name())) {
            paintEarthSoil(gc, x, y, width, bottom - y, night);
            paintEarthGrass(gc, x, y, width, night);
            gc.restore();
            return;
        }

        gc.setFill(theme.surface());
        gc.fillRect(x, y, width, bottom - y);
        gc.setFill(theme.surface());
        gc.fillRect(x, y, width, theme.topStripHeight());
        gc.setFill(theme.highlight());
        gc.fillRect(x, y + 1, width, 3);

        gc.setFill(theme.soilLight());
        gc.fillRect(x, y + theme.topStripHeight(), width, 34);
        gc.setFill(theme.soilDark());
        gc.fillRect(x, y + theme.topStripHeight() + 34,
                width, 90);
        gc.setFill(theme.stone());
        gc.fillRect(x, y + theme.topStripHeight() + 124,
                width, bottom - y - theme.topStripHeight() - 124);
        gc.setFill(theme.bedrock());
        gc.fillRect(x, bottom - 180, width, 180);

        paintBrickRows(gc, x, y, width, bottom, theme);
        paintTufts(gc, x, y, width, theme);
        gc.restore();
    }

    private void paintBrickRows(GraphicsContext gc, double x, double y,
                                double width, double bottom,
                                BiomeTheme theme) {
        Random random = new Random((long) (x * 0.31 + y * 0.17));
        for (double rowY = y + theme.topStripHeight() + BRICK_HEIGHT;
             rowY < bottom;
             rowY += BRICK_HEIGHT) {
            int row = (int) ((rowY - y) / BRICK_HEIGHT);
            double offset = (row % 2) == 0 ? 0 : BRICK_WIDTH * 0.5;
            for (double brickX = x - offset;
                 brickX < x + width;
                 brickX += BRICK_WIDTH) {
                gc.setStroke(theme.highlight().deriveColor(
                        0, 1, 1, 0.12));
                gc.setLineWidth(1);
                gc.strokeRect(brickX, rowY,
                        BRICK_WIDTH - 2, BRICK_HEIGHT - 2);
                if (random.nextInt(11) == 0) {
                    gc.setFill(theme.bedrock().deriveColor(
                            0, 1, 1, 0.18));
                    gc.fillRect(brickX + 7, rowY + 5, 5, 3);
                }
            }
        }
    }

    private void paintTufts(GraphicsContext gc, double x, double y,
                            double width, BiomeTheme theme) {
        Random random = new Random((long) (x * 0.73 + y * 0.29));
        gc.setFill(theme.highlight());
        for (double tx = x; tx < x + width; tx += TUFT_SPACING) {
            double tuftX = tx + random.nextDouble()
                    * TUFT_SPACING * 0.35;
            gc.fillRect(tuftX, y - 8, 3, 8);
            gc.fillPolygon(
                    new double[]{tuftX - 4, tuftX, tuftX + 4},
                    new double[]{y, y - 5.2, y}, 3);
        }
    }

    public void paintChunkyPlatform(GraphicsContext gc, double x, double y,
                                    double width, BiomeTheme theme,
                                    PlatformerState state,
                                    PlatformerTile tile, double night) {
        gc.save();
        if ("Venus".equals(theme.name())) {
            if (tile.height() > VENUS_DECK_HEIGHT) {
                paintVenusObstacle(gc, x, y, width, tile, night);
            } else {
                paintVenusDeck(gc, x, y, width, tile, findSurfaceBelow(
                        state, tile.x() + tile.width() * 0.5, y), night);
            }
            gc.restore();
            return;
        }
        if ("Mercury".equals(theme.name())) {
            if (tile.height() > MC_DECK_HEIGHT) {
                paintMercuryObstacle(gc, x, y, width, tile, night);
            } else {
                paintMercuryDeck(gc, x, y, width, tile, state, findSurfaceBelow(
                        state, tile.x() + tile.width() * 0.5, y), night);
            }
            gc.restore();
            return;
        }
        if ("Uranus".equals(theme.name())) {
            if (tile.height() > U_DECK_HEIGHT) {
                paintUranusObstacle(gc, x, y, width, tile, night);
            } else {
                paintUranusLedge(gc, x, y, width, tile, night);
            }
            gc.restore();
            return;
        }
        if ("Mars".equals(theme.name())) {
            if (tile.height() > MARS_DECK_HEIGHT) {
                paintMarsObstacle(gc, x, y, width, tile, night);
            } else {
                double below = findSurfaceBelow(
                        state, tile.x() + tile.width() * 0.5, y);
                paintOutpostDeck(gc, x, y, width, tile, below, night);
            }
            gc.restore();
            return;
        }
        if ("Earth".equals(theme.name())) {
            paintRuinSlab(gc, x, y, width, tile.height(), night);
            gc.restore();
            return;
        }
        gc.setFill(theme.surface());
        gc.fillRect(x, y, width, theme.ledgeThickness());
        gc.setFill(theme.surface());
        gc.fillRect(x, y, width, theme.topStripHeight());
        gc.setFill(theme.highlight());
        gc.fillRect(x, y + theme.topStripHeight(), width, 4);

        double bodyBottom = y + theme.ledgeThickness();
        gc.setFill(theme.soilDark());
        gc.fillPolygon(
                new double[]{x + 8, x + width - 8,
                        x + width * 0.72, x + width * 0.28},
                new double[]{bodyBottom, bodyBottom,
                        bodyBottom + 18, bodyBottom + 18},
                4);

        double surfaceBelow = findSurfaceBelow(
                state, tile.x() + tile.width() * 0.5, y);
        if (surfaceBelow > bodyBottom) {
            gc.setFill(theme.stone());
            gc.fillRect(x + width * 0.42, bodyBottom,
                    width * 0.16, surfaceBelow - bodyBottom);
        }
        paintHangingDetails(gc, x, y, width, theme);
        gc.restore();
    }

    private double findSurfaceBelow(PlatformerState state,
                                    double worldX, double platformY) {
        double best = state.getLevelHeight();
        for (PlatformerTile tile : state.getTiles()) {
            if (tile.y() <= platformY + 0.001) continue;
            if (worldX >= tile.x()
                    && worldX <= tile.x() + tile.width()
                    && tile.y() < best) {
                best = tile.y();
            }
        }
        return best;
    }

    private void paintHangingDetails(GraphicsContext gc, double x, double y,
                                     double width, BiomeTheme theme) {
        Random random = new Random((long) (x * 0.61 + y * 0.43));
        gc.setStroke(theme.hanging());
        gc.setFill(theme.hanging());
        gc.setLineWidth(2);
        int count = 2 + random.nextInt(3);
        for (int i = 0; i < count; i++) {
            double detailX = x + 12
                    + random.nextDouble() * Math.max(1, width - 24);
            double detailHeight = 7
                    + random.nextDouble() * HANGING_HEIGHT;
            gc.strokeLine(detailX,
                    y + theme.ledgeThickness(),
                    detailX,
                    y + theme.ledgeThickness() + detailHeight);
        }
    }

    /** Broken concrete slab with exposed rebar, used for Earth ledges. */
    private void paintRuinSlab(GraphicsContext gc, double x, double y,
                               double width, double height, double night) {
        Color concrete = shade("#8f8d80", night);
        gc.setFill(new LinearGradient(0, y, 0, y + height, false,
                CycleMethod.NO_CYCLE,
                new Stop(0, concrete.interpolate(Color.web("#fff1d0"), 0.2)),
                new Stop(1, concrete.interpolate(Color.BLACK, 0.38))));
        gc.fillRect(x, y, width, height);
        gc.setFill(Color.web("#d8d0bb", 0.45 * (1 - night * 0.6)));
        gc.fillRect(x, y, width, 3);
        gc.setFill(Color.web("#000000", 0.30));
        gc.fillRect(x, y + height - 4, width, 4);

        // fixed seed from the slab size: identical in every cache chunk
        Random random = new Random((long) (width * 7 + height));
        for (int i = 0; i < width / 9; i++) {
            double s = 1 + random.nextDouble() * 2.5;
            gc.setFill(random.nextBoolean()
                    ? Color.web("#000000", 0.16) : Color.web("#ffffff", 0.09));
            gc.fillOval(x + random.nextDouble() * width,
                    y + 4 + random.nextDouble() * (height - 8), s, s);
        }
        gc.setStroke(Color.web("#1e1d1b", 0.65));
        gc.setLineWidth(1);
        for (int i = 0; i < 1 + width / 70; i++) {
            double cx = x + 10 + random.nextDouble() * (width - 20);
            double cy = y + 2;
            for (int k = 0; k < 3; k++) {
                double nx = cx + random.nextDouble() * 12 - 6;
                double ny = cy + 4 + random.nextDouble() * 6;
                gc.strokeLine(cx, cy, nx, Math.min(ny, y + height - 2));
                cx = nx;
                cy = ny;
            }
        }
        gc.setStroke(OUTLINE.deriveColor(0, 1, 1, 0.75));
        gc.setLineWidth(1.5);
        gc.strokeRect(x, y, width, height);

        // twisted rebar poking out of both ends
        gc.setStroke(OUTLINE);
        gc.setLineWidth(2.5);
        gc.strokeLine(x + width - 4, y + 6, x + width + 9, y - 5);
        gc.strokeLine(x + width - 4, y + 14, x + width + 6, y + 10);
        gc.strokeLine(x + 4, y + 8, x - 8, y - 4);
    }

    private void paintEarthSoil(GraphicsContext gc, double x, double y,
                                double width, double height, double night) {
        double depth = Math.min(height, 180);
        gc.setFill(shade("#2e211a", night));
        gc.fillRect(x, y, width, height);
        gc.setFill(new LinearGradient(0, y, 0, y + 180, false,
                CycleMethod.NO_CYCLE,
                new Stop(0, shade("#4a2f1d", night)),
                new Stop(0.15, shade("#7d5334", night)),
                new Stop(0.5, shade("#5b3b27", night)),
                new Stop(1, shade("#2e211a", night))));
        gc.fillRect(x, y, width, depth);

        // fixed seed and tile-relative positions: no flicker while scrolling
        Random random = new Random(91);
        for (double px = 0; px < width - 2; px += 3) {
            for (int k = 0; k < 3; k++) {
                double py = 10 + random.nextDouble() * Math.max(1, depth - 14);
                gc.setFill(random.nextBoolean()
                        ? Color.web("#000000", 0.22) : Color.web("#e8c59a", 0.13));
                double size = 1 + random.nextDouble() * 2.5;
                if (py + size <= height) gc.fillOval(x + px, y + py, size, size);
            }
        }
        for (double px = 4; px < width - 26; px += 19) {
            double py = 20 + random.nextDouble() * Math.max(1, depth - 36);
            double w = 7 + random.nextDouble() * 16;
            double h = w * (0.45 + random.nextDouble() * 0.25);
            if (py + h > height) continue;
            gc.setFill(Color.web("#000000", 0.35));
            gc.fillOval(x + px + 1.5, y + py + 2.5, w, h);
            gc.setFill(shade("#8b765f", night));
            gc.fillOval(x + px, y + py, w, h);
            gc.setFill(Color.web("#f3e2c4", 0.28 * (1 - night * 0.6)));
            gc.fillOval(x + px + w * 0.18, y + py + h * 0.1, w * 0.5, h * 0.35);
        }
    }

    private void paintEarthGrass(GraphicsContext gc, double x, double y,
                                 double width, double night) {
        gc.setFill(new LinearGradient(0, y, 0, y + 12, false,
                CycleMethod.NO_CYCLE,
                new Stop(0, shade("#77963a", night)),
                new Stop(1, shade("#2f4019", night))));
        gc.fillRect(x, y, width, 9);
        Random random = new Random(17);
        String[] greens = {"#4f6b27", "#6f8f34", "#91ab46", "#a8a558"};
        gc.setLineWidth(1.3);
        for (double tx = 1; tx < width - 1; tx += 2.2) {
            double tall = random.nextInt(18) == 0 ? 9 : 2;
            double h = tall + random.nextDouble() * 6;
            double lean = random.nextDouble() * 6 - 3;
            gc.setStroke(shade(greens[random.nextInt(greens.length)], night));
            gc.strokeLine(x + tx, y + 3, x + tx + lean, y + 3 - h);
            gc.strokeLine(x + tx, y + 4, x + tx + lean * 0.4,
                    y + 8 + random.nextDouble() * 7);
        }
    }

    private Color shade(String day, double night) {
        return Color.web(day).interpolate(Color.web("#141226"), night * 0.45);
    }

    // ---------- Mars (rusted outpost, day/night) ----------

    private static final Color MARS_LINE = Color.web("#4a1f18");

    private static Color dusk(String day, double night) {
        return Color.web(day).interpolate(Color.web("#160d18"), night * 0.42);
    }

    /** Soil layers measured from the reference art, stretched to fill the screen. */
    private void paintMarsSoil(GraphicsContext gc, double x, double y,
                               double width, double viewHeight, double night) {
        // 256 px of art; taller windows stretch it so no empty area is left
        double stretch = Math.max(0.6, Math.min(1.7, (viewHeight - y) / 256));
        double depth = (viewHeight + 800 - y) / stretch;
        boolean dark = night > 0.5;
        // one geometry for day and night, only the colours change
        double[] tops = {0, 13, 40, 70, 107, 156, 184, 216};
        String[] fills = dark
                ? new String[]{"#b4694a", "#8d4533", "#6d3229", "#491f1e",
                "#2b1214", "#67403a", "#51292a", "#2e1619"}
                : new String[]{"#f0a86c", "#d57443", "#b25532", "#85321f",
                "#54231b", "#c47c54", "#9a4c34", "#6b2b1f"};
        Color line = Color.web(dark ? "#220c10" : "#5c2418");

        gc.save();
        gc.translate(x, y);
        gc.scale(1, stretch);
        for (int i = 0; i < tops.length; i++) {
            paintStratum(gc, tops[i], width, depth - tops[i],
                    Color.web(fills[i]), i);
        }
        // seeded by tile size only, so every cache chunk draws the same soil
        Random random = new Random((long) width * 13 + 5);
        speckle(gc, random, width, 17, 38, 9, dark ? "#5d271f" : "#a9482b", 6);
        speckle(gc, random, width, 45, 68, 11, dark ? "#46191a" : "#7a2e1f", 9);
        speckle(gc, random, width, 47, 66, 45, dark ? "#9a5541" : "#dc8a57", 9);
        pills(gc, random, width, 86, dark ? "#7c3a2c" : "#b8613d");
        speckle(gc, random, width, 162, 183, 12, dark ? "#48251f" : "#8f5036", 7);
        speckle(gc, random, width, 188, 214, 11, dark ? "#2c1315" : "#5f2a1d", 9);
        pills(gc, random, width, 232, dark ? "#4f2a29" : "#8f4330");
        paintPipeGallery(gc, width, dark);
        boulders(gc, random, width, 256, depth,
                dark ? new String[]{"#371d21", "#2a151a"}
                        : new String[]{"#6b423d", "#5a3230"},
                dark ? "#190a0f" : "#2f1613");
        // bright sandy lip along the walking surface
        gc.setStroke(line);
        gc.setLineWidth(2);
        gc.strokeLine(0, 0, width, 0);
        gc.setFill(Color.web(dark ? "#d28a63" : "#f9c58b"));
        gc.fillRect(0, 1, width, 4);
        paintMarsTrench(gc, width, dark);
        gc.restore();
    }

    /** One soil layer with a wavy top edge that lines up across ground tiles. */
    private void paintStratum(GraphicsContext gc, double top, double width,
                              double height, Color fill, int layer) {
        if (height <= 0 || width <= 0) return;
        int steps = (int) Math.ceil(width / 10);
        double[] px = new double[steps + 3];
        double[] py = new double[steps + 3];
        for (int i = 0; i <= steps; i++) {
            double local = Math.min(width, i * 10);
            double turn = local * Math.PI * 2 / 900;
            px[i] = local;
            py[i] = top + (layer == 0 ? 0
                    : 3 * Math.sin(turn * (11 - layer) + layer)
                    + 1.5 * Math.sin(turn * 23 + layer * 2));
        }
        px[steps + 1] = width;
        py[steps + 1] = top + height;
        px[steps + 2] = 0;
        py[steps + 2] = top + height;
        gc.setFill(fill);
        gc.fillPolygon(px, py, px.length);
        gc.setStroke(fill.darker());
        gc.setLineWidth(1.5);
        gc.strokePolyline(px, py, steps + 1);
    }

    private void speckle(GraphicsContext gc, Random random, double width,
                         double from, double to, double spacing,
                         String color, double maxSize) {
        gc.setFill(Color.web(color));
        for (double px = 2; px < width - maxSize; px += spacing) {
            double size = 2 + random.nextDouble() * (maxSize - 2);
            double py = from + random.nextDouble() * Math.max(1, to - from - size);
            gc.fillOval(px + random.nextDouble() * 4, py, size, size * 0.85);
        }
    }

    private void pills(GraphicsContext gc, Random random, double width,
                       double top, String color) {
        gc.setFill(Color.web(color));
        for (double px = 14; px < width - 30; px += 38 + random.nextDouble() * 34) {
            double w = 8 + random.nextDouble() * 18;
            double py = top + random.nextDouble() * 18;
            gc.fillRoundRect(px, py, w, 7, 7, 7);
        }
    }

    /** Irregular rock with a lit top edge and a crease through the middle. */
    private void stone(GraphicsContext gc, double x, double y, double w,
                       double h, Color fill, Color line) {
        double[] px = {x, x + w * 0.12, x + w * 0.55, x + w * 0.9,
                x + w, x + w * 0.88, x + w * 0.2};
        double[] py = {y + h * 0.35, y + 2, y, y + 3,
                y + h * 0.6, y + h, y + h - 2};
        gc.setFill(fill);
        gc.fillPolygon(px, py, 7);
        gc.setStroke(fill.interpolate(Color.web("#ffd2a0"), 0.3));
        gc.setLineWidth(3);
        gc.strokeLine(x + w * 0.14, y + 4, x + w * 0.86, y + 5);
        gc.setStroke(line);
        gc.setLineWidth(1.5);
        gc.strokePolygon(px, py, 7);
        gc.strokeLine(x + w * 0.1, y + h * 0.55, x + w * 0.6, y + h * 0.5);
    }

    private void boulders(GraphicsContext gc, Random random, double width,
                          double top, double bottom, String[] fills, String line) {
        int row = 0;
        for (double y = top; y < Math.min(bottom, top + 560); y += 34, row++) {
            for (double px = row % 2 * -28; px < width; ) {
                double w = 52 + random.nextDouble() * 56;
                double left = Math.max(0, px);
                double wide = Math.min(width, px + w) - left;
                if (wide > 6) {
                    stone(gc, left, y + random.nextDouble() * 5, wide - 1, 34,
                            Color.web(fills[random.nextInt(fills.length)]),
                            Color.web(line));
                }
                px += w;
            }
        }
    }

    private void pipe(GraphicsContext gc, Color metal, double thickness,
                      double... points) {
        int n = points.length / 2;
        double[] px = new double[n];
        double[] py = new double[n];
        for (int i = 0; i < n; i++) {
            px[i] = points[i * 2];
            py[i] = points[i * 2 + 1];
        }
        gc.setStroke(Color.web("#24100f"));
        gc.setLineWidth(thickness + 3);
        gc.strokePolyline(px, py, n);
        gc.setStroke(metal);
        gc.setLineWidth(thickness);
        gc.strokePolyline(px, py, n);
        gc.setStroke(metal.brighter());
        gc.setLineWidth(1.5);
        gc.strokePolyline(px, py, n);
    }

    private void fitting(GraphicsContext gc, double x, double y,
                         double w, double h, Color fill) {
        gc.setFill(fill);
        gc.fillRoundRect(x, y, w, h, 3, 3);
        gc.setStroke(Color.web("#24100f"));
        gc.setLineWidth(1.5);
        gc.strokeRoundRect(x, y, w, h, 3, 3);
    }

    /** A long service tunnel with pipes. */
    private void paintPipeGallery(GraphicsContext gc, double width, boolean dark) {
        Color metal = Color.web(dark ? "#4d383b" : "#8c5c4c");
        pipe(gc, metal, 10, 0, 132, width, 132);
        if (width < 600) return;
        pipe(gc, metal, 9, 330, 132, 362, 132, 392, 112);
        pipe(gc, metal, 5, 390, 130, 440, 130, 448, 112);
        pipe(gc, metal, 5, 170, 132, 170, 156);
        fitting(gc, 48, 114, 58, 40, metal);
        for (double px : new double[]{145, 292, 344, 560, 720}) {
            fitting(gc, px, 124, 8, 16, metal);
        }
    }

    /** Excavated trench with pipes, just under the surface. */
    private void paintMarsTrench(GraphicsContext gc, double width, boolean dark) {
        if (width < 880) return;
        Color hole = Color.web(dark ? "#2b0f10" : "#59231a");
        Color metal = Color.web(dark ? "#553c3b" : "#93604c");
        gc.setFill(hole);
        gc.fillPolygon(
                new double[]{480, 508, 512, 634, 638, 662, 660, 828, 832, 872,
                        866, 848, 500, 482},
                new double[]{1, 1, 50, 50, 1, 1, 48, 48, 1, 1,
                        70, 90, 90, 72}, 14);
        pipe(gc, metal, 10, 494, 4, 494, 62, 508, 72, 838, 72, 852, 60, 852, 4);
        pipe(gc, metal, 9, 646, 4, 646, 58, 660, 70, 700, 72);
        pipe(gc, metal, 6, 508, 84, 836, 84);
        fitting(gc, 570, 62, 14, 28, metal);
        fitting(gc, 782, 62, 24, 28, metal);
        fitting(gc, 486, 22, 16, 7, metal);
        fitting(gc, 844, 22, 16, 7, metal);
    }

    private static final double MARS_DECK_HEIGHT = 24;

    /** Crates, fuel drums or a rock pile standing on the ground. */
    private void paintMarsObstacle(GraphicsContext gc, double x, double y,
                                   double width, PlatformerTile tile,
                                   double night) {
        double h = tile.height();
        double half = width / 2;
        int style = Math.floorMod((int) (tile.x() / 100), 3);
        if (style == 0) {
            for (int i = 0; i < 2; i++) {
                double left = x + i * half;
                box(gc, left, y, half, h, dusk("#b5653a", night));
                box(gc, left + 4, y + 4, half - 8, h - 8, dusk("#c97b46", night));
                gc.setStroke(MARS_LINE);
                gc.setLineWidth(3);
                gc.strokeLine(left + 5, y + 5, left + half - 5, y + h - 5);
                gc.strokeLine(left + half - 5, y + 5, left + 5, y + h - 5);
            }
        } else if (style == 1) {
            for (int i = 0; i < 2; i++) {
                double left = x + i * half + 1;
                box(gc, left, y, half - 2, h, dusk("#a8432f", night));
                box(gc, left - 1, y + 6, half, 4, dusk("#6d5450", night));
                box(gc, left - 1, y + h - 10, half, 4, dusk("#6d5450", night));
                box(gc, left + 3, y + h / 2 - 5, half - 8, 10, dusk("#f2bd45", night));
            }
        } else {
            part(gc, dusk("#a75a3a", night), x, y + h, x + 2, y + h * 0.4,
                    x + width * 0.2, y, x + width * 0.55, y + 4,
                    x + width * 0.8, y, x + width, y + h * 0.45, x + width, y + h);
            part(gc, dusk("#c2744a", night), x + width * 0.2, y,
                    x + width * 0.55, y + 4, x + width * 0.42, y + h * 0.5,
                    x + width * 0.12, y + h * 0.42);
        }
        // hazard stripe so the obstacle is easy to read
        gc.setFill(dusk("#ffd45c", night));
        for (double sx = x + 4; sx < x + width - 8; sx += 14) {
            gc.fillPolygon(new double[]{sx, sx + 7, sx + 11, sx + 4},
                    new double[]{y + 1, y + 1, y + 5, y + 5}, 4);
        }
        if (night > 0.5) marsLamp(gc, x + half, y - 4, "#ff5148");
    }

    /** Rusted metal deck on truss legs with equipment on top. */
    private void paintOutpostDeck(GraphicsContext gc, double x, double y,
                                  double width, PlatformerTile tile,
                                  double surfaceBelow, double night) {
        Color rust = dusk("#a9482f", night);
        Color steel = dusk("#7c3f31", night);
        double deck = tile.height();
        double bodyBottom = y + deck;

        // two lattice legs down to whatever is below
        if (surfaceBelow > bodyBottom) {
            for (double legX : new double[]{x + width * 0.24, x + width * 0.70}) {
                gc.setStroke(MARS_LINE);
                gc.setLineWidth(3.5);
                gc.strokeLine(legX, bodyBottom, legX, surfaceBelow);
                gc.strokeLine(legX + 14, bodyBottom, legX + 14, surfaceBelow);
                gc.setStroke(steel);
                gc.setLineWidth(2);
                for (double ly = bodyBottom; ly < surfaceBelow - 4; ly += 15) {
                    double next = Math.min(surfaceBelow, ly + 15);
                    gc.strokeLine(legX, ly, legX + 14, next);
                    gc.strokeLine(legX + 14, ly, legX, next);
                    gc.strokeLine(legX, ly, legX + 14, ly);
                }
                part(gc, steel, legX - 6, surfaceBelow, legX - 1, surfaceBelow - 8,
                        legX + 15, surfaceBelow - 8, legX + 20, surfaceBelow);
                part(gc, steel, legX - 7, bodyBottom, legX + 21, bodyBottom,
                        legX + 14, bodyBottom + 9, legX, bodyBottom + 9);
            }
        }

        // equipment, picked from the tile position so it never changes
        int style = Math.floorMod((int) (tile.x() / 10 + tile.y()), 3);
        if (style == 0) {
            solarPanel(gc, x + 16, y, night);
            vents(gc, x + width - 36, y, night);
        } else if (style == 1) {
            dish(gc, x + width * 0.3, y, night);
            solarPanel(gc, x + width - 66, y, night);
            solarPanel(gc, x + width - 34, y, night);
        } else {
            vents(gc, x + 20, y, night);
        }

        box(gc, x, y, width, deck * 0.34, dusk("#c25c3a", night));
        box(gc, x + 7, y + deck * 0.34, width - 14, deck * 0.66, rust);
        gc.setFill(Color.web("#ffc18f", 0.45 * (1 - night * 0.6)));
        gc.fillRect(x + 2, y + 1, width - 4, 2);
        box(gc, x + width * 0.5 - 18, y + deck * 0.5, 36, 5, dusk("#6d5450", night));
        gc.setFill(MARS_LINE);
        for (double bx = x + 14; bx < x + width - 10; bx += 22) {
            gc.fillOval(bx, y + 3, 2.5, 2.5);
        }

        if (night > 0.5) {
            String[] lamps = {"#ffd45c", "#ffb347", "#6fe8ff"};
            for (int i = 0; i < 3; i++) {
                marsLamp(gc, x + 16 + i * 11, y + deck * 0.65, lamps[i]);
                marsLamp(gc, x + width - 20 - i * 11, y + deck * 0.65, lamps[i]);
            }
            double reach = Math.min(70, surfaceBelow - bodyBottom);
            if (reach > 0) {
                for (double lx : new double[]{x + 18, x + width - 18}) {
                    gc.setFill(new LinearGradient(0, bodyBottom, 0, bodyBottom + reach,
                            false, CycleMethod.NO_CYCLE,
                            new Stop(0, Color.web("#ffe3a3", 0.34)),
                            new Stop(1, Color.web("#ffe3a3", 0))));
                    gc.fillPolygon(new double[]{lx - 5, lx + 5, lx + 18, lx - 18},
                            new double[]{bodyBottom, bodyBottom,
                                    bodyBottom + reach, bodyBottom + reach}, 4);
                }
            }
        }
    }

    private static void box(GraphicsContext gc, double x, double y,
                            double w, double h, Color fill) {
        gc.setFill(fill);
        gc.fillRect(x, y, w, h);
        gc.setStroke(MARS_LINE);
        gc.setLineWidth(1.5);
        gc.strokeRect(x, y, w, h);
    }

    private static void marsLamp(GraphicsContext gc, double x, double y, String color) {
        glow(gc, x, y, 9, Color.web(color, 0.7));
        gc.setFill(Color.web(color));
        gc.fillOval(x - 2.5, y - 2.5, 5, 5);
    }

    private void solarPanel(GraphicsContext gc, double x, double y, double night) {
        gc.setStroke(MARS_LINE);
        gc.setLineWidth(3);
        gc.strokeLine(x + 12, y, x + 12, y - 10);
        double[] px = {x, x + 22, x + 30, x + 8};
        double[] py = {y - 8, y - 8, y - 30, y - 30};
        gc.setFill(dusk("#4d6f99", night));
        gc.fillPolygon(px, py, 4);
        gc.setStroke(dusk("#c9d6e3", night));
        gc.setLineWidth(1);
        gc.strokeLine(x + 11, y - 8, x + 19, y - 30);
        gc.strokeLine(x + 4, y - 19, x + 26, y - 19);
        gc.setStroke(MARS_LINE);
        gc.setLineWidth(1.5);
        gc.strokePolygon(px, py, 4);
    }

    private void vents(GraphicsContext gc, double x, double y, double night) {
        box(gc, x, y - 10, 24, 10, dusk("#9c4a33", night));
        for (int i = 0; i < 3; i++) {
            box(gc, x + 2 + i * 8, y - 28 + i % 2 * 4, 4, 18 - i % 2 * 4,
                    dusk("#8a6a60", night));
        }
        if (night > 0.5) marsLamp(gc, x + 12, y - 30, "#ff5148");
    }

    private void dish(GraphicsContext gc, double x, double y, double night) {
        box(gc, x - 9, y - 7, 18, 7, dusk("#9c4a33", night));
        gc.setStroke(MARS_LINE);
        gc.setLineWidth(4);
        gc.strokeLine(x, y - 7, x - 2, y - 24);
        gc.setFill(dusk("#d9c3b4", night));
        gc.fillOval(x - 25, y - 46, 40, 30);
        gc.setFill(dusk("#b39a90", night));
        gc.fillOval(x - 19, y - 42, 30, 23);
        gc.setStroke(MARS_LINE);
        gc.setLineWidth(1.5);
        gc.strokeOval(x - 25, y - 46, 40, 30);
        gc.setLineWidth(2);
        gc.strokeLine(x - 5, y - 31, x + 13, y - 45);
        if (night > 0.5) marsLamp(gc, x + 14, y - 46, "#ff5148");
    }

    private static final double ART_W = 1344;     // size of the reference art
    private static final double ART_GROUND = 500;

    private static Backdrop marsDay;
    private static Backdrop marsNight;
    private static double marsW = -1;
    private static double marsH = -1;
    private static double marsGround = -1;

    /** Mars sky, mountains and outpost buildings, painted in SCREEN coordinates. */
    public static void paintMarsBackground(GraphicsContext gc, double cameraX,
                                           double viewW, double viewH,
                                           double groundY) {
        double n = nightFactor();
        double time = (System.nanoTime() - start) / 1e9;
        if (marsDay == null || viewW != marsW || viewH != marsH
                || Math.abs(groundY - marsGround) >= 0.5) {
            marsDay = buildMarsBackdrop(viewW, viewH, groundY, false);
            marsNight = buildMarsBackdrop(viewW, viewH, groundY, true);
            marsW = viewW;
            marsH = viewH;
            marsGround = groundY;
        }
        double k = groundY / ART_GROUND;
        double span = Math.ceil(ART_W * k);
        gc.save();
        blend(gc, marsDay.sky, marsNight.sky, n, 0, 0);
        tile(gc, marsDay.peaks, marsNight.peaks, n, cameraX * 0.03, viewW, span);
        tile(gc, marsDay.far, marsNight.far, n, cameraX * 0.08, viewW, span);
        tile(gc, marsDay.near, marsNight.near, n, cameraX * 0.18, viewW, span);
        tile(gc, marsDay.dunes, marsNight.dunes, n, cameraX * 0.35, viewW, span);
        tile(gc, marsDay.scene, marsNight.scene, n, cameraX, viewW, span);
        if (n > 0) {
            for (double x = -(cameraX % span) - span; x < viewW; x += span) {
                gc.save();
                gc.translate(x, 0);
                gc.scale(k, k);
                paintMarsFx(gc, n, time);
                gc.restore();
            }
        }
        gc.restore();
    }

    private static void tile(GraphicsContext gc, Image day, Image night, double n,
                             double offset, double viewW, double span) {
        for (double x = -(offset % span) - span; x < viewW; x += span) {
            blend(gc, day, night, n, x, 0, span + 1);
        }
    }

    private static void blend(GraphicsContext gc, Image day, Image night,
                              double n, double x, double y, double width) {
        if (n < 0.999) gc.drawImage(day, x, y, width, day.getHeight());
        if (n > 0.001) {
            gc.setGlobalAlpha(n);
            gc.drawImage(night, x, y, width, night.getHeight());
            gc.setGlobalAlpha(1);
        }
    }

    private static Backdrop buildMarsBackdrop(double viewW, double viewH,
                                              double groundY, boolean dark) {
        Backdrop b = new Backdrop();
        double k = groundY / ART_GROUND;
        int w = (int) Math.ceil(viewW);
        int h = (int) Math.ceil(viewH);
        int g = (int) Math.ceil(groundY);
        int span = (int) Math.ceil(ART_W * k);

        b.sky = renderImage(w, h, c -> paintMarsSky(c, viewW, viewH, groundY, dark));
        b.peaks = renderImage(span, g, c -> {
            c.scale(k, k);
            paintMarsPeaks(c, dark);
        });
        b.dunes = renderImage(span, g, c -> {
            c.scale(k, k);
            paintMarsDunes(c, dark);
        });
        b.far = renderImage(span, g, c -> {
            c.scale(k, k);
            paintMarsFar(c, dark);
        });
        b.near = renderImage(span, g, c -> {
            c.scale(k, k);
            paintMarsMountains(c, dark);
        });
        b.scene = renderImage(span, g, c -> {
            c.scale(k, k);
            paintMarsOutpost(c, dark);
        });
        return b;
    }

    private static void paintMarsSky(GraphicsContext gc, double viewW,
                                     double viewH, double groundY, boolean dark) {
        String[] c = dark
                ? new String[]{"#0e1526", "#12182b", "#1d2237", "#292f4d",
                "#383b58", "#65504f"}
                : new String[]{"#d9966f", "#e1a281", "#e9b693", "#f5d5ab",
                "#f9deb2", "#f3c295"};
        double[] at = {0, 0.24, 0.40, 0.64, 0.76, 0.94};
        Stop[] stops = new Stop[at.length];
        for (int i = 0; i < at.length; i++) stops[i] = new Stop(at[i], Color.web(c[i]));
        gc.setFill(new LinearGradient(0, 0, 0, groundY, false,
                CycleMethod.NO_CYCLE, stops));
        gc.fillRect(0, 0, viewW, viewH);

        double k = groundY / ART_GROUND;
        gc.save();
        gc.scale(k, k);
        double artW = viewW / k;
        if (!dark) {
            glow(gc, 312, 160, 150, Color.web("#fff0bd", 0.85));
            glow(gc, 312, 160, 60, Color.web("#fff8dc", 0.9));
            gc.setFill(Color.web("#fff6d4"));
            gc.fillOval(284, 132, 56, 56);
            cloud(gc, -60, 248, 1.5);
            cloud(gc, 205, 232, 0.6);
            cloud(gc, 1110, 224, 1.4);
            cloud(gc, 1430, 190, 1.0);
        } else {
            paintMarsStars(gc, artW);
        }
        gc.restore();
    }

    private static void cloud(GraphicsContext gc, double x, double y, double k) {
        gc.setFill(Color.web("#fbe3bf", 0.55));
        gc.beginPath();
        gc.moveTo(x, y + 14 * k);
        gc.bezierCurveTo(x + 40 * k, y - 6 * k, x + 55 * k, y + 4 * k,
                x + 70 * k, y - 8 * k);
        gc.bezierCurveTo(x + 95 * k, y - 28 * k, x + 130 * k, y - 4 * k,
                x + 140 * k, y - 2 * k);
        gc.bezierCurveTo(x + 165 * k, y - 8 * k, x + 185 * k, y + 8 * k,
                x + 230 * k, y + 14 * k);
        gc.closePath();
        gc.fill();
    }

    private static void paintMarsStars(GraphicsContext gc, double artW) {
        Random r = new Random(53);
        // milky way: soft glow, dense dust and a dark lane along a diagonal
        for (int i = 0; i < 260; i++) {
            double t = r.nextDouble();
            double x = 330 + t * 520 + r.nextGaussian() * 38;
            double y = 330 - t * 330 + r.nextGaussian() * 30;
            glow(gc, x, y, 18 + r.nextDouble() * 34, Color.web("#8b86b8", 0.035));
        }
        for (int i = 0; i < 90; i++) {
            double t = r.nextDouble();
            double x = 350 + t * 500 + r.nextGaussian() * 12;
            double y = 312 - t * 320 + r.nextGaussian() * 10;
            glow(gc, x, y, 8 + r.nextDouble() * 16, Color.web("#0d1122", 0.22));
        }
        for (int i = 0; i < 2600; i++) {
            double t = r.nextDouble();
            double x = 330 + t * 520 + r.nextGaussian() * 42;
            double y = 330 - t * 330 + r.nextGaussian() * 30;
            gc.setFill(Color.web("#dbd9f5", 0.08 + r.nextDouble() * 0.3));
            gc.fillOval(x, y, 1.2, 1.2);
        }
        for (int i = 0; i < 260; i++) {
            double size = r.nextInt(14) == 0 ? 2.6 : 0.7 + r.nextDouble();
            gc.setFill(Color.web("#eef2ff", 0.25 + r.nextDouble() * 0.65));
            gc.fillOval(r.nextDouble() * artW, r.nextDouble() * 370, size, size);
        }
        glow(gc, 970, 227, 12, Color.web("#dfe8ff", 0.8));
        gc.setStroke(Color.web("#f2f6ff"));
        gc.setLineWidth(1.2);
        gc.strokeLine(964, 227, 976, 227);
        gc.strokeLine(970, 221, 970, 233);
        marsMoon(gc, 1043, 180, 19);
        marsMoon(gc, 413, 173, 6);
    }

    private static void marsMoon(GraphicsContext gc, double x, double y, double r) {
        gc.setFill(Color.web("#343750"));
        gc.fillOval(x - r, y - r, r * 2, r * 2);
        gc.setFill(Color.web("#918c99"));
        gc.beginPath();
        gc.moveTo(x, y - r);
        gc.bezierCurveTo(x - r * 1.35, y - r, x - r * 1.35, y + r, x, y + r);
        gc.bezierCurveTo(x - r * 0.55, y + r * 0.5, x - r * 0.55, y - r * 0.5, x, y - r);
        gc.fill();
    }

    /** Polygon from "x,y x,y ..." pairs in reference-art coordinates. */
    private static void land(GraphicsContext gc, Color fill, double... p) {
        double[] px = new double[p.length / 2];
        double[] py = new double[p.length / 2];
        for (int i = 0; i < px.length; i++) {
            px[i] = p[i * 2];
            py[i] = p[i * 2 + 1];
        }
        gc.setFill(fill);
        gc.fillPolygon(px, py, px.length);
    }

    /** Distant jagged range; whole sine cycles keep both edges equal. */
    private static void paintMarsPeaks(GraphicsContext gc, boolean dark) {
        ridge(gc, Color.web(dark ? "#2b2c47" : "#e3b294"), 345, 52, 3, 0.7);
        ridge(gc, Color.web(dark ? "#332f48" : "#dca184"), 392, 34, 5, 2.4);
    }

    private static void ridge(GraphicsContext gc, Color fill, double base,
                              double height, int cycles, double phase) {
        int steps = 112;
        double[] p = new double[(steps + 3) * 2];
        for (int i = 0; i <= steps; i++) {
            double turn = i * Math.PI * 2 / steps;
            double peak = 1 - Math.abs(Math.sin(turn * cycles / 2.0 + phase));
            p[i * 2] = i * ART_W / steps;
            p[i * 2 + 1] = base - height * peak
                    - 14 * Math.sin(turn * (cycles + 4) + phase)
                    - 5 * Math.abs(Math.sin(turn * 29 + phase));
        }
        p[steps * 2 + 2] = ART_W;
        p[steps * 2 + 3] = ART_GROUND;
        p[steps * 2 + 4] = 0;
        p[steps * 2 + 5] = ART_GROUND;
        land(gc, fill, p);
    }

    private static void paintMarsFar(GraphicsContext gc, boolean dark) {
        Color top = Color.web(dark ? "#3a3150" : "#d9987a");
        Color base = Color.web(dark ? "#54404f" : "#eab791");
        mesa(gc, 300, 120, 372, top, base, 3);
        mesa(gc, 640, 90, 398, top, base, 4);
        mesa(gc, 880, 110, 360, top, base, 5);
        mesa(gc, 1220, 70, 390, top, base, 6);
    }

    private static void paintMarsMountains(GraphicsContext gc, boolean dark) {
        Color top = Color.web(dark ? "#422739" : "#bd6c4c");
        Color base = Color.web(dark ? "#5c343c" : "#db946c");
        mesa(gc, 60, 150, 305, top, base, 11);
        mesa(gc, 520, 75, 345, top, base, 12);
        mesa(gc, 590, 34, 292, top, base, 13);
        mesa(gc, 1120, 170, 298, top, base, 14);
    }

    /** Flat-topped cliff with rock bands and gullies, wrapped at both edges. */
    private static void mesa(GraphicsContext gc, double cx, double half,
                             double top, Color upper, Color lower, long seed) {
        for (int copy = -1; copy <= 1; copy++) {
            double mid = cx + copy * ART_W;
            if (mid + half * 1.6 < 0 || mid - half * 1.6 > ART_W) continue;
            Random r = new Random(seed);
            double h = ART_GROUND - top;
            double[] px = {mid - half * 1.55, mid - half * 1.08, mid - half * 0.9,
                    mid - half * 0.82, mid - half * 0.45, mid - half * 0.3,
                    mid + half * 0.2, mid + half * 0.34, mid + half * 0.78,
                    mid + half * 0.9, mid + half * 1.12, mid + half * 1.55};
            double[] py = {ART_GROUND, top + h * 0.66, top + h * 0.56,
                    top + 8, top + r.nextDouble() * 6, top + 9,
                    top + 4, top + r.nextDouble() * 5, top + 12,
                    top + h * 0.5, top + h * 0.64, ART_GROUND};
            gc.save();
            gc.beginPath();
            gc.moveTo(px[0], py[0]);
            for (int i = 1; i < px.length; i++) gc.lineTo(px[i], py[i]);
            gc.closePath();
            gc.clip();
            gc.setFill(new LinearGradient(0, top, 0, ART_GROUND, false,
                    CycleMethod.NO_CYCLE, new Stop(0, upper), new Stop(1, lower)));
            gc.fillRect(mid - half * 1.6, top, half * 3.2, h);
            // shaded gullies with a lit edge beside each
            for (double gx = mid - half * 0.8; gx < mid + half * 0.9;
                 gx += 14 + r.nextDouble() * 30) {
                double w = 5 + r.nextDouble() * 12;
                double drop = h * (0.3 + r.nextDouble() * 0.4);
                land(gc, Color.web("#1d0a1c", 0.2),
                        gx, top, gx + w, top, gx + w * 1.4, top + drop * 0.6,
                        gx + w * 0.7, top + drop, gx + 2, top + drop * 0.5);
                land(gc, Color.web("#ffd2b0", 0.1),
                        gx - 4, top, gx, top, gx + 2, top + drop * 0.5, gx - 3, top + drop * 0.4);
            }
            gc.setStroke(Color.web("#1d0a1c", 0.16));
            gc.setLineWidth(3);
            for (double band = top + 18; band < top + h * 0.6; band += 17) {
                gc.strokeLine(mid - half * 1.3, band + r.nextDouble() * 5,
                        mid + half * 1.3, band + r.nextDouble() * 5);
            }
            gc.restore();
        }
    }

    /** Foot hills, plain and pebbles in front of the mountains. */
    private static void paintMarsDunes(GraphicsContext gc, boolean dark) {
        land(gc, Color.web(dark ? "#5c2f35" : "#cf8260"), 0,500, 0,450, 40,428,
                70,415, 125,435, 170,452, 215,470, 330,450, 420,470, 560,462,
                660,478, 760,455, 830,436, 900,462, 972,460, 1042,440, 1102,470,
                1222,450, 1282,425, 1344,450, 1344,500);
        Color shade = Color.web(dark ? "#41212b" : "#b96c50");
        land(gc, shade, 70,415, 90,440, 150,465, 215,470, 125,435);
        land(gc, shade, 830,436, 850,455, 900,462);
        land(gc, shade, 1282,425, 1296,448, 1344,470, 1344,450);
        land(gc, Color.web(dark ? "#6e382f" : "#df8d5f"), 0,500, 0,478, 160,470,
                330,484, 520,474, 760,488, 980,476, 1180,486, 1344,478, 1344,500);
        Random r = new Random(77);
        gc.setFill(Color.web(dark ? "#4a2129" : "#bd6c47"));
        for (int i = 0; i < 46; i++) {
            double w = 4 + r.nextDouble() * 14;
            gc.fillOval(r.nextDouble() * (ART_W - w), 462 + r.nextDouble() * 32,
                    w, w * 0.4);
        }
    }

    private static void part(GraphicsContext gc, Color fill, double... p) {
        land(gc, fill, p);
        double[] px = new double[p.length / 2];
        double[] py = new double[p.length / 2];
        for (int i = 0; i < px.length; i++) {
            px[i] = p[i * 2];
            py[i] = p[i * 2 + 1];
        }
        gc.setStroke(MARS_LINE);
        gc.setLineWidth(2);
        gc.strokePolygon(px, py, px.length);
    }

    /** Habitat dome, airlock module, turret and rocks, placed as in the art. */
    private static void paintMarsOutpost(GraphicsContext gc, boolean dark) {
        Color shell = Color.web(dark ? "#8d7678" : "#eec1a0");
        Color rust = Color.web(dark ? "#6b3a36" : "#b25a37");
        Color trim = Color.web(dark ? "#4f2b2e" : "#8e4029");
        Color warm = Color.web("#ffdb7a");
        var chord = javafx.scene.shape.ArcType.CHORD;

        // dome with panel seams
        gc.setFill(new LinearGradient(190, 420, 345, 500, false, CycleMethod.NO_CYCLE,
                new Stop(0, shell.interpolate(Color.WHITE, 0.18)),
                new Stop(1, shell.interpolate(Color.web("#6d3a34"), 0.35))));
        gc.fillArc(190, 420, 154, 144, 0, 180, chord);
        gc.setStroke(MARS_LINE);
        gc.setLineWidth(2);
        gc.strokeArc(190, 420, 154, 144, 0, 180, javafx.scene.shape.ArcType.OPEN);
        gc.setStroke(MARS_LINE.deriveColor(0, 1, 1, 0.45));
        gc.setLineWidth(1.2);
        for (double half : new double[]{52, 24}) {
            gc.strokeArc(267 - half, 420, half * 2, 144, 0, 180,
                    javafx.scene.shape.ArcType.OPEN);
        }
        gc.strokeLine(267, 420, 267, 484);
        gc.strokeLine(208, 446, 326, 446);
        gc.strokeLine(193, 468, 341, 468);
        part(gc, rust, 189,500, 191,483, 343,483, 345,500);
        for (double sx = 214; sx < 340; sx += 28) gc.strokeLine(sx, 484, sx, 499);
        part(gc, shell.darker(), 305,500, 305,467, 311,461, 324,461, 332,468, 332,500);
        if (dark) glow(gc, 265, 471, 34, Color.web("#ffd46b", 0.6));
        part(gc, trim, 250,471, 254,460, 265,456, 276,460, 280,471, 276,482,
                265,486, 254,482);
        gc.setFill(dark ? warm : Color.web("#8aa0ad"));
        gc.fillOval(256, 462, 18, 18);

        // airlock module with antennas
        gc.setStroke(MARS_LINE);
        gc.setLineWidth(2.5);
        gc.strokeLine(341, 442, 341, 390);
        gc.strokeLine(334, 442, 334, 405);
        part(gc, trim, 331,442, 331,430, 346,430, 346,442);
        part(gc, rust, 322,500, 322,446, 330,440, 396,440, 404,448, 404,500);
        part(gc, rust, 344,500, 346,465, 358,455, 418,455, 428,466, 428,500);
        gc.setStroke(MARS_LINE.deriveColor(0, 1, 1, 0.6));
        gc.setLineWidth(1.5);
        for (double sx = 358; sx < 392; sx += 11) gc.strokeLine(sx, 458, sx, 498);
        if (dark) glow(gc, 409, 482, 44, Color.web("#ffcf6b", 0.65));
        part(gc, trim, 395,500, 395,468, 400,462, 418,462, 423,468, 423,500);
        gc.setFill(dark ? warm : Color.web("#7d7478"));
        gc.fillRect(400, 468, 18, 32);
        if (dark) {
            gc.setFill(warm);
            gc.fillRoundRect(403, 456, 13, 4, 3, 3);
        }

        // turret: base, neck, housing and twin barrels
        part(gc, rust, 1146,500, 1158,481, 1236,481, 1247,500);
        part(gc, trim, 1160,498, 1164,487, 1178,487, 1178,498);
        part(gc, trim, 1216,498, 1216,487, 1230,487, 1234,498);
        part(gc, trim, 1176,481, 1180,456, 1214,452, 1218,481);
        gc.setFill(shell.darker());
        gc.fillOval(1187, 458, 20, 20);
        gc.strokeOval(1187, 458, 20, 20);
        for (double[] b : new double[][]{{1113, 401, 1178, 429}, {1109, 418, 1176, 446}}) {
            gc.setStroke(MARS_LINE);
            gc.setLineWidth(13);
            gc.strokeLine(b[0], b[1], b[2], b[3]);
            gc.setStroke(rust);
            gc.setLineWidth(9);
            gc.strokeLine(b[0], b[1], b[2], b[3]);
            gc.setFill(MARS_LINE);
            gc.fillOval(b[0] - 5, b[1] - 5, 9, 9);
        }
        part(gc, trim, 1208,420, 1212,410, 1226,414, 1226,424);
        part(gc, rust, 1168,430, 1182,414, 1228,420, 1237,432, 1230,457, 1196,458,
                1170,448);
        gc.setStroke(MARS_LINE);
        gc.setLineWidth(2);
        for (double sx = 1208; sx < 1228; sx += 5) gc.strokeLine(sx, 436, sx, 447);

        // guard tower
        gc.setStroke(MARS_LINE);
        gc.setLineWidth(3);
        gc.strokeLine(752, 500, 764, 398);
        gc.strokeLine(808, 500, 796, 398);
        gc.setLineWidth(1.5);
        for (double ly = 404; ly < 490; ly += 24) {
            gc.strokeLine(763, ly, 807, ly + 24);
            gc.strokeLine(797, ly, 753, ly + 24);
        }
        part(gc, trim, 746,400, 746,390, 814,390, 814,400);
        part(gc, rust, 754,390, 754,362, 806,362, 806,390);
        part(gc, trim, 748,362, 764,348, 796,348, 812,362);
        gc.setFill(dark ? warm : Color.web("#8aa0ad"));
        gc.fillRect(761, 368, 38, 13);
        gc.setFill(MARS_LINE);
        gc.fillOval(774, 369, 9, 9);
        gc.fillRect(772, 376, 13, 5);
        gc.setStroke(MARS_LINE);
        gc.strokeLine(780, 348, 780, 326);

        // surface rocks
        double[][] rocks = {{140, 36}, {124, 18}, {430, 28}, {1082, 36},
                {1256, 17}, {1272, 46}, {1318, 18}};
        for (double[] rock : rocks) {
            double x = rock[0];
            double w = rock[1];
            part(gc, Color.web(dark ? "#6e3d38" : "#bd6b43"),
                    x,500, x + w * 0.2,500 - w * 0.36, x + w * 0.55,500 - w * 0.48,
                    x + w * 0.85,500 - w * 0.3, x + w,500);
        }
    }

    /** Blinking antenna lights and turret eye, animated at night. */
    private static void paintMarsFx(GraphicsContext gc, double n, double time) {
        // searchlight sweeping from the guard tower
        double aim = 780 + Math.sin(time * 0.5) * 190;
        gc.setGlobalAlpha(n);
        gc.setFill(new LinearGradient(780, 374, aim, 500, false, CycleMethod.NO_CYCLE,
                new Stop(0, Color.web("#fff0c4", 0.4)),
                new Stop(1, Color.web("#fff0c4", 0.05))));
        gc.fillPolygon(new double[]{780, aim - 34, aim + 34},
                new double[]{374, 500, 500}, 3);
        marsLamp(gc, 780, 325, "#ff5148");
        gc.setGlobalAlpha(n * (0.55 + 0.45 * Math.sin(time * 3)));
        marsLamp(gc, 341, 389, "#ff5148");
        marsLamp(gc, 334, 404, "#ffd45c");
        gc.setGlobalAlpha(n);
        marsLamp(gc, 1222, 431, "#ff5148");
        marsLamp(gc, 1196, 492, "#6fe8ff");
        gc.setGlobalAlpha(1);
    }

    // ---------- Venus (acid cloud refineries, day/night) ----------

    private static final Color VENUS_LINE = Color.web("#2d2a0a");
    private static final double VENUS_DECK_HEIGHT = 24;
    private static final double PIT_DEPTH = 52;
    private static final double ACID_TOP = 12;

    /** World x of the chunk being drawn; keeps soil waves joined across tiles. */
    private double chunkWorldX;

    public void beginChunk(double worldX) {
        chunkWorldX = worldX;
    }

    private static Color vmix(String day, String night, double n) {
        return Color.web(day).interpolate(Color.web(night), n);
    }

    private static Random cellRandom(long cell, long salt) {
        return new Random(cell * 7919L + salt * 104729L + 13);
    }

    private static void vbox(GraphicsContext gc, double x, double y,
                             double w, double h, Color fill) {
        gc.setFill(fill);
        gc.fillRect(x, y, w, h);
        gc.setStroke(VENUS_LINE);
        gc.setLineWidth(1.5);
        gc.strokeRect(x, y, w, h);
    }

    private static void vpart(GraphicsContext gc, Color fill, double... p) {
        double[] px = new double[p.length / 2];
        double[] py = new double[p.length / 2];
        for (int i = 0; i < px.length; i++) {
            px[i] = p[i * 2];
            py[i] = p[i * 2 + 1];
        }
        gc.setFill(fill);
        gc.fillPolygon(px, py, px.length);
        gc.setStroke(VENUS_LINE);
        gc.setLineWidth(2);
        gc.strokePolygon(px, py, px.length);
    }

    private static void vpipe(GraphicsContext gc, Color metal, double thickness,
                              double... p) {
        int n = p.length / 2;
        double[] px = new double[n];
        double[] py = new double[n];
        for (int i = 0; i < n; i++) {
            px[i] = p[i * 2];
            py[i] = p[i * 2 + 1];
        }
        gc.setStroke(VENUS_LINE);
        gc.setLineWidth(thickness + 3);
        gc.strokePolyline(px, py, n);
        gc.setStroke(metal);
        gc.setLineWidth(thickness);
        gc.strokePolyline(px, py, n);
        gc.setStroke(metal.brighter());
        gc.setLineWidth(1.5);
        gc.strokePolyline(px, py, n);
    }

    // ----- ground, soil and acid pools -----

    private void paintVenusSoil(GraphicsContext gc, double x, double y,
                                double width, double viewHeight, double night) {
        double stretch = Math.max(0.6, Math.min(1.7, (viewHeight - y) / 256));
        double depth = (viewHeight + 800 - y) / stretch;
        boolean dark = night > 0.5;
        double[] tops = {0, 18, 66, 124, 172, 214};
        String[] day = {"#cdc22f", "#9a8226", "#544015", "#866331", "#6f4d26", "#50371b"};
        String[] nit = {"#8e9440", "#55583b", "#2d3638", "#141f22", "#1f2a2e", "#161d23"};
        double abs0 = chunkWorldX + x;

        gc.save();
        gc.translate(x, y);
        gc.scale(1, stretch);
        for (int i = 0; i < tops.length; i++) {
            venusStratum(gc, abs0, width, tops[i], depth - tops[i],
                    vmix(day[i], nit[i], night), i);
        }
        // everything below is seeded by world position, so tiles join up
        speckleAbs(gc, abs0, width, 20, 62, 13, 1, dark ? "#3a4126" : "#6b5718", 3, 8);
        speckleAbs(gc, abs0, width, 22, 60, 17, 2, dark ? "#7a7f3a" : "#b9a233", 2, 4);
        pillsAbs(gc, abs0, width, 96, 34, dark ? "#6a6f35" : "#a8932d");
        speckleAbs(gc, abs0, width, 70, 120, 23, 3, dark ? "#1b2c2a" : "#8a6f24", 2.5, 5);
        speckleAbs(gc, abs0, width, 130, 205, 19, 4, dark ? "#2b3840" : "#9a7340", 2.5, 6);
        gc.setStroke(Color.web(dark ? "#0d1517" : "#3d2a14"));
        gc.setLineWidth(1.5);
        for (long c = (long) Math.floor(abs0 / 260); c * 260 < abs0 + width; c++) {
            Random r = cellRandom(c, 8);
            double px = c * 260 + r.nextDouble() * 260 - abs0;
            double top = 140 + r.nextDouble() * 30;
            gc.strokePolyline(new double[]{px, px + 6, px - 3, px + 4},
                    new double[]{top, top + 18, top + 36, top + 52}, 4);
        }
        Color rockLine = Color.web(dark ? "#0d1517" : "#2a1d0e");
        for (long c = (long) Math.floor(abs0 / 330); c * 330 < abs0 + width; c++) {
            Random r = cellRandom(c, 9);
            if (r.nextInt(3) == 0) continue;
            double w = 30 + r.nextDouble() * 40;
            stone(gc, c * 330 + r.nextDouble() * 300 - abs0, 176 + r.nextDouble() * 36,
                    w, w * 0.7, Color.web(dark ? "#34414a" : "#a58257"), rockLine);
        }
        // sunny lip along the walking surface
        gc.setFill(vmix("#e9df52", "#b5bb5d", night));
        gc.fillRect(0, 2, width, 3);
        gc.setStroke(vmix("#2f2a06", "#0b1514", night));
        gc.setLineWidth(2);
        gc.strokeLine(0, 0, width, 0);
        gc.restore();
    }

    private void venusStratum(GraphicsContext gc, double abs0, double width,
                              double top, double height, Color fill, int layer) {
        if (height <= 0 || width <= 0) return;
        int steps = (int) Math.ceil(width / 8);
        double[] px = new double[steps + 3];
        double[] py = new double[steps + 3];
        for (int i = 0; i <= steps; i++) {
            double local = Math.min(width, i * 8.0);
            double a = abs0 + local;
            px[i] = local;
            py[i] = top + (layer == 0 ? 0
                    : 3.2 * Math.sin(a / (38 + layer * 9) + layer)
                    + 1.6 * Math.sin(a / 11 + layer * 2.3));
        }
        px[steps + 1] = width;
        py[steps + 1] = top + height;
        px[steps + 2] = 0;
        py[steps + 2] = top + height;
        gc.setFill(fill);
        gc.fillPolygon(px, py, px.length);
        gc.setStroke(fill.darker());
        gc.setLineWidth(1.5);
        gc.strokePolyline(px, py, steps + 1);
    }

    private void speckleAbs(GraphicsContext gc, double abs0, double width,
                            double from, double to, double step, long salt,
                            String color, double minSize, double maxSize) {
        gc.setFill(Color.web(color));
        for (long c = (long) Math.floor(abs0 / step); c * step < abs0 + width; c++) {
            Random r = cellRandom(c, salt);
            double px = c * step + r.nextDouble() * step - abs0;
            double size = minSize + r.nextDouble() * (maxSize - minSize);
            double py = from + r.nextDouble() * Math.max(1, to - from - size);
            if (px < -8 || px > width) continue;
            gc.fillOval(px, py, size * 1.2, size);
        }
    }

    private void pillsAbs(GraphicsContext gc, double abs0, double width,
                          double top, double step, String color) {
        gc.setFill(Color.web(color));
        for (long c = (long) Math.floor(abs0 / step); c * step < abs0 + width; c++) {
            Random r = cellRandom(c, 5);
            double w = 10 + r.nextDouble() * 20;
            double px = c * step + r.nextDouble() * step - abs0;
            double py = top + r.nextDouble() * 20;
            if (r.nextInt(3) != 0 || px < -30 || px > width) continue;
            gc.fillRoundRect(px, py, w, 7, 7, 7);
        }
    }

    /** Acid pools in the gaps between Venus ground tiles. */
    public void paintAcidPits(GraphicsContext gc, PlatformerState state,
                              double worldX, double chunkWidth,
                              double viewHeight, double night) {
        chunkWorldX = worldX;
        List<PlatformerTile> ground = new ArrayList<>();
        for (PlatformerTile tile : state.getTiles()) {
            if (tile.kind() == PlatformerTile.Kind.GROUND) ground.add(tile);
        }
        ground.sort(Comparator.comparingDouble(PlatformerTile::x));
        for (int i = 0; i + 1 < ground.size(); i++) {
            PlatformerTile a = ground.get(i);
            PlatformerTile b = ground.get(i + 1);
            double gx = a.x() + a.width();
            double gw = b.x() - gx;
            if (gw < 8) continue;
            if (gx + gw < worldX - 12 || gx > worldX + chunkWidth + 12) continue;
            paintAcidPit(gc, gx - worldX, a.y(), gw, viewHeight, night);
        }
    }

    private void paintAcidPit(GraphicsContext gc, double x, double y,
                              double w, double viewHeight, double night) {
        boolean dark = night > 0.5;
        // deep soil under the pool, continuous with both neighbours
        gc.save();
        gc.beginPath();
        gc.rect(x - 1, y + PIT_DEPTH - 4, w + 2, viewHeight + 900);
        gc.clip();
        paintVenusSoil(gc, x, y, w, viewHeight, night);
        gc.restore();

        double bottom = y + PIT_DEPTH;
        double r = 14;
        double[] ux = {x, x, x + r * 0.1, x + r * 0.45, x + r,
                x + w - r, x + w - r * 0.45, x + w - r * 0.1, x + w, x + w};
        double[] uy = {y - 2, bottom - r, bottom - r * 0.45, bottom - r * 0.1, bottom,
                bottom, bottom - r * 0.1, bottom - r * 0.45, bottom - r, y - 2};
        gc.setLineCap(StrokeLineCap.BUTT);
        gc.setStroke(vmix("#2f2a06", "#0b1514", night));
        gc.setLineWidth(11);
        gc.strokePolyline(ux, uy, ux.length);
        gc.setStroke(vmix("#cdc22f", "#8e9440", night));
        gc.setLineWidth(7);
        gc.strokePolyline(ux, uy, ux.length);

        // the acid itself
        double in = 3.5;
        double top = y + ACID_TOP;
        double floor = bottom - in;
        double ri = r - in;
        double[] ax = {x + in, x + in, x + in + ri * 0.1, x + in + ri * 0.45, x + in + ri,
                x + w - in - ri, x + w - in - ri * 0.45, x + w - in - ri * 0.1,
                x + w - in, x + w - in};
        double[] ay = {top, floor - ri, floor - ri * 0.45, floor - ri * 0.1, floor,
                floor, floor - ri * 0.1, floor - ri * 0.45, floor - ri, top};
        if (dark) {
            gc.setFill(new LinearGradient(0, y - 46, 0, top, false,
                    CycleMethod.NO_CYCLE, new Stop(0, Color.TRANSPARENT),
                    new Stop(1, Color.web("#c3ff50", 0.30))));
            gc.fillRect(x, y - 46, w, 46 + ACID_TOP);
        }
        gc.setFill(new LinearGradient(0, top, 0, floor, false, CycleMethod.NO_CYCLE,
                new Stop(0, dark ? Color.web("#a9e03a") : Color.web("#7bd83d")),
                new Stop(1, dark ? Color.web("#4c8f2b") : Color.web("#3da52c"))));
        gc.fillPolygon(ax, ay, ax.length);
        Random random = new Random((long) w * 31 + 3);
        gc.setFill(Color.web(dark ? "#e2ff7c" : "#b4f06a", 0.85));
        for (int i = 0; i < Math.max(2, (int) (w / 34)); i++) {
            double lx = x + 12 + random.nextDouble() * Math.max(1, w - 44);
            double ly = top + 6 + random.nextDouble() * (floor - top - 14);
            gc.fillOval(lx, ly, 14 + random.nextDouble() * 12, 3.5);
        }
        gc.setFill(Color.web("#d9ff9a", 0.7));
        for (int i = 0; i < Math.max(2, (int) (w / 45)); i++) {
            double s = 2 + random.nextDouble() * 3;
            gc.fillOval(x + 10 + random.nextDouble() * Math.max(1, w - 24),
                    top + 8 + random.nextDouble() * (floor - top - 16), s, s);
        }
        gc.setStroke(Color.web(dark ? "#e8ff9a" : "#c5f27a"));
        gc.setLineWidth(2);
        gc.strokeLine(x + in, top, x + w - in, top);
        gc.setStroke(vmix("#2f2a06", "#0b1514", night));
        gc.setLineWidth(1.5);
        gc.strokePolyline(ax, ay, ax.length);
    }

    // ----- platforms and obstacles -----

    private void paintVenusDeck(GraphicsContext gc, double x, double y,
                                double width, PlatformerTile tile,
                                double surfaceBelow, double night) {
        boolean dark = night > 0.5;
        double deck = tile.height();
        double bodyBottom = y + deck;
        Color steel = vmix("#5a4a42", "#2e2b30", night);
        // over an acid pit there is no floor, so the legs stay short
        boolean stub = surfaceBelow > 600;
        double legEnd = stub ? bodyBottom + 26 : surfaceBelow;
        for (double legX : new double[]{x + width * 0.2, x + width * 0.7}) {
            gc.setStroke(VENUS_LINE);
            gc.setLineWidth(3.5);
            gc.strokeLine(legX, bodyBottom, legX, legEnd);
            gc.strokeLine(legX + 14, bodyBottom, legX + 14, legEnd);
            gc.setStroke(steel);
            gc.setLineWidth(2);
            for (double ly = bodyBottom; ly < legEnd - 4; ly += 15) {
                double next = Math.min(legEnd, ly + 15);
                gc.strokeLine(legX, ly, legX + 14, next);
                gc.strokeLine(legX + 14, ly, legX, next);
                gc.strokeLine(legX, ly, legX + 14, ly);
            }
            if (!stub) {
                vpart(gc, steel, legX - 6, legEnd, legX - 1, legEnd - 8,
                        legX + 15, legEnd - 8, legX + 20, legEnd);
            }
            vpart(gc, steel, legX - 7, bodyBottom, legX + 21, bodyBottom,
                    legX + 14, bodyBottom + 9, legX, bodyBottom + 9);
        }
        if (width > 110) {
            double lx = x + width * 0.2 + 14;
            double rx = x + width * 0.7;
            double arc = (rx - lx) * 0.5;
            for (double ax : new double[]{lx + 2, lx + arc - 2}) {
                gc.setStroke(VENUS_LINE);
                gc.setLineWidth(5);
                gc.strokeArc(ax, bodyBottom - 10, arc - 6, 30, 180, 180,
                        javafx.scene.shape.ArcType.OPEN);
                gc.setStroke(vmix("#7c6068", "#4b4a56", night));
                gc.setLineWidth(2.5);
                gc.strokeArc(ax, bodyBottom - 10, arc - 6, 30, 180, 180,
                        javafx.scene.shape.ArcType.OPEN);
            }
        }

        int style = Math.floorMod((int) (tile.x() / 10 + tile.y()), 3);
        if (style == 0) {
            for (double ax : new double[]{x + width * 0.2, x + width * 0.8}) {
                gc.setStroke(VENUS_LINE);
                gc.setLineWidth(3);
                gc.strokeLine(ax, y, ax, y - 38);
                if (dark) marsLamp(gc, ax, y - 40, "#6fe8ff");
            }
        } else if (style == 1) {
            vbox(gc, x + width * 0.3, y - 26, 34, 26, vmix("#a8852f", "#6c5a2a", night));
            vbox(gc, x + width * 0.3 - 3, y - 30, 40, 6, vmix("#c19f37", "#8a7230", night));
            vbox(gc, x + width * 0.3 + 12, y - 40, 10, 12, steel);
        } else {
            for (int i = 0; i < 3; i++) {
                vbox(gc, x + width * 0.55 + i * 9, y - 30 + i % 2 * 5, 5,
                        30 - i % 2 * 5, vmix("#7c6068", "#4b4a56", night));
            }
        }

        vbox(gc, x, y, width, deck * 0.62, vmix("#d4b440", "#a8892f", night));
        gc.setFill(vmix("#f0d667", "#c1a040", night));
        gc.fillRect(x + 2, y + 1, width - 4, 2.5);
        vpart(gc, vmix("#4e4036", "#26242a", night),
                x + 6, y + deck * 0.62, x + width - 6, y + deck * 0.62,
                x + width - 18, bodyBottom + 6, x + 18, bodyBottom + 6);
        gc.setFill(dark ? Color.web("#ff9a3c") : Color.web("#f2cf45"));
        gc.fillRect(x + 8, y + 5, 22, 6);
        gc.fillRect(x + width - 30, y + 5, 22, 6);
        gc.setStroke(VENUS_LINE);
        gc.setLineWidth(1);
        gc.strokeRect(x + 8, y + 5, 22, 6);
        gc.strokeRect(x + width - 30, y + 5, 22, 6);
        vbox(gc, x + width * 0.5 - 34, y + 4, 68, 8, vmix("#6a5c46", "#2c2d30", night));
        if (dark) {
            marsLamp(gc, x + 4, y - 3, "#ff7a3c");
            marsLamp(gc, x + width - 4, y - 3, "#ff7a3c");
        }
    }

    /** Toxic barrels, metal crates or a valve pipe standing on the ground. */
    private void paintVenusObstacle(GraphicsContext gc, double x, double y,
                                    double width, PlatformerTile tile,
                                    double night) {
        double h = tile.height();
        double half = width / 2;
        int style = Math.floorMod((int) (tile.x() / 100), 3);
        if (style == 0) {
            for (int i = 0; i < 2; i++) {
                double left = x + i * half + 2;
                double bw = half - 4;
                gc.setFill(vmix("#6f9a26", "#3f6a2a", night));
                gc.fillRoundRect(left, y, bw, h, 8, 8);
                gc.setFill(vmix("#97c43a", "#6a9a3d", night));
                gc.fillRect(left + 4, y + 4, 4, h - 8);
                gc.setFill(vmix("#3d4a12", "#1b2a14", night));
                gc.fillRect(left, y + 8, bw, 4);
                gc.fillRect(left, y + h - 12, bw, 4);
                gc.setFill(vmix("#f2d24f", "#d7b840", night));
                gc.fillOval(left + bw / 2 - 5, y + h / 2 - 5, 10, 10);
                gc.setFill(VENUS_LINE);
                gc.fillOval(left + bw / 2 - 1.5, y + h / 2 - 1.5, 3, 3);
                gc.setStroke(VENUS_LINE);
                gc.setLineWidth(1.5);
                gc.strokeRoundRect(left, y, bw, h, 8, 8);
            }
        } else if (style == 1) {
            for (int i = 0; i < 2; i++) {
                double left = x + i * half;
                vbox(gc, left, y, half, h, vmix("#b8962f", "#85702b", night));
                vbox(gc, left + 4, y + 4, half - 8, h - 8, vmix("#d4b440", "#9d8337", night));
                gc.setStroke(VENUS_LINE);
                gc.setLineWidth(3);
                gc.strokeLine(left + 5, y + 5, left + half - 5, y + h - 5);
                gc.strokeLine(left + half - 5, y + 5, left + 5, y + h - 5);
            }
        } else {
            vbox(gc, x, y + h - 10, width, 10, vmix("#5a4a42", "#2e2b30", night));
            vpipe(gc, vmix("#7c6068", "#4b4a56", night), 13,
                    x, y + 16, x + width - 12, y + 16, x + width - 12, y + h - 10);
            vbox(gc, x + width * 0.3, y + 7, 6, 18, vmix("#a8852f", "#6c5a2a", night));
            gc.setStroke(vmix("#d94a3a", "#a03a30", night));
            gc.setLineWidth(3);
            gc.strokeOval(x + width - 20, y + h - 22, 16, 11);
        }
        gc.setFill(vmix("#f2d24f", "#d7b840", night));
        for (double sx = x + 4; sx < x + width - 8; sx += 14) {
            gc.fillPolygon(new double[]{sx, sx + 7, sx + 11, sx + 4},
                    new double[]{y + 1, y + 1, y + 5, y + 5}, 4);
        }
        if (night > 0.5) marsLamp(gc, x + half, y - 4, "#ff9a3c");
    }

    // ----- backdrop -----

    private static Backdrop venusDay;
    private static Backdrop venusNight;
    private static double venusW = -1;
    private static double venusH = -1;
    private static double venusGround = -1;

    /** Venus sky, volcano and refineries, painted in SCREEN coordinates. */
    public static void paintVenusBackground(GraphicsContext gc, double cameraX,
                                            double viewW, double viewH,
                                            double groundY) {
        double n = nightFactor();
        double time = (System.nanoTime() - start) / 1e9;
        if (venusDay == null || viewW != venusW || viewH != venusH
                || Math.abs(groundY - venusGround) >= 0.5) {
            venusDay = buildVenusBackdrop(viewW, viewH, groundY, false);
            venusNight = buildVenusBackdrop(viewW, viewH, groundY, true);
            venusW = viewW;
            venusH = viewH;
            venusGround = groundY;
        }
        double k = groundY / ART_GROUND;
        double span = Math.ceil(ART_W * k);
        gc.save();
        blend(gc, venusDay.sky, venusNight.sky, n, 0, 0);
        tileFade(gc, venusDay.clouds, venusNight.clouds, n, cameraX * 0.03, viewW, span);
        if (n > 0) paintLightning(gc, viewW, groundY, n, time);
        tile(gc, venusDay.far, venusNight.far, n, cameraX * 0.08, viewW, span);
        if (n > 0) {
            for (double x = -((cameraX * 0.08) % span) - span; x < viewW; x += span) {
                gc.save();
                gc.translate(x, 0);
                gc.scale(k, k);
                glow(gc, 373, 428, 46, Color.web("#ff8a2a",
                        0.5 * n * (0.6 + 0.4 * Math.sin(time * 2.2))));
                gc.restore();
            }
        }
        tile(gc, venusDay.near, venusNight.near, n, cameraX * 0.18, viewW, span);
        tile(gc, venusDay.dunes, venusNight.dunes, n, cameraX * 0.35, viewW, span);
        tile(gc, venusDay.scene, venusNight.scene, n, cameraX, viewW, span);
        for (double x = -(cameraX % span) - span; x < viewW; x += span) {
            gc.save();
            gc.translate(x, 0);
            gc.scale(k, k);
            paintVenusFx(gc, n, time);
            gc.restore();
        }
        gc.restore();
    }

    /**
     * Cross-fades two see-through layers: the day image fades out while the
     * night image fades in, so no day clouds are left behind in the dark.
     */
    private static void tileFade(GraphicsContext gc, Image day, Image night,
                                 double n, double offset, double viewW,
                                 double span) {
        for (double x = -(offset % span) - span; x < viewW; x += span) {
            if (n < 0.999) {
                gc.setGlobalAlpha(1 - n);
                gc.drawImage(day, x, 0, span + 1, day.getHeight());
            }
            if (n > 0.001) {
                gc.setGlobalAlpha(n);
                gc.drawImage(night, x, 0, span + 1, night.getHeight());
            }
        }
        gc.setGlobalAlpha(1);
    }

    private static Backdrop buildVenusBackdrop(double viewW, double viewH,
                                               double groundY, boolean dark) {
        Backdrop b = new Backdrop();
        double k = groundY / ART_GROUND;
        int w = (int) Math.ceil(viewW);
        int h = (int) Math.ceil(viewH);
        int g = (int) Math.ceil(groundY);
        int span = (int) Math.ceil(ART_W * k);
        b.sky = renderImage(w, h, c -> paintVenusSky(c, viewW, viewH, groundY, dark));
        b.clouds = renderImage(span, g, c -> {
            c.scale(k, k);
            paintVenusClouds(c, dark);
        });
        b.far = renderImage(span, g, c -> {
            c.scale(k, k);
            paintVenusFar(c, dark);
        });
        b.near = renderImage(span, g, c -> {
            c.scale(k, k);
            paintVenusNear(c, dark);
        });
        b.dunes = renderImage(span, g, c -> {
            c.scale(k, k);
            softHills(c, Color.web(dark ? "#3a3822" : "#9f8c35"), 497, 8, 6, 0.4);
            // low haze hugging the ground, as in the art
            c.setFill(new LinearGradient(0, 400, 0, 500, false, CycleMethod.NO_CYCLE,
                    new Stop(0, Color.TRANSPARENT),
                    new Stop(1, Color.web(dark ? "#8a8a2a" : "#d8cc62", dark ? 0.38 : 0.55))));
            c.fillRect(0, 400, ART_W, 100);
        });
        b.scene = renderImage(span, g, c -> {
            c.scale(k, k);
            paintVenusScene(c, dark);
        });
        return b;
    }

    private static void paintVenusSky(GraphicsContext gc, double viewW,
                                      double viewH, double groundY, boolean dark) {
        String[] c = dark
                ? new String[]{"#0b161d", "#12232a", "#1a2d2f", "#2a362b", "#4a432b"}
                : new String[]{"#8f862b", "#9d9431", "#aaa236", "#bdb348", "#d7c964"};
        double[] at = {0, 0.25, 0.5, 0.72, 0.92};
        Stop[] stops = new Stop[at.length];
        for (int i = 0; i < at.length; i++) stops[i] = new Stop(at[i], Color.web(c[i]));
        gc.setFill(new LinearGradient(0, 0, 0, groundY, false,
                CycleMethod.NO_CYCLE, stops));
        gc.fillRect(0, 0, viewW, viewH);
        if (dark) {
            Random r = new Random(19);
            for (int i = 0; i < 70; i++) {
                double s = 0.8 + r.nextDouble() * 1.4;
                gc.setFill(Color.web("#dfe8c8", 0.25 + r.nextDouble() * 0.45));
                gc.fillOval(r.nextDouble() * viewW, r.nextDouble() * groundY * 0.5, s, s);
            }
        }
    }

    /** Cloud banks placed as in the art; day and night share one shape. */
    private static void paintVenusClouds(GraphicsContext gc, boolean dark) {
        // x, y of the base, width, height, round (cumulus) or flat band
        double[][] banks = {{-10, 215, 430, 95, 1}, {830, 205, 520, 90, 1},
                {0, 335, 440, 44, 0}, {830, 340, 520, 40, 0},
                {470, 240, 260, 34, 0}};
        for (int copy = -1; copy <= 1; copy++) {
            Random r = new Random(41);
            for (double[] bank : banks) {
                double x0 = bank[0] + copy * ART_W;
                boolean round = bank[4] > 0;
                int puffs = round ? 16 : 10;
                for (int i = 0; i < puffs; i++) {
                    double t = (i + r.nextDouble() * 0.6) / puffs;
                    double rx = round ? 46 + r.nextDouble() * 40 : 60 + r.nextDouble() * 40;
                    double ry = round ? rx * 0.6 : rx * 0.22;
                    double lift = round
                            ? bank[3] * (0.25 + 0.55 * Math.sin(t * Math.PI)) * (0.6 + r.nextDouble() * 0.4)
                            : bank[3] * 0.3;
                    double px = x0 + t * bank[2];
                    double py = bank[1] - lift;
                    gc.save();
                    gc.translate(px, py);
                    gc.scale(1, ry / rx);
                    Color body = dark ? Color.web("#06100f", 0.32) : Color.web("#cbc15e", 0.34);
                    gc.setFill(radial(0, 0, rx, body));
                    gc.fillOval(-rx, -rx, rx * 2, rx * 2);
                    Color rim = dark ? Color.web("#7d7d33", 0.12) : Color.web("#e4da82", 0.28);
                    gc.setFill(radial(-rx * 0.1, -rx * 0.35, rx * 0.65, rim));
                    gc.fillOval(-rx * 0.75, -rx, rx * 1.4, rx * 1.3);
                    gc.restore();
                }
            }
        }
    }

    /** Smooth rounded hills; whole sine cycles keep both edges equal for tiling. */
    private static void softHills(GraphicsContext gc, Color fill, double base,
                                  double amp, int cycles, double phase) {
        int steps = 112;
        double[] p = new double[(steps + 3) * 2];
        for (int i = 0; i <= steps; i++) {
            double t = i * Math.PI * 2 / steps;
            p[i * 2] = i * ART_W / steps;
            p[i * 2 + 1] = base - amp * (0.5 + 0.5 * Math.sin(t * cycles + phase))
                    - amp * 0.35 * Math.sin(t * (cycles * 2 + 1) + phase * 1.7);
        }
        p[steps * 2 + 2] = ART_W;
        p[steps * 2 + 3] = ART_GROUND;
        p[steps * 2 + 4] = 0;
        p[steps * 2 + 5] = ART_GROUND;
        land(gc, fill, p);
    }

    private static void paintVenusFar(GraphicsContext gc, boolean dark) {
        double n = dark ? 1 : 0;
        softHills(gc, Color.web(dark ? "#4e4a2c" : "#b9a63f"), 452, 30, 3, 0.9);
        softHills(gc, Color.web(dark ? "#45422a" : "#ad9b3b"), 470, 20, 4, 2.2);
        // volcano
        land(gc, vmix("#9a7a3c", "#2a2a22", n), 296, 500, 330, 462, 352, 440,
                366, 424, 380, 424, 396, 442, 420, 464, 450, 500);
        land(gc, vmix("#7f6230", "#1d1e19", n), 380, 424, 396, 442, 420, 464, 450, 500, 392, 500);
        land(gc, vmix("#ffa13a", "#ff8a2a", n), 364, 424, 373, 420, 382, 424, 373, 428);
        gc.setStroke(vmix("#e8742a", "#ff9a3a", n));
        gc.setLineWidth(2);
        gc.strokePolyline(new double[]{370, 358, 350, 344},
                new double[]{428, 446, 462, 482}, 4);
        gc.strokePolyline(new double[]{377, 384, 392, 400},
                new double[]{428, 448, 466, 486}, 4);
        // plume
        Random r = new Random(11);
        for (int i = 0; i < 16; i++) {
            double t = i / 15.0;
            double px = 373 + t * 26 + r.nextGaussian() * 10;
            double py = 420 - t * 130 + r.nextGaussian() * 6;
            double rad = 14 + t * 24 + r.nextDouble() * 8;
            gc.setFill(radial(px, py, rad, vmix("#8d8660", "#23251f", n).deriveColor(0, 1, 1, 0.9 - t * 0.35)));
            gc.fillOval(px - rad, py - rad, rad * 2, rad * 2);
        }
        gc.setFill(new LinearGradient(0, 440, 0, 500, false, CycleMethod.NO_CYCLE,
                new Stop(0, Color.TRANSPARENT),
                new Stop(1, vmix("#d6c960", "#6c6a30", n).deriveColor(0, 1, 1, dark ? 0.4 : 0.7))));
        gc.fillRect(250, 440, 260, 60);
    }

    private static void paintVenusNear(GraphicsContext gc, boolean dark) {
        double n = dark ? 1 : 0;
        softHills(gc, Color.web(dark ? "#403d25" : "#a38f38"), 486, 16, 5, 1.1);
        // distant refinery in the haze
        Color sil = vmix("#a08c3a", "#0e1417", n).deriveColor(0, 1, 1, 0.9);
        gc.setFill(sil);
        gc.fillRect(944, 468, 108, 32);
        gc.fillRect(988, 384, 9, 90);
        gc.fillRect(1018, 396, 8, 80);
        gc.fillRect(1040, 440, 6, 34);
        gc.fillRect(958, 436, 8, 40);
        gc.fillRoundRect(968, 410, 16, 62, 8, 8);
        gc.fillRoundRect(1002, 420, 14, 54, 7, 7);
        gc.fillRect(950, 456, 90, 14);
        gc.setStroke(sil);
        gc.setLineWidth(2);
        gc.strokeLine(962, 420, 962, 470);
        gc.strokeLine(1030, 430, 1048, 430);
        gc.strokeLine(1048, 430, 1048, 470);
        if (dark) {
            gc.setFill(Color.web("#ffa73c", 0.9));
            for (double lx : new double[]{970, 978, 986, 1030, 1038}) gc.fillRect(lx, 478, 5, 3);
            gc.fillOval(990, 380, 5, 5);
        }
        Random r = new Random(23);
        for (double[] plume : new double[][]{{992, 382}, {1022, 394}}) {
            for (int i = 0; i < 9; i++) {
                double t = i / 8.0;
                double px = plume[0] + t * 40 + r.nextGaussian() * 4;
                double py = plume[1] - t * 60;
                double rad = 7 + t * 12;
                gc.setFill(radial(px, py, rad, vmix("#8a8466", "#171a18", n)
                        .deriveColor(0, 1, 1, 0.85 - t * 0.5)));
                gc.fillOval(px - rad, py - rad, rad * 2, rad * 2);
            }
        }
        gc.setFill(new LinearGradient(0, 452, 0, 500, false, CycleMethod.NO_CYCLE,
                new Stop(0, Color.TRANSPARENT),
                new Stop(1, vmix("#c9bb55", "#5c5a2c", n).deriveColor(0, 1, 1, 0.85))));
        gc.fillRect(920, 452, 160, 48);
    }

    private static void arch(GraphicsContext gc, double x0, double x1, boolean dark) {
        double w = x1 - x0;
        double[] px = {x0, x0 + w * 0.25, x0 + w * 0.5, x0 + w * 0.75, x1};
        double[] py = {500, 486, 478, 486, 500};
        gc.setStroke(dark ? Color.web("#232a22") : Color.web("#6e5f2a"));
        gc.setLineWidth(2);
        gc.strokePolyline(px, py, 5);
        gc.strokeLine(x0 + w * 0.25, 486, x0 + w * 0.25, 500);
        gc.strokeLine(x0 + w * 0.5, 478, x0 + w * 0.5, 500);
        gc.strokeLine(x0 + w * 0.75, 486, x0 + w * 0.75, 500);
        gc.strokeLine(x0, 500, x0 + w * 0.5, 478);
        gc.strokeLine(x1, 500, x0 + w * 0.5, 478);
    }

    private static void windowStrip(GraphicsContext gc, double x, double y,
                                    double w, int panes, Color lit, boolean dark) {
        if (dark) glow(gc, x + w / 2, y + 5, w * 0.8, lit.deriveColor(0, 1, 1, 0.45));
        vbox(gc, x, y, w, 14, vmix("#4d3f38", "#241f22", dark ? 1 : 0));
        double pw = (w - 6) / panes;
        gc.setFill(dark ? lit : Color.web("#6e5a50"));
        for (int i = 0; i < panes; i++) gc.fillRect(x + 3 + i * pw + 1, y + 3, pw - 2, 8);
    }

    /** Three refineries and two lattice bridges, placed as in the art. */
    private static void paintVenusScene(GraphicsContext gc, boolean dark) {
        double n = dark ? 1 : 0;
        Color gl = vmix("#d4b440", "#9d8337", n);
        Color gd = vmix("#a8852f", "#755f27", n);
        Color roof = vmix("#c19f37", "#8a7230", n);
        Color pipeC = vmix("#7c6068", "#4b4a56", n);
        Color door = vmix("#6c5a52", "#2f2c2c", n);
        Color amber = Color.web("#ffb43c");
        Color cyan = Color.web("#8ef6ee");

        arch(gc, 692, 757, dark);
        arch(gc, 1074, 1110, dark);

        // refinery A
        vpipe(gc, pipeC, 9, 222, 424, 222, 394, 232, 386, 248, 386, 258, 394, 258, 424);
        vpart(gc, roof, 175, 434, 183, 410, 240, 410, 250, 434);
        vpart(gc, gl, 160, 500, 160, 432, 216, 432, 216, 500);
        vpart(gc, gd, 216, 432, 272, 432, 272, 500, 216, 500);
        vpart(gc, roof, 178, 500, 178, 446, 202, 446, 202, 500);
        gc.setStroke(VENUS_LINE.deriveColor(0, 1, 1, 0.6));
        gc.setLineWidth(1.5);
        for (double ly = 452; ly < 496; ly += 6) gc.strokeLine(180, ly, 200, ly);
        windowStrip(gc, 224, 441, 42, 4, amber, dark);
        vpart(gc, door, 238, 500, 238, 468, 262, 468, 262, 500);
        vpipe(gc, pipeC, 9, 272, 460, 288, 460, 288, 500);
        gc.setStroke(VENUS_LINE);
        gc.setLineWidth(2);
        gc.strokeLine(186, 410, 186, 392);

        // refinery B
        vbox(gc, 534, 388, 20, 42, roof);
        vbox(gc, 531, 384, 26, 6, gd);
        vbox(gc, 567, 398, 20, 32, roof);
        vbox(gc, 564, 394, 26, 6, gd);
        vbox(gc, 597, 374, 20, 56, roof);
        vbox(gc, 594, 370, 26, 6, gd);
        vpart(gc, gl, 512, 500, 512, 428, 570, 428, 570, 500);
        vpart(gc, gd, 570, 428, 632, 428, 632, 500, 570, 500);
        vbox(gc, 510, 424, 124, 6, roof);
        windowStrip(gc, 520, 441, 45, 4, amber, dark);
        windowStrip(gc, 583, 441, 42, 4, amber, dark);
        vpart(gc, roof, 527, 500, 527, 462, 558, 462, 558, 500);
        vpart(gc, door, 531, 500, 531, 467, 554, 467, 554, 500);
        vbox(gc, 595, 462, 9, 38, pipeC);
        vpipe(gc, pipeC, 9, 512, 464, 497, 464, 490, 472, 490, 500);
        vpipe(gc, pipeC, 9, 632, 449, 645, 449, 653, 457, 653, 500);
        vpipe(gc, pipeC, 7, 608, 481, 650, 481);

        // refinery C
        gc.save();
        gc.translate(-64, 0);
        vpipe(gc, pipeC, 9, 1170, 432, 1170, 406, 1180, 398, 1196, 398, 1206, 406, 1206, 432);
        vpart(gc, roof, 1176, 434, 1184, 422, 1236, 422, 1246, 434);
        vbox(gc, 1236, 388, 16, 40, pipeC);
        vbox(gc, 1233, 384, 22, 6, gd);
        vpart(gc, gl, 1152, 500, 1152, 432, 1217, 432, 1217, 500);
        vpart(gc, gd, 1217, 432, 1277, 432, 1277, 500, 1217, 500);
        windowStrip(gc, 1161, 446, 48, 4, cyan, dark);
        vpart(gc, roof, 1162, 500, 1162, 466, 1206, 466, 1206, 500);
        vpart(gc, door, 1166, 500, 1166, 471, 1203, 471, 1203, 500);
        vbox(gc, 1236, 450, 26, 32, vmix("#6c5a5e", "#3c3a42", n));
        gc.setStroke(VENUS_LINE.deriveColor(0, 1, 1, 0.7));
        gc.setLineWidth(1.5);
        for (double ly = 456; ly < 480; ly += 5) gc.strokeLine(1239, ly, 1259, ly);
        vpipe(gc, pipeC, 9, 1152, 464, 1136, 464, 1121, 474, 1121, 500);
        vpipe(gc, pipeC, 9, 1277, 472, 1290, 472, 1299, 482, 1299, 500);
        gc.restore();

        // loose rocks
        double[][] rocks = {{130, 22}, {300, 26}, {650, 16}, {660, 30}, {1090, 18}, {1320, 24}};
        for (double[] rock : rocks) {
            double x = rock[0];
            double w = rock[1];
            vpart(gc, vmix("#a8852f", "#5f5230", n), x, 500, x + w * 0.2, 500 - w * 0.4,
                    x + w * 0.6, 500 - w * 0.5, x + w, 500);
        }
    }

    /** Smoke, blinking beacons and a few night-only glows. */
    private static void paintVenusFx(GraphicsContext gc, double n, double time) {
        double[][] stacks = {{544, 384}, {577, 394}, {607, 370}, {1180, 384}};
        for (int s = 0; s < stacks.length; s++) {
            for (int i = 0; i < 11; i++) {
                double t = (i / 11.0 + time * 0.045 + s * 0.31) % 1;
                double r = 6 + t * 20;
                double px = stacks[s][0] + t * 44 + Math.sin(i * 2.1 + t * 5 + s) * 6;
                double py = stacks[s][1] - t * 115;
                Color c = (i % 3 == 0 ? mix("#e9e4c8", "#3a3d38", n) : mix("#7d786a", "#1b1f1c", n))
                        .deriveColor(0, 1, 1, 0.75 * (1 - t));
                gc.setFill(radial(px, py, r, c));
                gc.fillOval(px - r, py - r, r * 2, r * 2);
            }
        }
        if (n <= 0) return;
        gc.setGlobalAlpha(n * (0.55 + 0.45 * Math.sin(time * 3)));
        marsLamp(gc, 186, 390, "#ff5148");
        marsLamp(gc, 607, 368, "#ff5148");
        marsLamp(gc, 1244, 382, "#ff5148");
        gc.setGlobalAlpha(1);
    }

    private static void paintLightning(GraphicsContext gc, double viewW,
                                       double groundY, double n, double time) {
        double period = 6.5;
        long index = (long) Math.floor(time / period);
        double t = time - index * period;
        double flash = t < 0.10 ? 1 - t / 0.10
                : (t > 0.22 && t < 0.32 ? 1 - (t - 0.22) / 0.10 : 0);
        if (flash <= 0) return;
        Random r = new Random(index * 31 + 7);
        double x = viewW * (index % 2 == 0 ? 0.09 + r.nextDouble() * 0.1
                : 0.72 + r.nextDouble() * 0.2);
        double y = groundY * 0.12;
        gc.setFill(Color.web("#e4ff9a", 0.10 * flash * n));
        gc.fillRect(0, 0, viewW, groundY);
        gc.setStroke(Color.web("#f3ffc4", 0.9 * flash * n));
        gc.setLineWidth(2);
        while (y < groundY * 0.78) {
            double nx = x + r.nextDouble() * 34 - 17;
            double ny = y + 14 + r.nextDouble() * 22;
            gc.strokeLine(x, y, nx, ny);
            if (r.nextInt(6) == 0) gc.strokeLine(nx, ny, nx + r.nextDouble() * 40 - 20, ny + 30);
            x = nx;
            y = ny;
        }
    }

    // ---------- Uranus (floating cryo-haze listening posts, day/night) ----------

    private static final Color U_LINE = Color.web("#1b2a33");
    private static final double U_DECK_HEIGHT = 24;

    private static void ubox(GraphicsContext gc, double x, double y,
                             double w, double h, Color fill) {
        gc.setFill(fill);
        gc.fillRect(x, y, w, h);
        gc.setStroke(U_LINE);
        gc.setLineWidth(1.5);
        gc.strokeRect(x, y, w, h);
    }

    private static void uround(GraphicsContext gc, double x, double y,
                               double w, double h, double r, Color fill) {
        gc.setFill(fill);
        gc.fillRoundRect(x, y, w, h, r, r);
        gc.setStroke(U_LINE);
        gc.setLineWidth(1.8);
        gc.strokeRoundRect(x, y, w, h, r, r);
    }

    private static void upoly(GraphicsContext gc, Color fill, double... p) {
        double[] px = new double[p.length / 2];
        double[] py = new double[p.length / 2];
        for (int i = 0; i < px.length; i++) {
            px[i] = p[i * 2];
            py[i] = p[i * 2 + 1];
        }
        gc.setFill(fill);
        gc.fillPolygon(px, py, px.length);
        gc.setStroke(U_LINE);
        gc.setLineWidth(1.8);
        gc.strokePolygon(px, py, px.length);
    }

    private static void uline(GraphicsContext gc, Color c, double w,
                              double x0, double y0, double x1, double y1) {
        gc.setStroke(U_LINE);
        gc.setLineWidth(w + 2);
        gc.strokeLine(x0, y0, x1, y1);
        gc.setStroke(c);
        gc.setLineWidth(w);
        gc.strokeLine(x0, y0, x1, y1);
    }

    /** Thruster exhaust hanging below a pod. */
    private static void uflame(GraphicsContext gc, double cx, double top,
                               double len, double w, double night) {
        boolean dark = night > 0.5;
        gc.setFill(new LinearGradient(0, top, 0, top + len, false,
                CycleMethod.NO_CYCLE,
                new Stop(0, Color.web(dark ? "#d4f8ff" : "#eefcff", 0.95)),
                new Stop(0.5, Color.web("#7fd8f0", dark ? 0.55 : 0.45)),
                new Stop(1, Color.TRANSPARENT)));
        gc.fillPolygon(new double[]{cx - w, cx + w, cx + w * 0.35, cx - w * 0.35},
                new double[]{top, top, top + len, top + len}, 4);
        if (dark) glow(gc, cx, top + len * 0.3, w * 3.4, Color.web("#7fe0ff", 0.33));
    }

    /** Thruster pod hanging under a deck, with its flame. */
    private static void upod(GraphicsContext gc, double cx, double top,
                             double night) {
        upoly(gc, vmix("#3d5260", "#1f2f3a", night),
                cx - 17, top, cx + 17, top, cx + 12, top + 18, cx - 12, top + 18);
        ubox(gc, cx - 14, top + 18, 28, 6, vmix("#2b3c47", "#16222b", night));
        gc.setFill(Color.web("#ffb35c", night > 0.5 ? 0.95 : 0.65));
        gc.fillRect(cx - 9, top + 21, 18, 2.5);
        uflame(gc, cx, top + 24, 56, 9, night);
    }

    private static void ulamp(GraphicsContext gc, double x, double y,
                              String color, double night) {
        if (night > 0.5) glow(gc, x, y, 10, Color.web(color, 0.65));
        gc.setFill(Color.web(color));
        gc.fillOval(x - 2.5, y - 2.5, 5, 5);
    }

    // ----- floating decks, ledges, obstacles -----

    /** Main walkway: snowy steel deck with machinery and thrusters beneath. */
    private void paintUranusDeck(GraphicsContext gc, double x, double y,
                                 double width, double night) {
        double abs0 = chunkWorldX + x;
        Color snow = vmix("#dff5f7", "#b6d9df", night);
        Color snow2 = vmix("#c5e4e9", "#8cb2bb", night);
        Color top = vmix("#8fa5ad", "#5f7885", night);
        Color face = vmix("#5c7380", "#34495a", night);
        Color iron = vmix("#34495a", "#1a2a35", night);

        // machinery under the deck: tanks, cables and thruster pods
        for (long c = (long) Math.floor(abs0 / 260) - 1; c * 260 < abs0 + width + 260; c++) {
            Random r = cellRandom(c, 31);
            double cx = c * 260 + 60 + r.nextDouble() * 150 - abs0 + x;
            double w = 80 + r.nextDouble() * 60;
            if (cx - w / 2 < x + 6 || cx + w / 2 > x + width - 6) continue;
            uround(gc, cx - w / 2, y + 50, w, 36, 18, iron);
            gc.setFill(Color.web("#ffffff", 0.10));
            gc.fillRoundRect(cx - w / 2 + 8, y + 54, w - 16, 5, 4, 4);
            ubox(gc, cx - 6, y + 46, 12, 8, face);
        }
        for (long c = (long) Math.floor(abs0 / 340) - 1; c * 340 < abs0 + width + 340; c++) {
            Random r = cellRandom(c, 32);
            double cx = c * 340 + 70 + r.nextDouble() * 200 - abs0 + x;
            if (cx < x + 28 || cx > x + width - 28) continue;
            upod(gc, cx, y + 70, night);
            // cable looping towards the next pod
            gc.setStroke(U_LINE);
            gc.setLineWidth(2.4);
            gc.beginPath();
            gc.moveTo(cx - 14, y + 58);
            gc.bezierCurveTo(cx - 40, y + 118, cx - 90, y + 118, cx - 118, y + 60);
            gc.stroke();
        }

        // front face with panel plates
        gc.setFill(face);
        gc.fillRect(x, y + 28, width, 24);
        gc.setStroke(U_LINE);
        gc.setLineWidth(1.5);
        gc.strokeLine(x, y + 52, x + width, y + 52);
        gc.setFill(Color.web("#000000", 0.25));
        for (long c = (long) Math.floor(abs0 / 54); c * 54 < abs0 + width; c++) {
            gc.fillOval(c * 54 - abs0 + x + 8, y + 40, 3.5, 3.5);
        }
        // steel top plate with seams
        gc.setFill(top);
        gc.fillRect(x, y + 8, width, 22);
        gc.setStroke(vmix("#5d7380", "#3a4f5c", night));
        gc.setLineWidth(1.3);
        for (long c = (long) Math.floor(abs0 / 110); c * 110 < abs0 + width; c++) {
            double px = c * 110 - abs0 + x;
            if (px >= x && px <= x + width) gc.strokeLine(px, y + 9, px, y + 29);
        }
        gc.setStroke(U_LINE);
        gc.setLineWidth(1.5);
        gc.strokeLine(x, y + 29, x + width, y + 29);

        // snow cap with a bumpy lower edge, and icicles on the front
        int steps = (int) Math.ceil(width / 8);
        double[] px = new double[steps + 3];
        double[] py = new double[steps + 3];
        for (int i = 0; i <= steps; i++) {
            double local = Math.min(width, i * 8.0);
            double a = abs0 + local;
            px[i] = x + local;
            py[i] = y + 11 + 3 * Math.sin(a / 17) + 2 * Math.sin(a / 5.3);
        }
        px[steps + 1] = x + width;
        py[steps + 1] = y - 3;
        px[steps + 2] = x;
        py[steps + 2] = y - 3;
        gc.setFill(snow);
        gc.fillPolygon(px, py, px.length);
        gc.setFill(snow2);
        for (long c = (long) Math.floor(abs0 / 70); c * 70 < abs0 + width; c++) {
            Random r = cellRandom(c, 33);
            double sx = c * 70 + r.nextDouble() * 60 - abs0 + x;
            if (sx < x || sx > x + width - 30) continue;
            gc.fillOval(sx, y - 5, 18 + r.nextDouble() * 26, 7);
        }
        gc.setStroke(U_LINE.deriveColor(0, 1, 1, 0.5));
        gc.setLineWidth(1.2);
        gc.strokePolyline(px, py, steps + 1);
        for (long c = (long) Math.floor(abs0 / 34); c * 34 < abs0 + width; c++) {
            Random r = cellRandom(c, 34);
            if (r.nextInt(3) == 0) continue;
            double ix = c * 34 + r.nextDouble() * 30 - abs0 + x;
            if (ix < x + 3 || ix > x + width - 3) continue;
            double len = 8 + r.nextDouble() * 24;
            upoly(gc, Color.web(night > 0.5 ? "#a9d3dd" : "#d4eef4", 0.92),
                    ix - 3, y + 24, ix + 3, y + 24, ix + 0.5, y + 24 + len);
        }

        // railing along most of the deck
        Color rail = vmix("#6f8a97", "#476272", night);
        for (long c = (long) Math.floor(abs0 / 240); c * 240 < abs0 + width; c++) {
            if (cellRandom(c, 40).nextInt(4) == 0) continue;
            double a0 = Math.max(x, c * 240 - abs0 + x + 8);
            double a1 = Math.min(x + width, c * 240 - abs0 + x + 232);
            if (a1 - a0 < 20) continue;
            uline(gc, rail, 2.4, a0, y - 34, a1, y - 34);
            uline(gc, rail, 2.0, a0, y - 17, a1, y - 17);
            for (double postX = a0; postX <= a1 + 0.5; postX += 60) {
                uline(gc, rail, 2.6, postX, y - 36, postX, y + 2);
            }
        }
    }

    /** Small floating catwalk: grate, truss and two thruster pods. */
    private void paintUranusLedge(GraphicsContext gc, double x, double y,
                                  double width, PlatformerTile tile, double night) {
        double h = tile.height();
        Color steel = vmix("#6f8793", "#3e5463", night);
        for (double cx : new double[]{x + width * 0.2, x + width * 0.8}) {
            upod(gc, cx, y + h + 8, night);
        }
        // truss
        gc.setStroke(U_LINE);
        gc.setLineWidth(1.6);
        double top = y + 10;
        double bottom = y + h + 12;
        gc.strokeLine(x + 3, top, x + width - 3, top);
        gc.strokeLine(x + 3, bottom, x + width - 3, bottom);
        for (double tx = x + 3; tx < x + width - 3; tx += 24) {
            double next = Math.min(x + width - 3, tx + 24);
            gc.strokeLine(tx, top, next, bottom);
            gc.strokeLine(tx, bottom, next, top);
            gc.strokeLine(tx, top, tx, bottom);
        }
        // grate deck and snow
        ubox(gc, x, y, width, 11, steel);
        gc.setStroke(U_LINE.deriveColor(0, 1, 1, 0.55));
        gc.setLineWidth(1);
        for (double gx = x + 8; gx < x + width - 4; gx += 9) {
            gc.strokeLine(gx, y + 3, gx - 3, y + 9);
        }
        gc.setFill(vmix("#dff5f7", "#b6d9df", night));
        gc.fillRoundRect(x + 2, y - 3, width - 4, 6, 6, 6);
        for (double ix = x + 12; ix < x + width - 8; ix += 31) {
            double len = 6 + (ix * 7 % 11);
            upoly(gc, Color.web(night > 0.5 ? "#a9d3dd" : "#d4eef4", 0.92),
                    ix - 2.5, y + 8, ix + 2.5, y + 8, ix, y + 8 + len);
        }
        ulamp(gc, x + 5, y - 7, "#ffcf6a", night);
        ulamp(gc, x + width - 5, y - 7, "#64e6ff", night);
    }

    /** Edges of floating islands: end plate, hanging pod and a lamp post. */
    public void paintDeckEdges(GraphicsContext gc, PlatformerState state,
                               double worldX, double chunkWidth,
                               double viewHeight, double night) {
        chunkWorldX = worldX;
        List<PlatformerTile> ground = new ArrayList<>();
        for (PlatformerTile tile : state.getTiles()) {
            if (tile.kind() == PlatformerTile.Kind.GROUND) ground.add(tile);
        }
        ground.sort(Comparator.comparingDouble(PlatformerTile::x));
        for (int i = 0; i < ground.size(); i++) {
            PlatformerTile t = ground.get(i);
            boolean leftOpen = i == 0
                    || t.x() - (ground.get(i - 1).x() + ground.get(i - 1).width()) > 8;
            boolean rightOpen = i == ground.size() - 1
                    || ground.get(i + 1).x() - (t.x() + t.width()) > 8;
            if (leftOpen) deckEdge(gc, t.x() - worldX, chunkWidth, t.y(), -1, night);
            if (rightOpen) {
                deckEdge(gc, t.x() + t.width() - worldX, chunkWidth, t.y(), 1, night);
            }
        }
    }

    private void deckEdge(GraphicsContext gc, double ex, double chunkWidth,
                          double y, int dir, double night) {
        if (ex < -40 || ex > chunkWidth + 40) return;
        double x0 = dir > 0 ? ex - 9 : ex;
        ubox(gc, x0, y + 6, 9, 48, vmix("#4a5f6c", "#2a3c48", night));
        upod(gc, ex - dir * 30, y + 72, night);
        gc.setStroke(U_LINE);
        gc.setLineWidth(2.4);
        gc.beginPath();
        gc.moveTo(ex - dir * 6, y + 40);
        gc.bezierCurveTo(ex + dir * 6, y + 90, ex + dir * 22, y + 100, ex + dir * 16, y + 130);
        gc.stroke();
        Color rail = vmix("#6f8a97", "#476272", night);
        uline(gc, rail, 2.6, ex - dir * 8, y - 38, ex - dir * 8, y + 2);
        ulamp(gc, ex - dir * 8, y - 40, dir > 0 ? "#ffcf6a" : "#64e6ff", night);
    }

    /** Frozen cargo, cryo tanks or an ice cluster standing on the deck. */
    private void paintUranusObstacle(GraphicsContext gc, double x, double y,
                                     double width, PlatformerTile tile,
                                     double night) {
        double h = tile.height();
        double half = width / 2;
        int style = Math.floorMod((int) (tile.x() / 100), 3);
        Color snow = vmix("#e8f6f8", "#b6d9df", night);
        if (style == 0) {
            for (int i = 0; i < 2; i++) {
                double left = x + i * half;
                ubox(gc, left, y, half, h, vmix("#6e8896", "#3b5160", night));
                gc.setStroke(U_LINE.deriveColor(0, 1, 1, 0.55));
                gc.setLineWidth(1.4);
                for (double lx = left + 6; lx < left + half - 3; lx += 7) {
                    gc.strokeLine(lx, y + 5, lx, y + h - 3);
                }
                gc.setFill(vmix("#f0a24a", "#b87a38", night));
                gc.fillRect(left, y + h - 8, half, 4);
            }
        } else if (style == 1) {
            for (int i = 0; i < 2; i++) {
                double left = x + i * half + 2;
                uround(gc, left, y, half - 4, h, 10, vmix("#86a8b6", "#46606e", night));
                gc.setFill(vmix("#64e6ff", "#7fefff", night));
                gc.fillRect(left, y + h / 2 - 3, half - 4, 6);
                if (night > 0.5) glow(gc, left + half / 2 - 2, y + h / 2, 22, Color.web("#64e6ff", 0.35));
            }
        } else {
            upoly(gc, vmix("#bfe6ef", "#7fb2c2", night), x, y + h, x + 4, y + h * 0.45,
                    x + width * 0.28, y, x + width * 0.5, y + h * 0.35,
                    x + width * 0.72, y + 2, x + width, y + h * 0.5, x + width, y + h);
            upoly(gc, vmix("#e6f8fb", "#a9d3dd", night), x + width * 0.28, y,
                    x + width * 0.5, y + h * 0.35, x + width * 0.4, y + h * 0.8,
                    x + width * 0.12, y + h * 0.6);
        }
        gc.setFill(snow);
        gc.fillRoundRect(x + 1, y - 3, width - 2, 6, 6, 6);
        if (night > 0.5) ulamp(gc, x + half, y - 7, "#ffcf6a", night);
    }

    // ----- backdrop -----

    private static Backdrop uranusDay;
    private static Backdrop uranusNight;
    private static double uranusW = -1;
    private static double uranusH = -1;
    private static double uranusGround = -1;

    /** Uranus sky, cloud sea and listening posts, painted in SCREEN coordinates. */
    public static void paintUranusBackground(GraphicsContext gc, double cameraX,
                                             double viewW, double viewH,
                                             double groundY) {
        double n = nightFactor();
        double time = (System.nanoTime() - start) / 1e9;
        if (uranusDay == null || viewW != uranusW || viewH != uranusH
                || Math.abs(groundY - uranusGround) >= 0.5) {
            uranusDay = buildUranusBackdrop(viewW, viewH, groundY, false);
            uranusNight = buildUranusBackdrop(viewW, viewH, groundY, true);
            uranusW = viewW;
            uranusH = viewH;
            uranusGround = groundY;
        }
        double k = groundY / ART_GROUND;
        double span = Math.ceil(ART_W * k);
        gc.save();
        blend(gc, uranusDay.sky, uranusNight.sky, n, 0, 0);
        tileFade(gc, uranusDay.clouds, uranusNight.clouds, n, cameraX * 0.03, viewW, span);
        tile(gc, uranusDay.far, uranusNight.far, n, cameraX * 0.12, viewW, span);
        tile(gc, uranusDay.dunes, uranusNight.dunes, n, cameraX * 0.10, viewW, span);
        tile(gc, uranusDay.near, uranusNight.near, n, cameraX * 0.45, viewW, span);
        tile(gc, uranusDay.peaks, uranusNight.peaks, n, cameraX * 0.22, viewW, span);
        tile(gc, uranusDay.scene, uranusNight.scene, n, cameraX, viewW, span);
        tile(gc, uranusDay.sea, uranusNight.sea, n, cameraX * 0.40, viewW, span);
        for (double x = -(cameraX % span) - span; x < viewW; x += span) {
            gc.save();
            gc.translate(x, 0);
            gc.scale(k, k);
            paintUranusFx(gc, n, time);
            gc.restore();
        }
        gc.restore();
    }

    private static Backdrop buildUranusBackdrop(double viewW, double viewH,
                                                double groundY, boolean dark) {
        Backdrop b = new Backdrop();
        double k = groundY / ART_GROUND;
        int w = (int) Math.ceil(viewW);
        int h = (int) Math.ceil(viewH);
        int g = (int) Math.ceil(groundY);
        int span = (int) Math.ceil(ART_W * k);
        double artH = viewH / k + 20;
        b.sky = renderImage(w, h, c -> paintUranusSky(c, viewW, viewH, groundY, dark));
        b.clouds = renderImage(span, g, c -> {
            c.scale(k, k);
            paintUranusClouds(c, dark);
        });
        b.far = renderImage(span, g, c -> {
            c.scale(k, k);
            paintUranusTowers(c, dark);
        });
        b.dunes = renderImage(span, h, c -> {
            c.scale(k, k);
            paintUranusSea(c, 415, artH, dark, 0, 5);
        });
        b.near = renderImage(span, g, c -> {
            c.scale(k, k);
            paintUranusStations(c, dark);
        });
        b.peaks = renderImage(span, h, c -> {
            c.scale(k, k);
            paintUranusSea(c, 480, artH, dark, 1, 6);
        });
        b.scene = renderImage(span, g, c -> {
            c.scale(k, k);
            paintUranusScene(c, dark);
        });
        b.sea = renderImage(span, h, c -> {
            c.scale(k, k);
            paintUranusSea(c, 548, artH, dark, 2, 7);
        });
        return b;
    }

    private static void paintUranusSky(GraphicsContext gc, double viewW,
                                       double viewH, double groundY, boolean dark) {
        String[] c = dark
                ? new String[]{"#07151e", "#0a1823", "#152b39", "#243f4a", "#3a6574"}
                : new String[]{"#75aebb", "#83bbc1", "#a2d2d2", "#bddcd9", "#d3ece8"};
        double[] at = {0, 0.28, 0.52, 0.76, 1.0};
        Stop[] stops = new Stop[at.length];
        for (int i = 0; i < at.length; i++) stops[i] = new Stop(at[i], Color.web(c[i]));
        gc.setFill(new LinearGradient(0, 0, 0, groundY, false,
                CycleMethod.NO_CYCLE, stops));
        gc.fillRect(0, 0, viewW, viewH);

        double k = groundY / ART_GROUND;
        gc.save();
        gc.scale(k, k);
        // curved light streaks of the planet's ring
        gc.setLineCap(StrokeLineCap.ROUND);
        for (int i = 0; i < 11; i++) {
            double x0 = 770 + i * 12;
            gc.setStroke(dark ? Color.web("#a6e4f2", 0.08 + 0.03 * (i % 3))
                    : Color.web("#ffffff", 0.16 + 0.05 * (i % 3)));
            gc.setLineWidth(4 + (i % 4) * 4);
            gc.beginPath();
            gc.moveTo(x0, -10);
            gc.bezierCurveTo(x0 - 18, 130, x0 - 70 - i * 3, 250, x0 - 120 - i * 7, 410);
            gc.stroke();
        }
        gc.setLineCap(StrokeLineCap.BUTT);
        if (dark) {
            Random r = new Random(29);
            for (int i = 0; i < 170; i++) {
                double s = 0.7 + r.nextDouble() * 1.5;
                gc.setFill(Color.web("#e8f4ff", 0.25 + r.nextDouble() * 0.65));
                gc.fillOval(r.nextDouble() * viewW / k, r.nextDouble() * 300, s, s);
            }
        }
        gc.restore();
    }

    /** Wispy clouds in the upper sky; day and night share one shape. */
    private static void paintUranusClouds(GraphicsContext gc, boolean dark) {
        double[][] banks = {{-30, 150, 400, 46}, {1000, 90, 360, 42},
                {190, 215, 320, 30}, {470, 120, 260, 26}, {760, 235, 300, 28}};
        for (int copy = -1; copy <= 1; copy++) {
            Random r = new Random(17);
            for (double[] bank : banks) {
                for (int i = 0; i < 10; i++) {
                    double t = (i + r.nextDouble() * 0.6) / 10;
                    double rx = 55 + r.nextDouble() * 50;
                    double px = bank[0] + copy * ART_W + t * bank[2];
                    double py = bank[1] - Math.sin(t * Math.PI) * bank[3] * (0.4 + r.nextDouble() * 0.6);
                    gc.save();
                    gc.translate(px, py);
                    gc.scale(1, 0.28);
                    gc.setFill(radial(0, 0, rx, dark ? Color.web("#5a8a9b", 0.12)
                            : Color.web("#f2fbfb", 0.38)));
                    gc.fillOval(-rx, -rx, rx * 2, rx * 2);
                    gc.restore();
                }
            }
        }
    }

    /** Rolling cloud banks below the walkway; the layers differ in depth. */
    private static void paintUranusSea(GraphicsContext gc, double y0, double artH,
                                       boolean dark, int layer, long seed) {
        String[] bodyDay = {"#a4ccd1", "#8bb8c0", "#70a3ae"};
        String[] bodyNight = {"#24505e", "#1b3f4c", "#122c38"};
        String[] hiDay = {"#f4fbfa", "#e9f5f4", "#def0ef"};
        String[] hiNight = {"#4f8597", "#3e7183", "#2c5868"};
        Color body = dark ? Color.web(bodyNight[layer]) : Color.web(bodyDay[layer]);
        Color hi = dark ? Color.web(hiNight[layer]) : Color.web(hiDay[layer]);
        Color shade = dark ? Color.web("#0a1c26") : Color.web("#6c9aa5");
        gc.setFill(body);
        gc.fillRect(0, y0 + 80, ART_W, artH - y0);
        Random r = new Random(seed);
        int count = 13;
        for (int row = 0; row < 4; row++) {
            for (int i = 0; i < count; i++) {
                double x = (i + r.nextDouble() * 0.8) * ART_W / count;
                double rad = 50 + r.nextDouble() * 62;
                double y = y0 + row * 48 + r.nextDouble() * 24;
                for (int copy = -1; copy <= 1; copy++) {
                    gc.save();
                    gc.translate(x + copy * ART_W, y);
                    gc.scale(1, 0.62);
                    gc.setFill(radial(0, rad * 0.35, rad, body.deriveColor(0, 1, 1, 1)));
                    gc.fillOval(-rad, -rad * 0.65, rad * 2, rad * 2);
                    gc.setFill(radial(-rad * 0.12, -rad * 0.2, rad * 0.8,
                            (row == 0 ? hi : hi.interpolate(body, 0.4)).deriveColor(0, 1, 1, 0.95)));
                    gc.fillOval(-rad * 0.95, -rad * 0.95, rad * 1.9, rad * 1.5);
                    gc.setFill(radial(rad * 0.2, rad * 0.55, rad * 0.7,
                            shade.deriveColor(0, 1, 1, 0.22)));
                    gc.fillOval(-rad * 0.5, rad * 0.1, rad * 1.5, rad * 0.9);
                    gc.restore();
                }
            }
        }
    }

    private static Color hz(String day, String night, double n) {
        return vmix(day, night, n).interpolate(
                Color.web(n > 0.5 ? "#0e2230" : "#a2cdd1"), 0.22);
    }

    private static void umast(GraphicsContext gc, double cx, double top,
                              double bottom, double half, Color c) {
        gc.setStroke(U_LINE);
        gc.setLineWidth(3.4);
        gc.strokeLine(cx - half, bottom, cx - half * 0.5, top);
        gc.strokeLine(cx + half, bottom, cx + half * 0.5, top);
        gc.setStroke(c);
        gc.setLineWidth(1.6);
        gc.strokeLine(cx - half, bottom, cx - half * 0.5, top);
        gc.strokeLine(cx + half, bottom, cx + half * 0.5, top);
        double step = 20;
        for (double y = bottom; y > top + step; y -= step) {
            double f0 = (bottom - y) / (bottom - top);
            double f1 = (bottom - y + step) / (bottom - top);
            double a0 = half + (half * 0.5 - half) * f0;
            double a1 = half + (half * 0.5 - half) * f1;
            gc.strokeLine(cx - a0, y, cx + a1, y - step);
            gc.strokeLine(cx + a0, y, cx - a1, y - step);
        }
    }

    private static void uwindow(GraphicsContext gc, double x, double y,
                                double w, double h, boolean cyan, double n) {
        if (n > 0.5) glow(gc, x + w / 2, y + h / 2, w * 1.2,
                Color.web(cyan ? "#6fe8ff" : "#ffc86a", 0.5));
        gc.setFill(Color.web(n > 0.5 ? (cyan ? "#bdf7ff" : "#ffd98a")
                : (cyan ? "#bff3f6" : "#d9cf9a")));
        gc.fillRoundRect(x, y, w, h, 5, 5);
        gc.setStroke(U_LINE);
        gc.setLineWidth(1.5);
        gc.strokeRoundRect(x, y, w, h, 5, 5);
    }

    private static void ustairs(GraphicsContext gc, double x0, double y0,
                                double x1, double y1, Color c) {
        uline(gc, c, 12, x0, y0 + 6, x1, y1 + 6);
        gc.setStroke(U_LINE);
        gc.setLineWidth(1.2);
        int steps = 11;
        for (int i = 0; i <= steps; i++) {
            double t = i / (double) steps;
            double sx = x0 + (x1 - x0) * t;
            double sy = y0 + (y1 - y0) * t;
            gc.strokeLine(sx, sy, sx - 4, sy + 12);
        }
        uline(gc, c, 2.2, x0, y0 - 18, x1, y1 - 18);
        uline(gc, c, 1.8, x0, y0 - 6, x1, y1 - 6);
    }

    /** Distant floating towers, hidden at the base by the far cloud bank. */
    private static void paintUranusTowers(GraphicsContext gc, boolean dark) {
        double n = dark ? 1 : 0;
        Color hull = hz("#7f9fab", "#25394a", n);
        Color lit = hz("#a3bfc8", "#3d5565", n);
        gc.save();
        gc.translate(0, -12);
        for (double[] t : new double[][]{{172, 345, 0.55}, {1175, 255, 1.0}}) {
            double cx = t[0];
            double top = t[1];
            double s = t[2];
            umast(gc, cx, top + 36 * s, 470, 9 * s, lit);
            uline(gc, lit, 1.6, cx, top, cx, top - 34 * s);
            upoly(gc, hull, cx - 30 * s, top + 8 * s, cx + 30 * s, top + 8 * s,
                    cx + 24 * s, top + 36 * s, cx - 24 * s, top + 36 * s);
            uround(gc, cx - 36 * s, top - 10 * s, 72 * s, 24 * s, 8, hull);
            for (int i = 0; i < 4; i++) {
                gc.setFill(Color.web(dark ? "#ffc86a" : "#dfe9d2", dark ? 0.9 : 0.8));
                gc.fillRect(cx - 28 * s + i * 14 * s, top - 3 * s, 9 * s, 6 * s);
            }
            if (dark) ulamp(gc, cx, top - 36 * s, "#64e6ff", 1);
        }
        gc.restore();
    }

    private static void udeck(GraphicsContext gc, double x0, double x1, double y,
                              double thick, double n, boolean pods) {
        Color steel = hz("#8197a3", "#33495a", n);
        Color hull = hz("#586f7d", "#22333f", n);
        Color snow = hz("#e3f3f5", "#9cc0ca", n);
        double w = x1 - x0;
        ubox(gc, x0, y, w, thick, hull);
        ubox(gc, x0 + 2, y - 8, w - 4, 10, steel);
        gc.setFill(snow);
        gc.fillRoundRect(x0, y - 12, w, 8, 7, 7);
        for (double ix = x0 + 12; ix < x1 - 8; ix += 26) {
            double len = 6 + (ix * 7 % 13);
            upoly(gc, Color.web(n > 0.5 ? "#a9d3dd" : "#d4eef4", 0.9),
                    ix - 3, y - 2, ix + 3, y - 2, ix, y - 2 + len);
        }
        if (pods) {
            upod(gc, x0 + w * 0.2, y + thick, n);
            upod(gc, x0 + w * 0.8, y + thick, n);
        }
    }

    /** Floating pods and the raised platforms, drawn hazier than the foreground. */
    private static void paintUranusStations(GraphicsContext gc, boolean dark) {
        double n = dark ? 1 : 0;
        Color hull = hz("#6c8695", "#27394a", n);
        Color roof = hz("#8ea6b2", "#3b5262", n);
        Color steel = hz("#7f98a6", "#2d4350", n);
        Color lit = hz("#a9c2cc", "#4a6676", n);
        gc.save();
        gc.translate(0, -12);

        // flying pod with stairs down to the platform
        uline(gc, lit, 1.6, 240, 224, 240, 160);
        uline(gc, lit, 1.4, 205, 228, 205, 190);
        uline(gc, lit, 1.4, 318, 218, 318, 184);
        ulamp(gc, 240, 160, "#64e6ff", n);
        uround(gc, 182, 222, 173, 82, 22, hull);
        uround(gc, 176, 216, 185, 16, 8, roof);
        uwindow(gc, 196, 250, 44, 20, true, n);
        uwindow(gc, 256, 250, 30, 20, false, n);
        ubox(gc, 322, 246, 20, 48, hz("#4c6372", "#1d2c38", n));
        upod(gc, 243, 302, n);
        upod(gc, 300, 302, n);
        ustairs(gc, 332, 290, 402, 348, steel);

        // raised platform with a second pod and a leg into the clouds
        umast(gc, 505, 405, 620, 16, lit);
        udeck(gc, 390, 610, 372, 30, n, true);
        uround(gc, 402, 286, 168, 78, 20, hull);
        uround(gc, 396, 280, 180, 14, 8, roof);
        uwindow(gc, 428, 313, 34, 18, true, n);
        uwindow(gc, 474, 313, 34, 18, false, n);
        ubox(gc, 548, 304, 16, 42, hz("#4c6372", "#1d2c38", n));
        uline(gc, lit, 1.5, 440, 282, 440, 216);
        uline(gc, lit, 1.5, 524, 282, 524, 226);
        ulamp(gc, 440, 214, "#ffcf6a", n);

        // bridge
        uline(gc, steel, 2.2, 610, 340, 830, 340);
        uline(gc, steel, 1.8, 610, 356, 830, 356);
        for (double bx = 612; bx <= 830; bx += 34) uline(gc, steel, 2.2, bx, 340, bx, 372);
        ubox(gc, 610, 366, 220, 8, steel);
        gc.setStroke(U_LINE);
        gc.setLineWidth(1.5);
        for (double bx = 610; bx < 826; bx += 24) {
            gc.strokeLine(bx, 374, bx + 24, 388);
            gc.strokeLine(bx + 24, 374, bx, 388);
        }

        // listening platform: dish, mast, control box
        udeck(gc, 830, 1085, 372, 28, n, true);
        upoly(gc, hz("#586f7d", "#22333f", n), 905, 360, 922, 292, 934, 292, 950, 360);
        gc.save();
        gc.translate(905, 252);
        gc.rotate(-28);
        gc.setFill(hz("#b6cad2", "#4d6676", n));
        gc.fillOval(-38, -34, 76, 68);
        gc.setFill(hz("#8aa4b0", "#33495a", n));
        gc.fillOval(-30, -27, 60, 54);
        gc.setStroke(U_LINE);
        gc.setLineWidth(2);
        gc.strokeOval(-38, -34, 76, 68);
        gc.strokeLine(0, 0, 36, 24);
        gc.restore();
        umast(gc, 998, 128, 360, 12, lit);
        for (double[] a : new double[][]{{976, 178}, {1008, 170}, {982, 224}}) {
            ubox(gc, a[0], a[1], 8, 26, hz("#b4c8d0", "#4d6676", n));
        }
        uline(gc, lit, 1.5, 998, 128, 998, 104);
        ulamp(gc, 998, 103, "#64e6ff", n);
        ubox(gc, 962, 308, 60, 46, hz("#5c7684", "#233643", n));
        ubox(gc, 1005, 328, 18, 26, hz("#7a4a4a", "#2f2024", n));
        ustairs(gc, 940, 360, 1112, 498, steel);
        gc.restore();
    }

    /** Island cabin with its antenna mast, and the twin-barrel turret. */
    private static void paintUranusScene(GraphicsContext gc, boolean dark) {
        double n = dark ? 1 : 0;
        Color hull = vmix("#6f8a97", "#33495a", n);
        Color panel = vmix("#5d7785", "#2a3d4b", n);
        Color snow = vmix("#e3f5f7", "#9cc0ca", n);
        gc.save();
        gc.translate(0, -12);

        // antenna mast over the cabin
        umast(gc, 40, 170, 320, 12, vmix("#8aa5b1", "#4d6676", n));
        for (double[] a : new double[][]{{26, 238}, {48, 258}}) {
            ubox(gc, a[0], a[1], 9, 26, vmix("#b4c8d0", "#4d6676", n));
        }
        uline(gc, vmix("#8aa5b1", "#4d6676", n), 1.6, 40, 170, 40, 148);
        ulamp(gc, 40, 147, "#64e6ff", n);

        // cabin
        ubox(gc, -12, 340, 146, 172, hull);
        gc.setStroke(U_LINE.deriveColor(0, 1, 1, 0.5));
        gc.setLineWidth(1.4);
        gc.strokeLine(-12, 392, 134, 392);
        gc.strokeLine(100, 340, 100, 512);
        upoly(gc, panel, 24, 512, 24, 396, 84, 396, 84, 512);
        gc.setFill(vmix("#7a95a2", "#3a5260", n));
        gc.fillRoundRect(32, 404, 44, 96, 6, 6);
        gc.setStroke(U_LINE);
        gc.setLineWidth(1.5);
        gc.strokeRoundRect(32, 404, 44, 96, 6, 6);
        for (double ly = 418; ly < 496; ly += 14) gc.strokeLine(40, ly, 68, ly);
        gc.setFill(Color.web(dark ? "#ffc86a" : "#e8d28a"));
        gc.fillRect(44, 384, 24, 5);
        uround(gc, -18, 310, 158, 40, 16, snow);
        for (double ix = -6; ix < 128; ix += 22) {
            upoly(gc, Color.web(dark ? "#a9d3dd" : "#d4eef4", 0.92),
                    ix - 3, 346, ix + 3, 346, ix, 346 + 10 + (ix * 7 % 12));
        }
        ulamp(gc, 118, 380, "#64e6ff", n);
        if (dark) {
            gc.setFill(new LinearGradient(118, 380, 300, 430, false,
                    CycleMethod.NO_CYCLE, new Stop(0, Color.web("#dff8ff", 0.34)),
                    new Stop(1, Color.TRANSPARENT)));
            gc.fillPolygon(new double[]{118, 330, 330}, new double[]{380, 400, 460}, 3);
        }

        // turret
        upoly(gc, vmix("#4a6272", "#233440", n), 1182, 512, 1200, 470, 1284, 470, 1298, 512);
        uround(gc, 1214, 428, 72, 50, 18, vmix("#6a8493", "#2f4452", n));
        for (double[] b : new double[][]{{1150, 410, 1230, 442}, {1154, 426, 1232, 456}}) {
            uline(gc, vmix("#5d7785", "#2b3f4c", n), 9, b[0], b[1], b[2], b[3]);
            gc.setFill(Color.web("#64e6ff"));
            gc.fillOval(b[0] - 3, b[1] - 3, 7, 7);
        }
        gc.setStroke(Color.web("#64e6ff", dark ? 0.95 : 0.7));
        gc.setLineWidth(2);
        gc.strokeLine(1226, 446, 1272, 446);
        gc.strokeLine(1226, 462, 1272, 462);
        gc.setFill(snow);
        gc.fillRoundRect(1218, 424, 62, 7, 6, 6);
        gc.restore();
    }

    private static void paintUranusFx(GraphicsContext gc, double n, double time) {
        if (n <= 0) return;
        gc.save();
        gc.translate(0, -12);
        gc.setGlobalAlpha(n * (0.5 + 0.5 * Math.sin(time * 2.4)));
        ulamp(gc, 40, 147, "#64e6ff", 1);
        ulamp(gc, 1272, 440, "#64e6ff", 1);
        gc.setGlobalAlpha(1);
        gc.restore();
    }

    // ---------- Mercury (solar-siphon crust, day/night) ----------

    private static final Color MC_LINE = Color.web("#17110e");
    private static final double MC_DECK_HEIGHT = 24;

    private static Color mcCol(String hex, double night) {
        return Color.web(hex).interpolate(Color.web("#161e2c"), 0.24 * night);
    }

    private static void mcPoly(GraphicsContext gc, Color fill, double lw, double... p) {
        double[] px = new double[p.length / 2];
        double[] py = new double[p.length / 2];
        for (int i = 0; i < px.length; i++) {
            px[i] = p[i * 2];
            py[i] = p[i * 2 + 1];
        }
        gc.setFill(fill);
        gc.fillPolygon(px, py, px.length);
        gc.setStroke(MC_LINE);
        gc.setLineWidth(lw);
        gc.strokePolygon(px, py, px.length);
    }

    private static void mcRect(GraphicsContext gc, double x, double y,
                               double w, double h, Color fill) {
        gc.setFill(fill);
        gc.fillRect(x, y, w, h);
        gc.setStroke(MC_LINE);
        gc.setLineWidth(1.6);
        gc.strokeRect(x, y, w, h);
    }

    /** Lava seam: glow, orange body and bright core. */
    private static void mcLava(GraphicsContext gc, List<double[]> pts,
                               double w, double night) {
        gc.setLineCap(StrokeLineCap.ROUND);
        gc.setLineJoin(javafx.scene.shape.StrokeLineJoin.ROUND);
        double[][] pass = {{w + 8, 0}, {w + 2, 1}, {Math.max(1, w - 2), 2}};
        for (double[] p : pass) {
            Color c = p[1] == 0 ? Color.web("#c23a08", 0.30 + 0.25 * night)
                    : p[1] == 1 ? Color.web("#ff7a18") : Color.web("#ffd35a");
            gc.setStroke(c);
            gc.setLineWidth(p[0]);
            gc.beginPath();
            gc.moveTo(pts.get(0)[0], pts.get(0)[1]);
            for (int i = 1; i < pts.size(); i++) gc.lineTo(pts.get(i)[0], pts.get(i)[1]);
            gc.stroke();
        }
        gc.setLineCap(StrokeLineCap.BUTT);
    }

    /** One row of stones; positions come from absolute world x so tiles join. */
    private void mcRow(GraphicsContext gc, double abs0, double x, double width,
                       double top, double h, double bw, double off, long salt,
                       String[] cols, double round, double night) {
        long first = (long) Math.floor((abs0 - off) / bw) - 1;
        for (long i = first; i * bw + off < abs0 + width + bw; i++) {
            Random r = cellRandom(i, salt);
            double left = i * bw + off - abs0 + x + 1 + r.nextDouble() * 4;
            double w = bw - 3 - r.nextDouble() * 6;
            double hh = h - 2 - r.nextDouble() * 3;
            Color c = mcCol(cols[r.nextInt(cols.length)], night);
            gc.setFill(c);
            gc.fillRoundRect(left, top + 1, w, hh, round, round);
            gc.setFill(Color.web("#ffffff", 0.07));
            gc.fillRoundRect(left + 3, top + 3, w - 8, hh * 0.28, round, round);
            gc.setStroke(MC_LINE);
            gc.setLineWidth(2);
            gc.strokeRoundRect(left, top + 1, w, hh, round, round);
        }
    }

    private void paintMercurySoil(GraphicsContext gc, double x, double y,
                                  double width, double viewHeight, double night) {
        double abs0 = chunkWorldX + x;
        // squeeze the strata so the whole crust fits the visible screen
        double squeeze = Math.max(0.42, Math.min(1.25, (viewHeight - y) / 300.0));
        double bottom = y + (viewHeight + 200 - y) / squeeze;
        gc.save();
        gc.translate(0, y);
        gc.scale(1, squeeze);
        gc.translate(0, -y);
        gc.beginPath();
        gc.rect(x, y - 2, width, bottom - y + 2);
        gc.clip();
        gc.setFill(mcCol("#1d1815", night));
        gc.fillRect(x, y, width, bottom - y);

        String[] a = {"#4b423d", "#544841", "#463e3a", "#5a4d45"};
        String[] b = {"#3a3330", "#413935", "#35302d"};
        String[] c = {"#4d4540", "#554b45", "#483f3b"};
        mcRow(gc, abs0, x, width, y + 4, 30, 68, 0, 11, a, 11, night);
        mcRow(gc, abs0, x, width, y + 34, 28, 62, 31, 12, a, 10, night);
        mcRow(gc, abs0, x, width, y + 64, 27, 56, 12, 13, b, 6, night);
        mcRow(gc, abs0, x, width, y + 91, 27, 60, 40, 14, b, 6, night);
        // shadow band between the upper crust and the deeper wall
        gc.setFill(new LinearGradient(0, y + 96, 0, y + 124, false,
                CycleMethod.NO_CYCLE, new Stop(0, Color.web("#0c0908", 0)),
                new Stop(0.5, Color.web("#0c0908", 0.65)),
                new Stop(1, Color.web("#0c0908", 0))));
        gc.fillRect(x, y + 96, width, 28);
        mcRow(gc, abs0, x, width, y + 124, 25, 58, 20, 15, c, 5, night);
        mcRow(gc, abs0, x, width, y + 149, 25, 64, 50, 16, c, 5, night);
        mcRow(gc, abs0, x, width, y + 174, 25, 54, 8, 17, c, 5, night);
        // boulders, repeated downwards
        String[] d = {"#3d3733", "#443d38", "#38322f"};
        for (int row = 0; y + 200 + row * 90 < bottom; row++) {
            mcRow(gc, abs0, x, width, y + 200 + row * 90, 90,
                    150 + (row % 2) * 24, row % 2 == 0 ? 0 : 70, 20 + row, d, 38, night);
        }

        // lava seams, drawn by world cells so they continue across tiles
        for (long cell = (long) Math.floor((abs0 - 260) / 420);
             cell * 420 < abs0 + width + 260; cell++) {
            Random r = cellRandom(cell, 71);
            if (r.nextInt(10) > 8) continue;
            double cx = cell * 420 + 40 + r.nextDouble() * 340 - abs0 + x;
            double py = y + 14 + r.nextDouble() * 50;
            List<double[]> trunk = new ArrayList<>();
            double px = cx;
            trunk.add(new double[]{px, y + 1});
            trunk.add(new double[]{px, py});
            while (py < y + 330) {
                py += 26 + r.nextDouble() * 30;
                px += (r.nextDouble() - 0.5) * 50;
                trunk.add(new double[]{px, py});
            }
            // thin fissure from the surface to the first bend
            gc.setStroke(Color.web("#ff6a10", 0.9));
            gc.setLineWidth(2);
            gc.strokeLine(cx, y + 1, cx, trunk.get(1)[1]);
            mcLava(gc, trunk.subList(1, trunk.size()), 7, night);
            int branches = 2 + r.nextInt(3);
            for (int k = 0; k < branches; k++) {
                int at = 2 + r.nextInt(Math.max(1, trunk.size() - 3));
                double[] s = trunk.get(Math.min(at, trunk.size() - 1));
                double dir = r.nextBoolean() ? 1 : -1;
                List<double[]> br = new ArrayList<>();
                double bx = s[0];
                double by = s[1];
                br.add(new double[]{bx, by});
                int segs = 3 + r.nextInt(3);
                for (int j = 0; j < segs; j++) {
                    bx += dir * (22 + r.nextDouble() * 34);
                    by += 8 + r.nextDouble() * 30;
                    br.add(new double[]{bx, by});
                }
                mcLava(gc, br, 4.6, night);
            }
            // small lava slivers in the upper crust
            for (int k = 0; k < 2; k++) {
                double sx = cell * 420 + r.nextDouble() * 400 - abs0 + x;
                double sy = y + 26 + r.nextDouble() * 84;
                List<double[]> sl = new ArrayList<>();
                sl.add(new double[]{sx, sy});
                sl.add(new double[]{sx + 12, sy - 3});
                sl.add(new double[]{sx + 26 + r.nextDouble() * 14, sy + 1});
                mcLava(gc, sl, 3.6, night);
            }
        }
        // dark cracks across the crust stones
        gc.setStroke(MC_LINE);
        gc.setLineWidth(1.6);
        for (long cell = (long) Math.floor((abs0 - 120) / 150);
             cell * 150 < abs0 + width + 120; cell++) {
            Random r = cellRandom(cell, 77);
            if (r.nextInt(3) == 0) continue;
            double sx = cell * 150 + r.nextDouble() * 120 - abs0 + x;
            double sy = y + 6 + r.nextDouble() * 150;
            gc.beginPath();
            gc.moveTo(sx, sy);
            gc.lineTo(sx + 8 + r.nextDouble() * 10, sy + 6 + r.nextDouble() * 8);
            gc.lineTo(sx + 14 + r.nextDouble() * 16, sy + 2 + r.nextDouble() * 10);
            gc.stroke();
        }
        // surface line
        gc.setStroke(MC_LINE);
        gc.setLineWidth(3);
        gc.strokeLine(x, y + 1, x + width, y + 1);
        gc.setStroke(mcCol("#8a6a55", night));
        gc.setLineWidth(1);
        gc.strokeLine(x, y - 0.5, x + width, y - 0.5);
        gc.restore();

        // orange spike clusters standing on the surface (decoration)
        for (long cell = (long) Math.floor((abs0 - 40) / 520);
             cell * 520 < abs0 + width; cell++) {
            Random r = cellRandom(cell, 75);
            if (r.nextInt(10) > 6) continue;
            double sx = cell * 520 + 70 + r.nextDouble() * 360 - abs0 + x;
            int count = 3 + r.nextInt(2);
            if (sx < x + 8 || sx + count * 12 > x + width - 8) continue;
            for (int i = 0; i < count; i++) {
                double bx = sx + i * 12;
                double hh = 16 + (i % 2) * 3;
                mcPoly(gc, mcCol("#d98d36", night), 1.4,
                        bx, y, bx + 5.5, y - hh, bx + 11, y);
                gc.setFill(mcCol("#f4b862", night));
                gc.fillPolygon(new double[]{bx + 5.5, bx + 11, bx + 5.5},
                        new double[]{y - hh, y, y}, 3);
                gc.setStroke(MC_LINE);
                gc.setLineWidth(1.2);
                gc.strokePolygon(new double[]{bx, bx + 5.5, bx + 11},
                        new double[]{y, y - hh, y}, 3);
            }
        }
    }

    private static void mcLamp(GraphicsContext gc, double x, double y,
                               double night) {
        if (night > 0.5) glow(gc, x, y, 12, Color.web("#ffb347", 0.6));
        gc.setFill(Color.web("#ffc25c"));
        gc.fillOval(x - 2.5, y - 2.5, 5, 5);
    }

    /** Solar panel on a short post; tilted like the ones in the reference. */
    private static void mcPanel(GraphicsContext gc, double cx, double base,
                                double w, double h, double tilt, double night) {
        gc.setStroke(MC_LINE);
        gc.setLineWidth(3);
        gc.strokeLine(cx, base, cx, base - h * 0.5);
        gc.setStroke(mcCol("#5a5f6c", night));
        gc.setLineWidth(1.4);
        gc.strokeLine(cx, base, cx, base - h * 0.5);
        gc.save();
        gc.translate(cx, base - h * 0.5 - h * 0.35);
        gc.rotate(tilt);
        gc.setFill(mcCol("#3b3f4b", night));
        gc.fillRoundRect(-w / 2, -h / 2, w, h, 3, 3);
        gc.setFill(Color.web(night > 0.5 ? "#1d2d3c" : "#2c3a52"));
        gc.fillRect(-w / 2 + 3, -h / 2 + 3, w - 6, h - 6);
        gc.setStroke(Color.web(night > 0.5 ? "#4b6580" : "#6b7f9b", 0.8));
        gc.setLineWidth(0.8);
        for (int i = 1; i < 4; i++) {
            gc.strokeLine(-w / 2 + 3 + i * (w - 6) / 4, -h / 2 + 3,
                    -w / 2 + 3 + i * (w - 6) / 4, h / 2 - 3);
        }
        gc.strokeLine(-w / 2 + 3, 0, w / 2 - 3, 0);
        gc.setStroke(MC_LINE);
        gc.setLineWidth(1.6);
        gc.strokeRoundRect(-w / 2, -h / 2, w, h, 3, 3);
        gc.restore();
    }

    /** Orange trapezoid deck with an optional panel pair on top. */
    private void paintMercuryDeck(GraphicsContext gc, double x, double y,
                                  double width, PlatformerTile tile,
                                  PlatformerState state, double below,
                                  double night) {
        double h = tile.height();
        double bevel = Math.min(22, width * 0.14);
        if (below > y + h + 8 && below < 700) {
            for (double px : new double[]{x + width * 0.2, x + width * 0.8}) {
                mcRect(gc, px - 4, y + h, 8, below - y - h, mcCol("#3a2f28", night));
            }
        }
        mcPoly(gc, mcCol("#e39a37", night), 2,
                x, y + h, x + bevel, y, x + width - bevel, y, x + width, y + h);
        gc.setFill(mcCol("#f6b25a", night));
        gc.fillPolygon(new double[]{x + 2, x + bevel, x + bevel + 6, x + 8},
                new double[]{y + h - 1, y + 1, y + 1, y + h - 1}, 4);
        gc.fillPolygon(new double[]{x + width - 2, x + width - bevel,
                        x + width - bevel - 6, x + width - 8},
                new double[]{y + h - 1, y + 1, y + 1, y + h - 1}, 4);
        gc.setFill(mcCol("#8a4f1e", night));
        gc.fillRect(x + bevel, y + h - 8, width - bevel * 2, 6);
        gc.setStroke(MC_LINE);
        gc.setLineWidth(1.4);
        for (double vx = x + bevel + 8; vx < x + width - bevel - 4; vx += 14) {
            gc.strokeLine(vx, y + h - 7, vx, y + h - 3);
        }
        mcLamp(gc, x + bevel + 4, y + 5, night);
        mcLamp(gc, x + width - bevel - 4, y + 5, night);

        boolean roof = false;
        for (PlatformerTile t : state.getTiles()) {
            if (t != tile && t.kind() == PlatformerTile.Kind.PLATFORM
                    && t.y() < tile.y() && t.y() > tile.y() - 80
                    && t.x() < tile.x() + tile.width() + 30
                    && t.x() + t.width() > tile.x() - 30) {
                roof = true;
            }
        }
        if (!roof && width >= 150) {
            mcPanel(gc, x + width * 0.34, y, 38, 22, -14, night);
            mcPanel(gc, x + width * 0.62, y, 38, 22, -10, night);
        }
    }

    /** Obstacles: hazard crates and spiked barriers, clearly different from decks. */
    private void paintMercuryObstacle(GraphicsContext gc, double x, double y,
                                      double width, PlatformerTile tile,
                                      double night) {
        double h = tile.height();
        int style = Math.floorMod((int) (tile.x() / 100), 2);
        boolean dark = night > 0.5;
        if (style == 0) {
            // steel crate with a hazard band and a red warning beacon
            mcRect(gc, x, y, width, h, mcCol("#6a7280", night));
            gc.setFill(mcCol("#8a93a1", night));
            gc.fillRect(x + 2, y + 2, width - 4, 5);
            gc.save();
            gc.beginPath();
            gc.rect(x + 2, y + h * 0.45, width - 4, h * 0.3);
            gc.clip();
            gc.setFill(Color.web("#f2b632"));
            gc.fillRect(x, y + h * 0.45, width, h * 0.3);
            gc.setFill(MC_LINE);
            for (double sx = x - 12; sx < x + width; sx += 14) {
                gc.fillPolygon(new double[]{sx, sx + 7, sx + 14, sx + 7},
                        new double[]{y + h * 0.75, y + h * 0.45,
                                y + h * 0.45, y + h * 0.75}, 4);
            }
            gc.restore();
            gc.setStroke(MC_LINE);
            gc.setLineWidth(1.4);
            gc.strokeRect(x + 2, y + h * 0.45, width - 4, h * 0.3);
            gc.setFill(MC_LINE);
            gc.fillRect(x + width / 2 - 3, y - 8, 6, 8);
            if (dark) glow(gc, x + width / 2, y - 10, 16, Color.web("#ff3b2a", 0.65));
            gc.setFill(Color.web("#ff4a3a"));
            gc.fillOval(x + width / 2 - 4, y - 14, 8, 8);
        } else {
            // spiked barrier: dark block topped by a row of orange spikes
            mcRect(gc, x, y + 10, width, h - 10, mcCol("#3a2f2a", night));
            gc.setFill(Color.web("#ff7a18", 0.85));
            gc.fillRect(x + 4, y + h - 7, width - 8, 3);
            int count = Math.max(3, (int) (width / 14));
            double sw = width / count;
            for (int i = 0; i < count; i++) {
                double bx = x + i * sw;
                mcPoly(gc, mcCol("#e39a37", night), 1.6,
                        bx + 1, y + 10, bx + sw / 2, y - 12, bx + sw - 1, y + 10);
                gc.setFill(mcCol("#f6b25a", night));
                gc.fillPolygon(new double[]{bx + sw / 2, bx + sw - 1, bx + sw / 2},
                        new double[]{y - 12, y + 10, y + 10}, 3);
                gc.setStroke(MC_LINE);
                gc.setLineWidth(1.2);
                gc.strokePolygon(new double[]{bx + 1, bx + sw / 2, bx + sw - 1},
                        new double[]{y + 10, y - 12, y + 10}, 3);
            }
            if (dark) glow(gc, x + width / 2, y + h - 5, 24, Color.web("#ff7a18", 0.35));
        }
    }

    // ----- backdrop -----

    private static Backdrop mercuryDay;
    private static Backdrop mercuryNight;
    private static double mercuryW = -1;
    private static double mercuryH = -1;
    private static double mercuryGround = -1;

    public static void paintMercuryBackground(GraphicsContext gc, double cameraX,
                                              double viewW, double viewH,
                                              double groundY) {
        double n = nightFactor();
        double time = (System.nanoTime() - start) / 1e9;
        if (mercuryDay == null || viewW != mercuryW || viewH != mercuryH
                || Math.abs(groundY - mercuryGround) >= 0.5) {
            mercuryDay = buildMercuryBackdrop(viewW, viewH, groundY, false);
            mercuryNight = buildMercuryBackdrop(viewW, viewH, groundY, true);
            mercuryW = viewW;
            mercuryH = viewH;
            mercuryGround = groundY;
        }
        double k = groundY / ART_GROUND;
        double span = Math.ceil(ART_W * k);
        gc.save();
        blend(gc, mercuryDay.sky, mercuryNight.sky, n, 0, 0);
        tile(gc, mercuryDay.peaks, mercuryNight.peaks, n, cameraX * 0.04, viewW, span);
        tile(gc, mercuryDay.far, mercuryNight.far, n, cameraX * 0.10, viewW, span);
        tile(gc, mercuryDay.scene, mercuryNight.scene, n, cameraX, viewW, span);
        if (n > 0) {
            for (double x = -(cameraX % span) - span; x < viewW; x += span) {
                gc.save();
                gc.translate(x, 0);
                gc.scale(k, k);
                gc.translate(0, 57);
                double pulse = 0.75 + 0.25 * Math.sin(time * 2.2);
                gc.setGlobalAlpha(n * pulse);
                for (double lx : new double[]{413, 1034}) {
                    glow(gc, lx, 333, 14, Color.web("#ffb347", 0.55));
                    glow(gc, lx + 8, 395, 18, Color.web("#ffb347", 0.45));
                }
                gc.restore();
            }
        }
        gc.restore();
    }

    private static Backdrop buildMercuryBackdrop(double viewW, double viewH,
                                                 double groundY, boolean dark) {
        Backdrop b = new Backdrop();
        double k = groundY / ART_GROUND;
        int w = (int) Math.ceil(viewW);
        int h = (int) Math.ceil(viewH);
        int g = (int) Math.ceil(groundY);
        int span = (int) Math.ceil(ART_W * k);
        b.sky = renderImage(w, h, c -> paintMercurySky(c, viewW, viewH, groundY, dark));
        b.peaks = renderImage(span, g, c -> {
            c.scale(k, k);
            c.translate(0, 57);
            paintMercuryMountains(c, dark);
        });
        b.far = renderImage(span, g, c -> {
            c.scale(k, k);
            c.translate(0, 57);
            paintMercuryHills(c, dark);
        });
        b.scene = renderImage(span, g, c -> {
            c.scale(k, k);
            c.translate(0, 57);
            paintMercuryStations(c, dark);
        });
        return b;
    }

    private static void paintMercurySky(GraphicsContext gc, double viewW,
                                        double viewH, double groundY, boolean dark) {
        String[] cols = dark
                ? new String[]{"#080e18", "#0a111c", "#131c29", "#1c2c3b"}
                : new String[]{"#e5b46f", "#e9c181", "#f9df9d", "#fde7aa"};
        double[] at = {0, 0.35, 0.72, 1.0};
        Stop[] stops = new Stop[4];
        for (int i = 0; i < 4; i++) stops[i] = new Stop(at[i], Color.web(cols[i]));
        gc.setFill(new LinearGradient(0, 0, 0, groundY, false,
                CycleMethod.NO_CYCLE, stops));
        gc.fillRect(0, 0, viewW, viewH);
        double k = groundY / ART_GROUND;
        if (dark) {
            gc.setFill(new LinearGradient(0, 0, viewW, groundY, false,
                    CycleMethod.NO_CYCLE, new Stop(0, Color.TRANSPARENT),
                    new Stop(0.55, Color.web("#3a5a78", 0.10)),
                    new Stop(1, Color.TRANSPARENT)));
            gc.fillRect(0, 0, viewW, groundY);
            Random r = new Random(41);
            for (int i = 0; i < 260; i++) {
                double s = (0.6 + r.nextDouble() * 1.4) * Math.max(1, k * 0.9);
                gc.setFill(Color.web("#e8f0ff", 0.25 + r.nextDouble() * 0.7));
                gc.fillOval(r.nextDouble() * viewW, r.nextDouble() * groundY * 0.85, s, s);
            }
        } else {
            double sx = viewW * 0.74;
            double sy = groundY * 0.447;
            double sr = 31 * groundY / 443.0;
            glow(gc, sx, sy, sr * 2.2, Color.web("#fff3c4", 0.35));
            gc.setFill(Color.web("#fff3c4"));
            gc.fillOval(sx - sr, sy - sr, sr * 2, sr * 2);
        }
    }

    private static void mcSilhouette(GraphicsContext gc, double[] pts, Color fill,
                                     Color shade) {
        int n = pts.length / 2;
        double[] xs = new double[n + 2];
        double[] ys = new double[n + 2];
        for (int i = 0; i < n; i++) {
            xs[i] = pts[i * 2];
            ys[i] = pts[i * 2 + 1];
        }
        xs[n] = ART_W;
        ys[n] = 443;
        xs[n + 1] = 0;
        ys[n + 1] = 443;
        gc.setFill(fill);
        gc.fillPolygon(xs, ys, n + 2);
        // darker facet on the lee side of each rise
        gc.setFill(shade);
        for (int i = 1; i < n; i++) {
            if (ys[i] < ys[i - 1] - 6 && i + 1 < n && ys[i + 1] > ys[i]) {
                gc.fillPolygon(new double[]{xs[i], xs[i + 1], xs[i] - 6},
                        new double[]{ys[i], ys[i + 1] + 1, ys[i + 1] + 1}, 3);
            }
        }
    }

    private static void paintMercuryMountains(GraphicsContext gc, boolean dark) {
        double[] pts = {0, 405, 60, 392, 120, 380, 185, 358, 255, 327, 262, 372,
                300, 410, 520, 408, 700, 400, 900, 404, 1100, 396, 1150, 340,
                1205, 350, 1280, 372, 1344, 405};
        mcSilhouette(gc, pts, Color.web(dark ? "#213040" : "#af8d66"),
                Color.web(dark ? "#1a2836" : "#9d7c58"));
    }

    private static void paintMercuryHills(GraphicsContext gc, boolean dark) {
        double[] pts = {0, 428, 150, 414, 300, 420, 450, 404, 600, 396, 760, 392,
                900, 402, 1050, 412, 1200, 406, 1344, 428};
        mcSilhouette(gc, pts, Color.web(dark ? "#27394a" : "#b99872"),
                Color.web(dark ? "#203140" : "#a98a64"));
    }

    private static void mcStation(GraphicsContext gc, double x0, double x1,
                                  boolean dark) {
        double n = dark ? 1 : 0;
        double g = 443;
        double bev = 56;
        mcPoly(gc, mcCol("#e99753", n), 2, x0, g, x0 + bev, g - 27,
                x1 - bev, g - 27, x1, g);
        mcRect(gc, x0 + bev, g - 27, x1 - x0 - bev * 2, 13, mcCol("#ec9b3e", n));
        gc.setFill(mcCol("#f6b25a", n));
        gc.fillPolygon(new double[]{x0 + 4, x0 + bev, x0 + bev + 22, x0 + 26},
                new double[]{g - 1, g - 26, g - 26, g - 1}, 4);
        gc.fillPolygon(new double[]{x1 - 4, x1 - bev, x1 - bev - 22, x1 - 26},
                new double[]{g - 1, g - 26, g - 26, g - 1}, 4);
        gc.setFill(mcCol("#8a4f1e", n));
        gc.fillRect(x0 + 30, g - 12, x1 - x0 - 60, 10);
        gc.setStroke(MC_LINE);
        gc.setLineWidth(1.5);
        for (double vx = x0 + 36; vx < x1 - 34; vx += 9) {
            gc.strokeLine(vx, g - 11, vx, g - 3);
        }
        // slanted light struts across the top plate
        for (double sx : new double[]{x0 + (x1 - x0) * 0.40, x0 + (x1 - x0) * 0.78}) {
            mcPoly(gc, mcCol("#f4ad55", n), 1.6, sx, g - 14, sx + 18, g - 27,
                    sx + 44, g - 27, sx + 26, g - 14);
        }
        mcLine(gc, x0 + 4, g, x1 - 4, g);
    }

    private static void mcLine(GraphicsContext gc, double x0, double y0,
                               double x1, double y1) {
        gc.setStroke(MC_LINE);
        gc.setLineWidth(2.4);
        gc.strokeLine(x0, y0, x1, y1);
    }

    private static void mcAntenna(GraphicsContext gc, double cx, double n) {
        gc.setStroke(MC_LINE);
        gc.setLineWidth(5);
        gc.strokeLine(cx, 333, cx, 416);
        gc.setStroke(mcCol("#6d737f", n));
        gc.setLineWidth(2.4);
        gc.strokeLine(cx, 333, cx, 416);
        for (double yy : new double[]{347, 366}) {
            mcRect(gc, cx - 6, yy, 12, 8, mcCol("#8a909c", n));
        }
        mcRect(gc, cx - 9, 410, 18, 6, mcCol("#3b3f4b", n));
        mcRect(gc, cx + 6, 384, 6, 22, mcCol("#ffb347", n));
        gc.setFill(Color.web("#ffd98a", 0.9));
        gc.fillRect(cx + 7.5, 386, 3, 18);
    }

    private static void paintMercuryStations(GraphicsContext gc, boolean dark) {
        double n = dark ? 1 : 0;
        // left station
        mcStation(gc, 268, 558, dark);
        mcPanel(gc, 332, 416, 50, 33, -14, n);
        mcPanel(gc, 378, 416, 46, 30, -10, n);
        mcPanel(gc, 463, 416, 40, 26, -6, n);
        mcPanel(gc, 500, 416, 38, 25, -6, n);
        mcAntenna(gc, 413, n);
        // right station
        mcStation(gc, 760, 1073, dark);
        mcPanel(gc, 830, 416, 62, 38, -16, n);
        mcPanel(gc, 889, 416, 60, 36, -12, n);
        mcAntenna(gc, 1034, n);
    }

    // ---------- Earth background (contested ruins, day/night) ----------

    private static final double PHASE_SECONDS = 180;   // 3 minutes day, 3 minutes night
    private static final double FADE_SECONDS = 10;
    private static final double SCENE_WIDTH = 1500;
    private static volatile long start = System.nanoTime();
    private static volatile Double nightFactorOverride;
    private static final Color OUTLINE = Color.web("#2b2d2f");

    /** Restarts the cycle so the player always lands in daylight. */
    public static void resetCycle() {
        start = System.nanoTime();
    }

    /** 0 = full day, 1 = full night. */
    public static double nightFactor() {
        Double override = nightFactorOverride;
        if (override != null) return override;
        return nightFactor((System.nanoTime() - start) / 1e9);
    }

    public static void setNightFactorOverride(Double value) {
        nightFactorOverride = value == null
                ? null : Math.max(0, Math.min(1, value));
    }

    static double nightFactor(double seconds) {
        boolean night = ((long) (seconds / PHASE_SECONDS)) % 2 == 1;
        double inPhase = seconds % PHASE_SECONDS;
        double blend = Math.max(0,
                (inPhase - (PHASE_SECONDS - FADE_SECONDS)) / FADE_SECONDS);
        return night ? 1 - blend : blend;
    }

    private static final double SKYLINE_SPAN = 1600;
    private static final double SCENE_HEIGHT = 260;

    /** Pre-rendered backdrop layers for one lighting state. */
    private static final class Backdrop {
        WritableImage sky;
        WritableImage clouds;
        WritableImage peaks;
        WritableImage dunes;
        WritableImage far;
        WritableImage near;
        WritableImage scene;
        WritableImage sea;
    }

    private static Backdrop dayBackdrop;
    private static Backdrop nightBackdrop;
    private static double backdropW = -1;
    private static double backdropH = -1;
    private static double backdropGround = -1;

    /**
     * Paints the whole backdrop in SCREEN coordinates.
     *
     * The heavy layers are rendered once into images (a day set and a night
     * set) and then only cross-faded, so scrolling costs a few drawImage
     * calls. Only smoke, fire, searchlights and glows are animated live.
     *
     * @param cameraX horizontal camera position in world units
     * @param groundY screen Y of the main ground surface
     */
    public static void paintEarthBackground(GraphicsContext gc, double cameraX,
                                            double viewW, double viewH,
                                            double groundY) {
        double n = nightFactor();
        double time = (System.nanoTime() - start) / 1e9;
        ensureBackdrop(viewW, viewH, groundY);
        Backdrop day = dayBackdrop;
        Backdrop night = nightBackdrop;
        gc.save();

        blend(gc, day.sky, night.sky, n, 0, 0);

        double cloudPeriod = viewW + 600;
        double cloudShift = (cameraX * 0.04) % cloudPeriod;
        for (double cx = -cloudShift - 300; cx < viewW; cx += cloudPeriod) {
            blend(gc, day.clouds, night.clouds, n, cx, 0);
        }

        drawSkylineLayer(gc, day.far, night.far, n, cameraX * 0.10, viewW);
        haze(gc, viewW, groundY, 150, n);
        paintAlienSpire(gc, viewW, cameraX, groundY, n);
        drawSkylineLayer(gc, day.near, night.near, n, cameraX * 0.25, viewW);
        haze(gc, viewW, groundY, 80, n);
        if (n > 0) paintSearchlights(gc, cameraX, viewW, groundY, n, time);

        double shift = -(cameraX % SCENE_WIDTH);
        for (double x = shift - SCENE_WIDTH; x < viewW; x += SCENE_WIDTH) {
            paintSceneSmoke(gc, x, groundY, n, time);
            blend(gc, day.scene, night.scene, n, x, groundY - SCENE_HEIGHT);
            paintSceneFx(gc, x, groundY, n, time);
        }
        gc.restore();
    }

    private static void ensureBackdrop(double viewW, double viewH,
                                       double groundY) {
        if (dayBackdrop != null && viewW == backdropW && viewH == backdropH
                && Math.abs(groundY - backdropGround) < 0.5) {
            return;
        }
        dayBackdrop = buildBackdrop(viewW, viewH, groundY, 0);
        nightBackdrop = buildBackdrop(viewW, viewH, groundY, 1);
        backdropW = viewW;
        backdropH = viewH;
        backdropGround = groundY;
    }

    private static Backdrop buildBackdrop(double viewW, double viewH,
                                          double groundY, double n) {
        Backdrop b = new Backdrop();
        int w = (int) Math.ceil(viewW);
        int h = (int) Math.ceil(viewH);
        int g = (int) Math.ceil(groundY);
        int cloudW = (int) Math.ceil(viewW + 600);
        int skylineW = (int) SKYLINE_SPAN + 100;
        Color farColor = mix("#a8bbc2", "#232c4d", n);
        Color nearColor = mix("#8fa5ad", "#1a2039", n);

        b.sky = renderImage(w, h,
                c -> paintSkyLayer(c, viewW, viewH, groundY, n));
        b.clouds = renderImage(cloudW, g,
                c -> paintCloudStrip(c, groundY, n, cloudW));
        b.far = renderImage(skylineW, g,
                c -> paintSkylineSpan(c, groundY, 11, farColor, 90, 190, n));
        b.near = renderImage(skylineW, g,
                c -> paintSkylineSpan(c, groundY, 23, nearColor, 40, 110, n));
        b.scene = renderImage((int) SCENE_WIDTH, (int) SCENE_HEIGHT,
                c -> paintSceneStatic(c, 0, SCENE_HEIGHT, n));
        return b;
    }

    private static WritableImage renderImage(int width, int height,
                                             Consumer<GraphicsContext> painter) {
        int w = Math.max(1, width);
        int h = Math.max(1, height);
        Canvas canvas = new Canvas(w, h);
        painter.accept(canvas.getGraphicsContext2D());
        SnapshotParameters params = new SnapshotParameters();
        params.setFill(Color.TRANSPARENT);
        WritableImage image = new WritableImage(w, h);
        canvas.snapshot(params, image);
        return image;
    }

    /** Draws the day image, then the night image faded in on top. */
    private static void blend(GraphicsContext gc, Image day, Image night,
                              double n, double x, double y) {
        if (n < 0.999) gc.drawImage(day, x, y);
        if (n > 0.001) {
            gc.setGlobalAlpha(n);
            gc.drawImage(night, x, y);
            gc.setGlobalAlpha(1);
        }
    }

    private static void drawSkylineLayer(GraphicsContext gc, Image day,
                                         Image night, double n,
                                         double offset, double viewW) {
        double shift = -(offset % SKYLINE_SPAN);
        for (double base = shift - SKYLINE_SPAN; base < viewW;
             base += SKYLINE_SPAN) {
            blend(gc, day, night, n, base, 0);
        }
    }

    private static void paintSkyLayer(GraphicsContext gc, double viewW,
                                      double viewH, double groundY, double n) {
        gc.setFill(new LinearGradient(0, 0, 0, viewH, false, CycleMethod.NO_CYCLE,
                new Stop(0, mix("#a9bcc6", "#111733", n)),
                new Stop(0.6, mix("#cfdadb", "#222f56", n)),
                new Stop(1, mix("#f3ecd2", "#3a3560", n))));
        gc.fillRect(0, 0, viewW, viewH);
        // sun haze by day
        glow(gc, viewW * 0.28, groundY * 0.55, viewH * 0.55,
                Color.web("#fff3cf", 0.55 * (1 - n)));
        if (n > 0) paintStarsAndMoon(gc, viewW, groundY, n);
    }

    private static void paintStarsAndMoon(GraphicsContext gc, double viewW,
                                          double groundY, double n) {
        Random r = new Random(7);
        gc.setFill(Color.web("#e8f0ff", 0.85 * n));
        for (int i = 0; i < 90; i++) {
            double size = 1 + r.nextDouble() * 2;
            gc.fillOval(r.nextDouble() * viewW,
                    r.nextDouble() * groundY * 0.75, size, size);
        }
        double mx = viewW * 0.69;
        double my = groundY * 0.47;
        glow(gc, mx + 22, my + 22, 62, Color.web("#bcd4ee", 0.18 * n));
        // crescent
        gc.setFill(Color.web("#cfe0ee", n));
        gc.beginPath();
        gc.moveTo(mx + 16, my);
        gc.bezierCurveTo(mx - 10, my + 4, mx - 8, my + 46, mx + 22, my + 44);
        gc.bezierCurveTo(mx + 34, my + 44, mx + 42, my + 36, mx + 45, my + 28);
        gc.bezierCurveTo(mx + 24, my + 38, mx + 6, my + 22, mx + 16, my);
        gc.fill();
    }

    /** One tileable cloud strip; neighbouring periods are drawn too so it wraps. */
    private static void paintCloudStrip(GraphicsContext gc, double groundY,
                                        double n, double period) {
        double[][] clouds = {{60, 0.28, 1.3}, {520, 0.55, 0.8},
                {900, 0.20, 1.1}, {1350, 0.48, 1.0}};
        Color puff = mix("#f6f7f4", "#39416a", n);
        for (int copy = -1; copy <= 1; copy++) {
            Random r = new Random(31);
            for (double[] c : clouds) {
                double x = c[0] + copy * period;
                double y = groundY * c[1];
                for (int i = 0; i < 26; i++) {
                    double t = r.nextDouble();
                    double rx = (30 + r.nextDouble() * 55) * c[2]
                            * (1 - Math.abs(t - 0.5));
                    double px = x + t * 280 * c[2];
                    double py = y - r.nextDouble() * 24 * c[2]
                            * (1 - Math.abs(t - 0.5));
                    gc.setFill(radial(px, py, rx,
                            puff.deriveColor(0, 1, 1, 0.38)));
                    gc.fillOval(px - rx, py - rx * 0.55, rx * 2, rx * 1.1);
                }
            }
        }
    }

    /** One repeating span of the bombed-out skyline, starting at x = 0. */
    private static void paintSkylineSpan(GraphicsContext gc, double groundY,
                                         long seed, Color color,
                                         double minH, double maxH, double n) {
        Random r = new Random(seed);
        for (double x = 0; x < SKYLINE_SPAN; ) {
            double w = 34 + r.nextDouble() * 52;
            double h = minH + r.nextDouble() * (maxH - minH);
            double left = x;
            double top = groundY - h;
            // jagged, bombed-out roofline
            double[] px = {left, left, left + w * 0.22, left + w * 0.38,
                    left + w * 0.55, left + w * 0.72, left + w, left + w};
            double[] py = {groundY, top + r.nextDouble() * 8, top,
                    top + 6 + r.nextDouble() * 20, top + 4,
                    top + r.nextDouble() * 22, top + 8, groundY};
            gc.setFill(color);
            gc.fillPolygon(px, py, px.length);
            gc.setFill(color.darker().deriveColor(0, 1, 1, 0.35));
            gc.fillRect(left + w * 0.72, top + 24, w * 0.28, h - 24);
            for (double wy = top + 30; wy < groundY - 8; wy += 13) {
                for (double wx = left + 6; wx < left + w - 8; wx += 11) {
                    int roll = r.nextInt(12);
                    if (roll > 6) continue;
                    gc.setFill(roll == 0 && n > 0
                            ? Color.web("#ffcf7a", 0.7 * n)
                            : color.darker().deriveColor(0, 1, 1, 0.55));
                    gc.fillRect(wx, wy, 4, 6);
                }
            }
            if (r.nextBoolean()) {
                gc.setFill(color);
                gc.fillRect(left + w * 0.6, top - 24, 2, 30);
            }
            x += w + r.nextDouble() * 26;
        }
    }

    private static void paintAlienSpire(GraphicsContext gc, double viewW,
                                        double cameraX, double groundY, double n) {
        double span = viewW + 700;
        double x = ((viewW * 0.73 - cameraX * 0.18) % span + span) % span - 100;
        double top = groundY - 185;
        gc.setFill(mix("#8399a6", "#151a30", n));
        gc.fillPolygon(new double[]{x - 16, x - 6, x + 6, x + 16},
                new double[]{groundY, top + 40, top + 40, groundY}, 4);
        gc.fillOval(x - 30, top, 60, 44);
        gc.fillPolygon(new double[]{x - 28, x - 36, x - 12},
                new double[]{top + 14, top - 26, top + 6}, 3);
        gc.fillPolygon(new double[]{x + 28, x + 36, x + 12},
                new double[]{top + 14, top - 26, top + 6}, 3);
        gc.fillRect(x - 2, top - 38, 4, 40);
        gc.setFill(mix("#e8ffff", "#ff4d5e", n));
        gc.fillOval(x - 17, top + 17, 11, 5);
        gc.fillOval(x + 6, top + 17, 11, 5);
        gc.setFill(mix("#d5f6f8", "#4fe3f0", n));
        gc.fillRect(x - 1.5, top + 80, 3, 60);
    }

    private static void paintSearchlights(GraphicsContext gc, double cameraX,
                                          double viewW, double groundY,
                                          double n, double time) {
        double shift = -(cameraX % SCENE_WIDTH);
        double[] origins = {300, 700, 1010};
        for (double base = shift - SCENE_WIDTH; base < viewW; base += SCENE_WIDTH) {
            for (int i = 0; i < origins.length; i++) {
                double x = base + origins[i];
                double sway = Math.sin(time * 0.4 + i * 2) * 60 + (i == 1 ? -70 : 70);
                gc.setFill(new LinearGradient(0, groundY - 20, 0, groundY - 270,
                        false, CycleMethod.NO_CYCLE,
                        new Stop(0, Color.web("#fff0c4", 0.40 * n)),
                        new Stop(1, Color.TRANSPARENT)));
                gc.fillPolygon(
                        new double[]{x - 5, x + sway - 28, x + sway + 28, x + 5},
                        new double[]{groundY - 20, groundY - 270,
                                groundY - 270, groundY - 20}, 4);
            }
        }
    }

    /** Static part of one foreground strip: ruins, rubble, turret, pillar. */
    private static void paintSceneStatic(GraphicsContext gc, double x,
                                         double g, double n) {
        Color wall = mix("#8f8d80", "#55586a", n);
        Color dark = mix("#46463f", "#222433", n);

        // left broken wall
        shape(gc, wall, x, g, new double[]{200, 196, 232, 246, 254, 240, 264, 268, 300},
                new double[]{0, 126, 116, 122, 92, 62, 46, 24, 0});
        window(gc, dark, x + 208, g - 96, 20, 24);
        window(gc, dark, x + 208, g - 52, 20, 24);

        // central three-storey building
        shape(gc, wall, x, g, new double[]{436, 436, 520, 530, 516, 548, 550, 590, 596, 610},
                new double[]{0, 165, 158, 130, 104, 92, 70, 68, 20, 0});
        for (int floor = 0; floor < 3; floor++) {
            double wy = g - 144 + floor * 46;
            gc.setFill(Color.web("#d8d0bb", 0.45));
            gc.fillRect(x + 434, wy + 29, 82, 4);
            gc.setFill(Color.web("#000000", 0.35));
            gc.fillRect(x + 434, wy + 33, 82, 4);
            for (int col = 0; col < 3; col++) {
                if (floor == 0 && col == 2) continue;
                window(gc, dark, x + 448 + col * 25, wy, 15, 22);
            }
        }
        rebar(gc, x + 556, g - 68);

        // right half-collapsed block
        shape(gc, wall, x, g, new double[]{772, 772, 812, 826, 862, 880, 880},
                new double[]{0, 62, 66, 92, 114, 110, 0});
        window(gc, dark, x + 786, g - 42, 16, 20);
        window(gc, dark, x + 820, g - 42, 16, 20);
        window(gc, dark, x + 850, g - 80, 16, 24);
        rebar(gc, x + 814, g - 66);

        rubble(gc, x + 262, g, 41, wall);
        rubble(gc, x + 420, g, 42, wall);
        rubble(gc, x + 590, g, 43, wall);
        rubble(gc, x + 750, g, 44, wall);

        turret(gc, x + 1115, g, n);
        pillar(gc, x + 1215, g, n);
    }

    /** Smoke columns, drawn behind the cached scene image. */
    private static void paintSceneSmoke(GraphicsContext gc, double x,
                                        double g, double n, double time) {
        smoke(gc, x + 590, g - 150, n, time);
        smoke(gc, x + 736, g - 40, n, time + 1.7);
    }

    /** Fires and pulsing lights, drawn in front of the cached scene image. */
    private static void paintSceneFx(GraphicsContext gc, double x,
                                     double g, double n, double time) {
        if (n > 0) {
            fire(gc, x + 374, g, n, time);
            fire(gc, x + 690, g, n, time + 2);
        }
        turretPulse(gc, x + 1115, g, n, time);
        pillarPulse(gc, x + 1215, g, time);
    }

    private static void shape(GraphicsContext gc, Color fill, double ox, double g,
                              double[] xs, double[] heights) {
        double[] px = new double[xs.length];
        double[] py = new double[xs.length];
        double minX = Double.MAX_VALUE, maxX = -Double.MAX_VALUE, maxH = 0;
        for (int i = 0; i < xs.length; i++) {
            px[i] = ox + xs[i];
            py[i] = g - heights[i];
            minX = Math.min(minX, px[i]);
            maxX = Math.max(maxX, px[i]);
            maxH = Math.max(maxH, heights[i]);
        }
        // light from the upper left
        gc.setFill(new LinearGradient(minX, g - maxH, maxX, g, false,
                CycleMethod.NO_CYCLE,
                new Stop(0, fill.interpolate(Color.web("#fff1d0"), 0.20)),
                new Stop(0.5, fill),
                new Stop(1, fill.interpolate(Color.BLACK, 0.38))));
        gc.fillPolygon(px, py, px.length);

        gc.save();
        gc.beginPath();
        gc.moveTo(px[0], py[0]);
        for (int i = 1; i < px.length; i++) gc.lineTo(px[i], py[i]);
        gc.closePath();
        gc.clip();
        Random r = new Random((long) (maxH * 31 + xs.length + xs[0]));
        double w = maxX - minX;
        for (int i = 0; i < w * maxH / 45; i++) {
            gc.setFill(r.nextBoolean() ? Color.web("#000000", 0.16)
                    : Color.web("#ffffff", 0.09));
            double s = 1 + r.nextDouble() * 2.5;
            gc.fillOval(minX + r.nextDouble() * w, g - r.nextDouble() * maxH, s, s);
        }
        // soot streaks
        for (int i = 0; i < w / 22; i++) {
            double sx = minX + r.nextDouble() * w;
            double sy = g - r.nextDouble() * maxH;
            gc.setFill(new LinearGradient(0, 0, 0, 1, true, CycleMethod.NO_CYCLE,
                    new Stop(0, Color.web("#17140f", 0.38)),
                    new Stop(1, Color.TRANSPARENT)));
            gc.fillRect(sx, sy, 4 + r.nextDouble() * 9, 24 + r.nextDouble() * 36);
        }
        // cracks
        gc.setStroke(Color.web("#1e1d1b", 0.65));
        gc.setLineWidth(1);
        for (int i = 0; i < 1 + w / 40; i++) {
            double cx = minX + r.nextDouble() * w;
            double cy = g - r.nextDouble() * maxH;
            for (int k = 0; k < 4; k++) {
                double nx = cx + r.nextDouble() * 14 - 7;
                double ny = cy + 4 + r.nextDouble() * 9;
                gc.strokeLine(cx, cy, nx, ny);
                cx = nx;
                cy = ny;
            }
        }
        gc.restore();

        gc.setStroke(OUTLINE.deriveColor(0, 1, 1, 0.75));
        gc.setLineWidth(1.5);
        gc.strokePolygon(px, py, px.length);
    }

    private static void window(GraphicsContext gc, Color dark,
                               double x, double y, double w, double h) {
        gc.setFill(dark);
        gc.fillRect(x, y, w, h);
        // recess shadow, broken glass and lit sill
        gc.setFill(Color.web("#000000", 0.45));
        gc.fillRect(x, y, w, 4);
        gc.fillRect(x, y, 3, h);
        gc.setFill(Color.web("#a9c4cc", 0.35));
        gc.fillPolygon(new double[]{x + 3, x + w * 0.6, x + 3},
                new double[]{y + h, y + h, y + h * 0.55}, 3);
        gc.setFill(Color.web("#e8e0c8", 0.35));
        gc.fillRect(x - 2, y + h, w + 4, 3);
    }

    private static void rebar(GraphicsContext gc, double x, double y) {
        gc.setStroke(OUTLINE);
        gc.setLineWidth(2.5);
        gc.strokeLine(x, y, x + 30, y - 4);
        gc.strokeLine(x + 18, y, x + 16, y - 30);
        gc.strokeLine(x + 26, y - 2, x + 28, y - 22);
    }

    private static void rubble(GraphicsContext gc, double x, double g,
                               long seed, Color color) {
        Random r = new Random(seed);
        for (int i = 0; i < 9; i++) {
            double bx = x + r.nextDouble() * 70 - 20;
            double w = 12 + r.nextDouble() * 22;
            double h = 7 + r.nextDouble() * 16;
            double[] px = {bx, bx + w * 0.3, bx + w * 0.8, bx + w};
            double[] py = {g, g - h, g - h * 0.7, g};
            gc.setFill(color.deriveColor(0, 1, 0.82 + r.nextDouble() * 0.25, 1));
            gc.fillPolygon(px, py, 4);
            gc.setStroke(OUTLINE);
            gc.setLineWidth(1.5);
            gc.strokePolygon(px, py, 4);
        }
    }

    private static void smoke(GraphicsContext gc, double x, double y,
                              double n, double time) {
        Color c = mix("#4f4c49", "#6d6470", n);
        for (int i = 0; i < 14; i++) {
            double t = (i / 14.0 + time * 0.04) % 1;
            double radius = 9 + t * 34;
            double px = x + t * t * 75 + Math.sin(i * 2.4 + t * 7) * 9;
            double py = y - t * 165;
            gc.setFill(radial(px, py, radius,
                    c.deriveColor(0, 1, 1 + t * 0.4, 0.55 * (1 - t))));
            gc.fillOval(px - radius, py - radius, radius * 2, radius * 2);
        }
    }

    private static void fire(GraphicsContext gc, double x, double g,
                             double n, double time) {
        glow(gc, x, g - 14, 85, Color.web("#ff8a2a", 0.45 * n));
        String[] colors = {"#d63a10", "#ff7a1a", "#ffc23c", "#fff2b0"};
        double[] size = {1, 0.78, 0.55, 0.3};
        for (int layer = 0; layer < colors.length; layer++) {
            gc.setFill(Color.web(colors[layer], 0.92 * n));
            for (int i = -1; i <= 1; i++) {
                double f = 1 + Math.sin(time * 9 + i * 2 + layer) * 0.18;
                double w = 9 * size[layer];
                double h = (i == 0 ? 40 : 24) * size[layer] * f;
                double cx = x + i * 10 * size[layer];
                gc.beginPath();
                gc.moveTo(cx - w, g);
                gc.bezierCurveTo(cx - w * 1.3, g - h * 0.45,
                        cx - 1, g - h * 0.55, cx + Math.sin(time * 7 + i) * 3, g - h);
                gc.bezierCurveTo(cx + 2, g - h * 0.55,
                        cx + w * 1.3, g - h * 0.4, cx + w, g);
                gc.fill();
            }
        }
    }

    private static void turret(GraphicsContext gc, double x, double g,
                               double n) {
        Color metal = mix("#5d6470", "#4a4f66", n);
        Color head = mix("#646b78", "#8c3440", n);
        Color glow = mix("#8ff2ff", "#ff4d5e", n);
        shape(gc, metal, x, g, new double[]{-40, -18, 18, 40},
                new double[]{0, 34, 34, 0});
        shape(gc, head, x, g, new double[]{-26, -18, 10, 30, 28, 4},
                new double[]{58, 82, 78, 58, 38, 34});
        // barrels, aimed up and to the left
        gc.setStroke(OUTLINE);
        gc.setLineWidth(11);
        gc.strokeLine(x - 14, g - 66, x - 66, g - 92);
        gc.strokeLine(x - 18, g - 52, x - 70, g - 78);
        gc.setStroke(mix("#9aa6b2", "#a7b4c8", n));
        gc.setLineWidth(7);
        gc.strokeLine(x - 14, g - 66, x - 66, g - 92);
        gc.strokeLine(x - 18, g - 52, x - 70, g - 78);
        gc.setFill(glow);
        gc.fillOval(x - 5, g - 64, 16, 16);
    }

    private static void turretPulse(GraphicsContext gc, double x, double g,
                                    double n, double time) {
        Color glow = mix("#8ff2ff", "#ff4d5e", n);
        double pulse = 0.55 + 0.45 * Math.sin(time * 4);
        gc.setStroke(glow.deriveColor(0, 1, 1, pulse));
        gc.setLineWidth(3);
        gc.strokeLine(x - 72, g - 87, x - 122, g - 112);
        gc.setFill(glow);
        gc.fillOval(x - 76, g - 91, 9, 9);
    }

    private static void pillar(GraphicsContext gc, double x, double g,
                               double n) {
        shape(gc, mix("#4f5866", "#39415a", n), x, g,
                new double[]{-34, -22, -20, -4, 10, 30, 30, 40},
                new double[]{0, 14, 132, 126, 150, 146, 14, 0});
        rebar(gc, x - 34, g - 138);
        gc.setFill(Color.web("#e8505c"));
        for (int i = 0; i < 3; i++) {
            gc.fillRect(x - 13, g - 92 + i * 9, 17, 4);
        }
    }

    private static void pillarPulse(GraphicsContext gc, double x, double g,
                                    double time) {
        gc.setFill(Color.web("#5fe6f2", 0.7 + 0.3 * Math.sin(time * 3)));
        gc.fillRect(x + 17, g - 118, 4, 84);
    }

    private static Color mix(String day, String night, double n) {
        return Color.web(day).interpolate(Color.web(night), n);
    }

    private static RadialGradient radial(double cx, double cy, double r, Color c) {
        return new RadialGradient(0, 0, cx, cy, r, false, CycleMethod.NO_CYCLE,
                new Stop(0, c), new Stop(1, c.deriveColor(0, 1, 1, 0)));
    }

    private static void glow(GraphicsContext gc, double cx, double cy,
                             double r, Color c) {
        if (c.getOpacity() <= 0) return;
        gc.setFill(radial(cx, cy, r, c));
        gc.fillOval(cx - r, cy - r, r * 2, r * 2);
    }

    private static void haze(GraphicsContext gc, double viewW, double groundY,
                             double height, double n) {
        Color c = mix("#ece6d2", "#463c68", n);
        gc.setFill(new LinearGradient(0, groundY - height, 0, groundY, false,
                CycleMethod.NO_CYCLE, new Stop(0, c.deriveColor(0, 1, 1, 0)),
                new Stop(1, c.deriveColor(0, 1, 1, 0.55))));
        gc.fillRect(0, groundY - height, viewW, height);
    }
}