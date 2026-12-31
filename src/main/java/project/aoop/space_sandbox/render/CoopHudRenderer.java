package project.aoop.space_sandbox.render;

import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.TextAlignment;
import org.springframework.stereotype.Component;
import project.aoop.space_sandbox.input.InputHandler;
import project.aoop.space_sandbox.network.NetworkService;
import project.aoop.space_sandbox.service.GameSession;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/** Small co-op status chip, short-lived notices ("Partner joined"), and the key hint. */
@Component
public class CoopHudRenderer {

    private final NetworkService network;
    private final InputHandler input;
    private final Deque<NetworkService.ChatMessage> chatMessages = new ArrayDeque<>();

    private String notice = "";
    private long   noticeUntil = 0;
    private boolean chatSessionActive;

    public CoopHudRenderer(NetworkService network, GameSession session, InputHandler input) {
        this.network = network;
        this.input = input;
        session.setNoticeListener(text -> {
            notice = text;
            noticeUntil = System.nanoTime() + 6_000_000_000L;
        });
        network.setChatListener(message -> {
            chatMessages.addLast(message);
            while (chatMessages.size() > 20) chatMessages.removeFirst();
        });
    }

    public void render(GraphicsContext gc, double W, double H) {
        boolean active = network.isActive();
        if (active != chatSessionActive) {
            chatMessages.clear();
            chatSessionActive = active;
        }

        gc.save();
        gc.setTextAlign(TextAlignment.LEFT);

        double y = 172;
        if (network.isActive()) {
            boolean online = network.isConnected();
            gc.setFont(Font.font("Courier New", FontWeight.BOLD, 10));
            gc.setFill(Color.web("#ff9f43"));
            gc.fillText(network.isHost() ? "P1 · HOST" : "P2 · GUEST", 14, y);
            gc.setFill(online ? Color.web("#4dffc8") : Color.color(1, 1, 1, 0.55));
            gc.fillText(online ? "· PARTNER ONLINE" : "· WAITING", 86, y);
            y += 14;
        }

        if (System.nanoTime() < noticeUntil && !notice.isEmpty()) {
            gc.setFont(Font.font("Courier New", FontWeight.BOLD, 12));
            double w = notice.length() * 7.6 + 24;
            gc.setFill(Color.color(0, 0, 0, 0.6));
            gc.fillRoundRect(12, y, w, 26, 8, 8);
            gc.setFill(Color.web("#ffd166"));
            gc.fillText(notice, 24, y + 17);
        }

        boolean chatAvailable = active && network.isConnected();
        boolean chatOpen = chatAvailable && input.isChatInputActive();
        List<String> chatLines = chatDisplayLines(W);
        if (chatAvailable) {
            double boxW = Math.min(360, Math.max(1, W - 24));
            double boxH = chatLines.size() * 18 + 34;
            double boxY = H - 10 - boxH;
            gc.setFill(Color.color(0, 0, 0, 0.62));
            gc.fillRoundRect(12, boxY, boxW, boxH, 8, 8);
            gc.setFont(Font.font("Courier New", 11));
            int row = 0;
            for (String line : chatLines) {
                gc.setFill(Color.color(1, 1, 1, 0.9));
                gc.fillText(line, 22, boxY + 17 + row++ * 18);
            }
            double inputY = boxY + boxH - 10;
            gc.setFill(Color.color(1, 1, 1, 0.12));
            gc.fillRect(12, inputY - 21, boxW, 31);
            gc.setFill(Color.web("#9de8d1"));
            gc.setFont(Font.font("Courier New", FontWeight.BOLD, 11));
            gc.fillText("Team:", 22, inputY);
            gc.setFill(Color.color(1, 1, 1, chatOpen ? 0.95 : 0.50));
            gc.setFont(Font.font("Courier New", 11));
            String draft = chatOpen ? input.getChatDraft() : "Press Enter to chat";
            int visibleChars = Math.max(1, (int) ((boxW - 78) / 7));
            if (draft.length() > visibleChars) {
                draft = draft.substring(draft.length() - visibleChars);
            }
            gc.fillText(draft + (chatOpen && System.currentTimeMillis() / 500 % 2 == 0 ? "|" : ""),
                    68, inputY);
        }

        gc.setTextAlign(TextAlignment.RIGHT);
        gc.setFont(Font.font("Courier New", 11));
        gc.setFill(Color.color(1, 1, 1, 0.30));
        gc.fillText(network.isConnected()
                ? (chatOpen ? "Enter = send | Esc = cancel" : "Enter = team chat | K = back to menu")
                : "K = back to menu", W - 14, H - 14);
        gc.restore();
    }

    private List<String> chatDisplayLines(double W) {
        double boxW = Math.min(360, Math.max(1, W - 24));
        int maxChars = Math.max(12, (int) ((boxW - 20) / 7));
        List<String> lines = new ArrayList<>();
        for (NetworkService.ChatMessage message : chatMessages) {
            String remaining = "(Team) " + message.sender() + ": " + message.text();
            while (remaining.length() > maxChars) {
                int split = remaining.lastIndexOf(' ', maxChars);
                if (split <= 0) split = maxChars;
                lines.add(remaining.substring(0, split));
                remaining = "        " + remaining.substring(split).stripLeading();
            }
            lines.add(remaining);
        }
        return lines.size() <= 7 ? lines : lines.subList(lines.size() - 7, lines.size());
    }
}