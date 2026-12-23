package project.aoop.space_sandbox.render;

import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.TextAlignment;
import org.springframework.stereotype.Component;
import project.aoop.space_sandbox.config.UpgradeConfig;
import project.aoop.space_sandbox.service.LevelService;
import project.aoop.space_sandbox.service.ShipStats;
import project.aoop.space_sandbox.service.ShipUpgradeService;

/** Canvas-based upgrade tree. Open it from a menu with {@link #open()}. */
@Component
public class ShipUpgradeScreen {

    private static final Color PANEL = Color.color(0.015, 0.035, 0.08, 0.96);
    private static final Color CARD = Color.color(0.06, 0.10, 0.17, 0.94);
    private static final Color ACCENT = Color.web("#4dffc8");
    private static final double MARGIN = 28.0; // screen edge padding
    private static final double GAP = 12.0; // gap between branch columns and cards
    private static final double HEADER_HEIGHT = 54.0; // resource bar height
    private static final double CARD_HEIGHT = 82.0; // upgrade card height
    private static final UpgradeConfig.Branch[] BRANCHES = UpgradeConfig.Branch.values();
    private static final String[] BRANCH_LABELS = {"ENGINE", "DEFENSE", "WEAPONS"};

    private final ShipUpgradeService upgrades;
    private final ShipStats stats;
    private final LevelService levels;
    private UpgradeConfig.NodeId selected = UpgradeConfig.NodeId.THRUSTERS;
    private boolean open;
    private final int[] branchRows = new int[BRANCHES.length];

    public ShipUpgradeScreen(ShipUpgradeService upgrades, ShipStats stats, LevelService levels) {
        this.upgrades = upgrades;
        this.stats = stats;
        this.levels = levels;
    }

    public void open() { open = true; }
    public void close() { open = false; }
    public boolean isOpen() { return open; }

    /** Returns true when the open screen consumed the pointer event. */
    public boolean handleClick(double x, double y, double width, double height) {
        if (!open) return false;
        if (x >= width - MARGIN - 92 && x <= width - MARGIN
                && y >= MARGIN && y <= MARGIN + HEADER_HEIGHT) {
            close();
            return true;
        }

        UpgradeConfig.Definition[] definitions = UpgradeConfig.definitions();
        resetBranchRows();
        for (UpgradeConfig.Definition definition : definitions) {
            int row = branchRows[definition.branch().ordinal()]++;
            double cardX = columnX(definition.branch(), width);
            double cardY = cardY(row);
            double cardWidth = columnWidth(width);
            if (x >= cardX && x <= cardX + cardWidth
                    && y >= cardY && y <= cardY + CARD_HEIGHT) {
                selected = definition.id();
                return true;
            }
        }

        double panelX = panelX(width);
        double panelWidth = width - panelX - MARGIN;
        double buttonY = height - MARGIN - 62;
        if (x >= panelX + 20 && x <= panelX + panelWidth - 20
                && y >= buttonY && y <= buttonY + 46) {
            upgrades.buy(selected, levels.getLevel());
            return true;
        }
        return true;
    }

    public void render(GraphicsContext gc, double width, double height) {
        if (!open) return;
        gc.save();
        gc.setGlobalAlpha(1.0);
        gc.setFill(PANEL);
        gc.fillRect(0, 0, width, height);
        drawHeader(gc, width);
        drawCards(gc, width);
        drawDetails(gc, width, height);
        gc.restore();
    }

    private void drawHeader(GraphicsContext gc, double width) {
        gc.setFill(Color.color(0.04, 0.09, 0.15, 1));
        gc.fillRoundRect(MARGIN, MARGIN, width - MARGIN * 2, HEADER_HEIGHT, 12, 12);
        gc.setTextAlign(TextAlignment.LEFT);
        gc.setFont(Font.font("Courier New", FontWeight.BOLD, 18));
        gc.setFill(Color.WHITE);
        gc.fillText("SHIP UPGRADES", MARGIN + 18, MARGIN + 34);
        gc.setFont(Font.font("Courier New", FontWeight.BOLD, 14));
        gc.setFill(Color.web("#ffca65"));
        gc.fillText("SCRAP  " + upgrades.getScrap(), MARGIN + 260, MARGIN + 33);
        gc.setFill(Color.web("#65e5ff"));
        gc.fillText("ALIEN CORES  " + upgrades.getAlienCores(), MARGIN + 430, MARGIN + 33);
        gc.setTextAlign(TextAlignment.CENTER);
        gc.setFill(Color.color(1, 1, 1, 0.85));
        gc.fillText("CLOSE", width - MARGIN - 46, MARGIN + 33);
    }

    private void drawCards(GraphicsContext gc, double width) {
        resetBranchRows();
        gc.setTextAlign(TextAlignment.LEFT);
        for (UpgradeConfig.Branch branch : BRANCHES) {
            double x = columnX(branch, width);
            gc.setFont(Font.font("Courier New", FontWeight.BOLD, 13));
            gc.setFill(ACCENT);
            gc.fillText(BRANCH_LABELS[branch.ordinal()], x, MARGIN + HEADER_HEIGHT + 22);
        }

        for (UpgradeConfig.Definition definition : UpgradeConfig.definitions()) {
            int row = branchRows[definition.branch().ordinal()]++;
            double x = columnX(definition.branch(), width);
            double y = cardY(row);
            double cardWidth = columnWidth(width);
            boolean focused = definition.id() == selected;
            gc.setFill(focused ? Color.color(0.08, 0.18, 0.22, 1) : CARD);
            gc.fillRoundRect(x, y, cardWidth, CARD_HEIGHT, 10, 10);
            gc.setStroke(focused ? ACCENT : Color.color(1, 1, 1, 0.12));
            gc.setLineWidth(focused ? 1.5 : 1);
            gc.strokeRoundRect(x, y, cardWidth, CARD_HEIGHT, 10, 10);

            int rank = upgrades.getRank(definition.id());
            gc.setTextAlign(TextAlignment.LEFT);
            gc.setFont(Font.font("Courier New", FontWeight.BOLD, 12));
            gc.setFill(Color.WHITE);
            gc.fillText(definition.label(), x + 12, y + 25);
            gc.setFont(Font.font("Courier New", 10));
            gc.setFill(Color.color(1, 1, 1, 0.58));
            gc.fillText("RANK " + rank + " / " + definition.maxRank(),
                    x + 12, y + 43);
            drawPips(gc, definition, rank, x + 12, y + 61);
        }
    }

    private void drawPips(GraphicsContext gc, UpgradeConfig.Definition definition,
                          int rank, double x, double y) {
        for (int i = 0; i < definition.maxRank(); i++) {
            gc.setFill(i < rank ? ACCENT : Color.color(1, 1, 1, 0.16));
            gc.fillOval(x + i * 18, y, 10, 10);
        }
    }

    private void drawDetails(GraphicsContext gc, double width, double height) {
        double x = panelX(width);
        double panelWidth = width - x - MARGIN;
        double y = MARGIN + HEADER_HEIGHT + 20;
        double panelHeight = height - y - MARGIN;
        UpgradeConfig.Definition definition = UpgradeConfig.definition(selected);
        int rank = upgrades.getRank(selected);
        int nextRank = Math.min(definition.maxRank(), rank + 1);
        ShipUpgradeService.PurchaseStatus status =
                upgrades.getPurchaseStatus(selected, levels.getLevel());

        gc.setFill(Color.color(0.04, 0.08, 0.14, 0.96));
        gc.fillRoundRect(x, y, panelWidth, panelHeight, 12, 12);
        gc.setStroke(Color.color(1, 1, 1, 0.12));
        gc.strokeRoundRect(x, y, panelWidth, panelHeight, 12, 12);
        gc.setTextAlign(TextAlignment.LEFT);
        gc.setFill(ACCENT);
        gc.setFont(Font.font("Courier New", FontWeight.BOLD, 17));
        gc.fillText(definition.label(), x + 20, y + 34);
        gc.setFill(Color.color(1, 1, 1, 0.72));
        gc.setFont(Font.font("Courier New", 12));
        gc.fillText(definition.description(), x + 20, y + 62);

        if (rank < definition.maxRank()) {
            double before = stats.previewValue(selected, rank);
            double after = stats.previewValue(selected, rank + 1);
            String unit = stats.previewUnit(selected);
            gc.setFill(Color.color(1, 1, 1, 0.55));
            gc.fillText("RANK " + rank + "  →  " + (rank + 1), x + 20, y + 108);
            gc.setFill(Color.WHITE);
            gc.setFont(Font.font("Courier New", FontWeight.BOLD, 15));
            gc.fillText(format(before) + "  →  " + format(after) + " " + unit,
                    x + 20, y + 136);
        } else {
            gc.setFill(Color.color(1, 1, 1, 0.72));
            gc.fillText("Maximum rank reached", x + 20, y + 112);
        }

        int scrapCost = upgrades.getNextScrapCost(selected);
        int coreCost = upgrades.getNextCoreCost(selected);
        gc.setFill(Color.web("#ffca65"));
        gc.setFont(Font.font("Courier New", FontWeight.BOLD, 12));
        gc.fillText("COST  " + scrapCost + " scrap  +  " + coreCost + " Alien Cores",
                x + 20, y + 184);
        gc.setFill(Color.color(1, 1, 1, 0.56));
        gc.setFont(Font.font("Courier New", 11));
        gc.fillText("Requires player level " + Math.min(definition.maxRank(), rank + 1),
                x + 20, y + 208);

        double buttonY = height - MARGIN - 62;
        boolean canBuy = status == ShipUpgradeService.PurchaseStatus.READY;
        gc.setFill(canBuy ? Color.color(0.1, 0.72, 0.53, 0.9)
                : Color.color(1, 1, 1, 0.10));
        gc.fillRoundRect(x + 20, buttonY, panelWidth - 40, 46, 10, 10);
        gc.setStroke(canBuy ? ACCENT : Color.color(1, 1, 1, 0.12));
        gc.strokeRoundRect(x + 20, buttonY, panelWidth - 40, 46, 10, 10);
        gc.setTextAlign(TextAlignment.CENTER);
        gc.setFill(canBuy ? Color.WHITE : Color.color(1, 1, 1, 0.55));
        gc.setFont(Font.font("Courier New", FontWeight.BOLD, 13));
        gc.fillText(canBuy ? "BUY RANK " + nextRank : ShipUpgradeService.reason(status),
                x + panelWidth / 2, buttonY + 28);
    }

    private double columnWidth(double width) {
        double leftWidth = panelX(width) - MARGIN - GAP;
        return (leftWidth - GAP * 2) / 3;
    }

    private static double cardY(int row) {
        return MARGIN + HEADER_HEIGHT + 38 + row * (CARD_HEIGHT + 10);
    }

    private void resetBranchRows() {
        for (int i = 0; i < branchRows.length; i++) branchRows[i] = 0;
    }

    private double columnX(UpgradeConfig.Branch branch, double width) {
        double leftWidth = panelX(width) - MARGIN - GAP;
        double columnWidth = (leftWidth - GAP * 2) / 3;
        return MARGIN + branch.ordinal() * (columnWidth + GAP);
    }

    private double panelX(double width) {
        return width - Math.max(280, width * 0.30) - MARGIN;
    }

    private static String format(double value) {
        return String.format(java.util.Locale.ROOT, "%.1f", value);
    }
}
