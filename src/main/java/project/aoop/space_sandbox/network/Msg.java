package project.aoop.space_sandbox.network;

import java.util.Arrays;
import java.util.Locale;

/** One network message = one line of text: TYPE|field|field|... */
public final class Msg {

    private static final double MAX_POSITION = 1_000_000_000.0;
    private static final double MAX_VELOCITY = 10_000.0;
    private static final double MAX_ANGLE = 1_000_000_000.0;
    private static final double MAX_PROJECTILE_LIFETIME = 60.0;
    private static final double MAX_PLANET_ANGLE = 1_000_000.0;
    private static final int MAX_SHIP_HEALTH = 250;
    private static final int MAX_CHAT_PAYLOAD_LENGTH = 1100;
    private static final int MAX_BYE_REASON_LENGTH = 128;

    public final MessageType type;
    private final String[] f;

    private Msg(MessageType type, String[] f) {
        this.type = type;
        this.f = f;
    }

    public static Msg of(MessageType type, Object... fields) {
        String[] s = new String[fields.length];
        for (int i = 0; i < fields.length; i++) {
            Object o = fields[i];
            // Locale.ROOT: always a dot as the decimal separator, whatever the PC's language
            s[i] = (o instanceof Double d) ? String.format(Locale.ROOT, "%.4f", d) : String.valueOf(o);
        }
        return new Msg(type, s);
    }

    public String encode() {
        return f.length == 0 ? type.name() : type.name() + "|" + String.join("|", f);
    }

    /** Returns null for anything that isn't a valid message. */
    public static Msg decode(String line) {
        if (line == null || line.isBlank()) return null;
        String[] parts = line.split("\\|", -1);
        try {
            Msg message = new Msg(MessageType.valueOf(parts[0]),
                    Arrays.copyOfRange(parts, 1, parts.length));
            return message.hasValidShape() ? message : null;
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private boolean hasValidShape() {
        return switch (type) {
            case HELLO -> size() == 1 && isInteger(0, 0, Integer.MAX_VALUE);
            case WELCOME -> size() == 3
                    && isInteger(0, 0, Integer.MAX_VALUE)
                    && isInteger(1, 1, 8)
                    && isBoolean(2);
            case FULL, PING -> size() == 0;
            case SHIP -> size() == 7
                    && isFiniteInRange(0, -MAX_POSITION, MAX_POSITION)
                    && isFiniteInRange(1, -MAX_POSITION, MAX_POSITION)
                    && isFiniteInRange(2, -MAX_VELOCITY, MAX_VELOCITY)
                    && isFiniteInRange(3, -MAX_VELOCITY, MAX_VELOCITY)
                    && isFiniteInRange(4, -MAX_ANGLE, MAX_ANGLE)
                    && isInteger(5, 0, MAX_SHIP_HEALTH)
                    && isBoolean(6);
            case FIRE -> size() == 6
                    && isFiniteInRange(0, -MAX_POSITION, MAX_POSITION)
                    && isFiniteInRange(1, -MAX_POSITION, MAX_POSITION)
                    && isFiniteInRange(2, -MAX_VELOCITY, MAX_VELOCITY)
                    && isFiniteInRange(3, -MAX_VELOCITY, MAX_VELOCITY)
                    && isFiniteInRange(4, -MAX_ANGLE, MAX_ANGLE)
                    && isFiniteInRange(5, 0, MAX_PROJECTILE_LIFETIME);
            case BEAM -> size() == 1 && isFiniteInRange(0, 0, 1);
            case LEVEL -> size() == 2
                    && isInteger(0, 1, 8)
                    && isBoolean(1);
            case PLANETS -> hasValidPlanetFields();
            case WARP -> size() == 3
                    && ("START".equals(s(0)) || "FINISH".equals(s(0)))
                    && s(1).matches("[A-Z_]{1,24}")
                    && s(2).matches("[A-Z_]{1,24}");
            case FLOW -> size() == 2
                    && ("SPACE_CLEARED".equals(s(0)) || "GROUND_CLEARED".equals(s(0))
                    || "RELAY_SPAWNED".equals(s(0)) || "RELAY_DESTROYED".equals(s(0)))
                    && isInteger(1, 1, 8);
            case PICKUP -> (size() == 2 && "COLLECTED".equals(s(0))
                    && "LASER_CORE".equals(s(1))
                    || size() == 6 && "SPAWN".equals(s(0))
                    && "LASER_CORE".equals(s(1))
                    && isFiniteInRange(2, -MAX_POSITION, MAX_POSITION)
                    && isFiniteInRange(3, -MAX_POSITION, MAX_POSITION)
                    && isFiniteInRange(4, -MAX_VELOCITY, MAX_VELOCITY)
                    && isFiniteInRange(5, -MAX_VELOCITY, MAX_VELOCITY));
            case CHAT -> size() == 1 && !s(0).isEmpty()
                    && s(0).length() <= MAX_CHAT_PAYLOAD_LENGTH;
            case BYE -> size() == 1 && !s(0).isEmpty()
                    && s(0).length() <= MAX_BYE_REASON_LENGTH;
        };
    }

    private boolean hasValidPlanetFields() {
        if (size() == 0 || size() > 32) return false;
        for (String field : f) {
            int separator = field.indexOf('=');
            if (separator <= 0 || separator != field.lastIndexOf('=')) return false;
            try {
                double angle = Double.parseDouble(field.substring(separator + 1));
                if (!Double.isFinite(angle) || Math.abs(angle) > MAX_PLANET_ANGLE) {
                    return false;
                }
            } catch (NumberFormatException e) {
                return false;
            }
        }
        return true;
    }

    private boolean isFiniteInRange(int index, double min, double max) {
        try {
            double value = d(index);
            return Double.isFinite(value) && value >= min && value <= max;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    private boolean isInteger(int index, int min, int max) {
        try {
            int value = i(index);
            return value >= min && value <= max;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    private boolean isBoolean(int index) {
        return "true".equals(f[index]) || "false".equals(f[index]);
    }

    public int     size()       { return f.length; }
    public String  s(int index) { return f[index]; }
    public double  d(int index) { return Double.parseDouble(f[index]); }
    public int     i(int index) { return Integer.parseInt(f[index]); }
    public boolean b(int index) { return Boolean.parseBoolean(f[index]); }
}