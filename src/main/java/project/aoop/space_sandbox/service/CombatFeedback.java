package project.aoop.space_sandbox.service;

import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Screen shake, hit-stop, floating damage numbers, and the kill combo state.
 * Drawing is handled by CombatHudRenderer.
 */
@Component
public class CombatFeedback {

    public static final int STYLE_NORMAL = 0;
    public static final int STYLE_EXPOSED = 1;
    public static final int STYLE_PLAYER = 2;
    public static final int STYLE_COMBO = 3;

    public static final double POPUP_LIFE = 0.9;
    private static final double SHAKE_MAX = 16.0;
    private static final double SHAKE_DECAY = 38.0;
    private static final double COMBO_WINDOW = 4.0;
    private static final double NUMBER_FLUSH = 0.28;

    public static final class Popup {
        public final double x, y;
        public final String text;
        public final int style;
        public double age;

        Popup(double x, double y, String text, int style) {
            this.x = x;
            this.y = y;
            this.text = text;
            this.style = style;
        }
    }

    private static final class Accum {
        double x, y, sum, timer;
        boolean exposed;
    }

    private final List<Popup> popups = new ArrayList<>();
    private final Map<Object, Accum> accum = new HashMap<>();
    private final Random rng = new Random();

    private double shakeAmp, shakeX, shakeY;
    private double hitStop;
    private int combo;
    private double comboTimer;
    private double comboWindow = COMBO_WINDOW;

    public void shake(double amount) {
        shakeAmp = Math.min(SHAKE_MAX, Math.max(shakeAmp, amount));
    }

    public void hitStop(double seconds) {
        hitStop = Math.max(hitStop, Math.min(0.2, seconds));
    }

    /** Damage from continuous beams is combined into one popup per target. */
    public void enemyHit(Object target, double x, double y, double amount, boolean exposed) {
        if (amount <= 0) return;
        Accum a = accum.computeIfAbsent(target, k -> new Accum());
        a.x = x;
        a.y = y;
        a.sum += amount;
        a.exposed |= exposed;
    }

    public void playerHit(double amount) {
        shake(Math.min(9.0, 2.5 + amount * 0.35));
    }

    public void blast(double radius) {
        shake(Math.min(10.0, 2.0 + radius * 0.9));
    }

    /** Records a kill and returns the combo count for reward calculations. */
    public int kill(double x, double y, boolean boss) {
        combo++;
        comboTimer = comboWindow;
        shake(boss ? 14.0 : 2.2 + Math.min(combo, 6) * 0.25);
        hitStop(boss ? 0.16 : (combo % 5 == 0 ? 0.06 : 0.03));
        if (combo >= 2) popups.add(new Popup(x, y, "x" + combo, STYLE_COMBO));
        return combo;
    }

    /** Pass real frame time so feedback timers continue during hit-stop. */
    public void update(double dt) {
        if (dt <= 0) return;
        if (hitStop > 0) hitStop = Math.max(0, hitStop - dt);

        shakeAmp = Math.max(0, shakeAmp - SHAKE_DECAY * dt);
        if (shakeAmp > 0.05) {
            shakeX = (rng.nextDouble() * 2 - 1) * shakeAmp;
            shakeY = (rng.nextDouble() * 2 - 1) * shakeAmp;
        } else {
            shakeX = 0;
            shakeY = 0;
        }

        if (comboTimer > 0) {
            comboTimer -= dt;
            if (comboTimer <= 0) combo = 0;
        }

        Iterator<Map.Entry<Object, Accum>> it = accum.entrySet().iterator();
        while (it.hasNext()) {
            Accum a = it.next().getValue();
            a.timer += dt;
            if (a.timer < NUMBER_FLUSH) continue;
            long shown = Math.round(a.sum);
            if (shown >= 1) {
                popups.add(new Popup(a.x, a.y, String.valueOf(shown),
                        a.exposed ? STYLE_EXPOSED : STYLE_NORMAL));
            }
            it.remove();
        }

        Iterator<Popup> pi = popups.iterator();
        while (pi.hasNext()) {
            Popup p = pi.next();
            p.age += dt;
            if (p.age >= POPUP_LIFE) pi.remove();
        }
    }

    public void reset() {
        popups.clear();
        accum.clear();
        shakeAmp = shakeX = shakeY = 0;
        hitStop = 0;
        combo = 0;
        comboTimer = 0;
    }

    public void setComboWindow(double seconds) {
        comboWindow = Math.max(1.0, Double.isFinite(seconds) ? seconds : COMBO_WINDOW);
    }

    public double timeScale() { return hitStop > 0 ? 0.1 : 1.0; }
    public double getShakeX() { return shakeX; }
    public double getShakeY() { return shakeY; }
    public int getCombo() { return combo; }
    public double getComboFraction() { return Math.max(0, Math.min(1, comboTimer / comboWindow)); }
    public List<Popup> getPopups() { return popups; }
}