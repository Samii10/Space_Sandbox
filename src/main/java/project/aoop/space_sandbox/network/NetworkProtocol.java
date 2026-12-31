package project.aoop.space_sandbox.network;

import java.io.BufferedReader;
import java.io.IOException;

/** Protocol-level framing and direction checks shared by the network session. */
final class NetworkProtocol {

    private static final int MAX_LINE_LENGTH = 4096;

    private NetworkProtocol() {}

    static String readLine(BufferedReader reader) throws IOException {
        StringBuilder line = new StringBuilder();
        int character;
        while ((character = reader.read()) != -1) {
            if (character == '\n') return line.toString();
            if (character == '\r') continue;
            if (line.length() >= MAX_LINE_LENGTH) {
                throw new IOException("network message exceeds the maximum length");
            }
            line.append((char) character);
        }
        return line.isEmpty() ? null : line.toString();
    }

    static boolean isAllowedInbound(NetworkService.Mode receiverMode, MessageType type) {
        if (receiverMode == null || type == null) return false;
        return switch (receiverMode) {
            case HOST -> switch (type) {
                case SHIP, FIRE, BEAM, CHAT -> true;
                default -> false;
            };
            case CLIENT -> switch (type) {
                case SHIP, FIRE, BEAM, LEVEL, PLANETS, WARP, FLOW, PICKUP, CHAT -> true;
                default -> false;
            };
            case OFFLINE -> false;
        };
    }
}