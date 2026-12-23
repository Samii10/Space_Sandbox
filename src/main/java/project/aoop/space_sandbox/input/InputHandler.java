package project.aoop.space_sandbox.input;

import javafx.scene.Scene;
import javafx.scene.Cursor;
import javafx.scene.input.KeyCode;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import org.springframework.stereotype.Component;

import java.util.HashSet;
import java.util.Set;

@Component
public class InputHandler {

    private final Set<KeyCode> held = new HashSet<>();
    private final Set<KeyCode> pressed = new HashSet<>();
    private final Set<KeyCode> released = new HashSet<>();
    private Scene scene;

    private boolean mouseHeld                 = false;
    private boolean mouseJustPressed          = false;
    private boolean mouseJustReleased         = false;
    private boolean secondaryMouseHeld        = false;
    private boolean secondaryMouseJustPressed = false;
    private boolean secondaryMouseJustReleased = false;
    private boolean mouseSeen                 = false;   // false until the mouse has moved over the window
    private double  mouseX = 0, mouseY = 0;
    private boolean chatInputActive;
    private boolean chatSubmitRequested;
    private boolean chatCancelRequested;
    private final StringBuilder chatDraft = new StringBuilder();

    public void attach(Scene scene) {
        this.scene = scene;
        scene.setOnKeyPressed(e -> {
            if (chatInputActive) {
                switch (e.getCode()) {
                    case ENTER -> chatSubmitRequested = true;
                    case ESCAPE -> chatCancelRequested = true;
                    case BACK_SPACE -> {
                        if (!chatDraft.isEmpty()) chatDraft.deleteCharAt(chatDraft.length() - 1);
                    }
                    default -> { }
                }
                e.consume();
                return;
            }
            if (!held.contains(e.getCode())) pressed.add(e.getCode());
            held.add(e.getCode());
        });
        scene.setOnKeyReleased(e -> {
            if (chatInputActive) {
                e.consume();
                return;
            }
            if (held.contains(e.getCode())) released.add(e.getCode());
            held.remove(e.getCode());
        });
        scene.setOnKeyTyped(e -> {
            if (!chatInputActive) return;
            String character = e.getCharacter();
            if (character != null && !character.isEmpty()
                    && !Character.isISOControl(character.charAt(0))
                    && chatDraft.length() < 200) {
                chatDraft.append(character);
            }
            e.consume();
        });
    }

    public void setCursorHidden(boolean hidden) {
        if (scene != null) scene.setCursor(hidden ? Cursor.NONE : Cursor.DEFAULT);
    }

    public void attachMouse(Scene scene) {
        scene.setOnMouseMoved(this::track);
        // while a button is held JavaFX sends DRAGGED instead of MOVED, so the ship
        // would stop aiming whenever you shoot unless we listen to both
        scene.setOnMouseDragged(this::track);

        scene.setOnMousePressed(e -> {
            if (chatInputActive) {
                e.consume();
                return;
            }
            track(e);
            if (e.getButton() == MouseButton.PRIMARY) {
                mouseHeld        = true;
                mouseJustPressed = true;
            } else if (e.getButton() == MouseButton.SECONDARY) {
                secondaryMouseHeld = true;
                secondaryMouseJustPressed = true;
            }
        });

        scene.setOnMouseReleased(e -> {
            if (chatInputActive) {
                e.consume();
                return;
            }
            track(e);
            if (e.getButton() == MouseButton.PRIMARY) {
                mouseHeld         = false;
                mouseJustReleased = true;
            } else if (e.getButton() == MouseButton.SECONDARY) {
                secondaryMouseHeld = false;
                secondaryMouseJustReleased = true;
            }
        });
    }

    private void track(MouseEvent e) {
        mouseX = e.getX();
        mouseY = e.getY();
        mouseSeen = true;
    }

    /** Call once per frame AFTER checking the "just pressed / released" flags. */
    public void clearFrameState() {
        mouseJustPressed          = false;
        mouseJustReleased         = false;
        secondaryMouseJustPressed = false;
        secondaryMouseJustReleased = false;
        pressed.clear();
        released.clear();
    }

    public void clearAllKeyState() {
        held.clear();
        pressed.clear();
        released.clear();
        mouseHeld = false;
        mouseJustPressed = false;
        mouseJustReleased = false;
        secondaryMouseJustPressed = false;
        secondaryMouseJustReleased = false;
        secondaryMouseHeld = false;
    }

    public void beginChatInput() {
        chatInputActive = true;
        chatSubmitRequested = false;
        chatCancelRequested = false;
        chatDraft.setLength(0);
        held.clear();
        pressed.clear();
        released.clear();
        mouseHeld = false;
        mouseJustPressed = false;
        mouseJustReleased = false;
        secondaryMouseJustPressed = false;
        secondaryMouseJustReleased = false;
        secondaryMouseHeld = false;
    }

    public void endChatInput() {
        chatInputActive = false;
        chatSubmitRequested = false;
        chatCancelRequested = false;
        chatDraft.setLength(0);
        held.clear();
        pressed.clear();
        released.clear();
    }

    public boolean isChatInputActive() { return chatInputActive; }
    public String getChatDraft() { return chatDraft.toString(); }
    public boolean consumeChatSubmit() {
        boolean requested = chatSubmitRequested;
        chatSubmitRequested = false;
        return requested;
    }
    public boolean consumeChatCancel() {
        boolean requested = chatCancelRequested;
        chatCancelRequested = false;
        return requested;
    }

    public boolean isPressed(KeyCode key) { return pressed.contains(key); }
    public boolean isReleased(KeyCode key) { return released.contains(key); }
    public boolean isHeld(KeyCode key) { return held.contains(key); }

    private boolean is(KeyCode k) { return held.contains(k); }

    // ── movement: W/S = forward/back, D/A = right/left (arrow keys too) ──

    /** +1 forward, -1 backward, 0 neither or both. */
    public double forwardAxis() {
        double f = (is(KeyCode.W) || is(KeyCode.UP))   ? 1 : 0;
        double b = (is(KeyCode.S) || is(KeyCode.DOWN)) ? 1 : 0;
        return f - b;
    }

    /** +1 right, -1 left, 0 neither or both. */
    public double strafeAxis() {
        double r = (is(KeyCode.D) || is(KeyCode.RIGHT)) ? 1 : 0;
        double l = (is(KeyCode.A) || is(KeyCode.LEFT))  ? 1 : 0;
        return r - l;
    }

    public boolean thrustForward() { return forwardAxis() > 0; }

    // ── other keys ───────────────────────────────────────────────────────

    public boolean brake()     { return is(KeyCode.SPACE);  }
    public boolean boostKey() { return is(KeyCode.SHIFT); }
    public boolean evasiveKey() { return is(KeyCode.V); }
    public boolean evasivePressed() { return isPressed(KeyCode.V); }
    public boolean debugResourcesPressed() { return isPressed(KeyCode.F3); }
    public boolean driftKey() { return evasiveKey(); }
    public boolean weaponSwitchPressed() { return isPressed(KeyCode.Q); }
    public boolean dashPressed() { return isPressed(KeyCode.E); }
    public boolean storySkipPressed() { return pressed.remove(KeyCode.E); }
    public boolean storyAdvancePressed() {
        boolean advance = pressed.remove(KeyCode.ENTER)
                | pressed.remove(KeyCode.SPACE) | mouseJustPressed;
        if (advance) mouseJustPressed = false;
        return advance;
    }
    public boolean mapKey()    { return is(KeyCode.M);      }
    public boolean closeMap()  { return is(KeyCode.ESCAPE); }
    public boolean leaveCoop() { return is(KeyCode.K);      }
    public boolean levelUp()   { return is(KeyCode.L);      }
    public boolean levelDown() { return is(KeyCode.P);      }
    public boolean zoomIn()    { return is(KeyCode.EQUALS); }
    public boolean zoomOut()   { return is(KeyCode.MINUS);  }
    public boolean shoot()     { return mouseHeld;          }
    public boolean yesKey()    { return is(KeyCode.Y) || is(KeyCode.ENTER); }
    public boolean noKey()     { return is(KeyCode.N) || is(KeyCode.ESCAPE); }
    public boolean platformerLeft() { return isHeld(KeyCode.A); }
    public boolean platformerRight() { return isHeld(KeyCode.D); }
    public boolean jumpPressed() { return isPressed(KeyCode.W); }
    public boolean jumpHeld() { return isHeld(KeyCode.W); }
    public boolean jumpReleased() { return isReleased(KeyCode.W); }
    public boolean crouchHeld() { return isHeld(KeyCode.S); }
    public boolean attackPressed() { return isPressed(KeyCode.P); }
    public boolean testDamagePressed() { return isPressed(KeyCode.H); }
    public boolean testLaserPressed() { return isPressed(KeyCode.J); }
    public boolean takeoffPressed() { return isPressed(KeyCode.I); }
    public boolean landPressed() { return isPressed(KeyCode.F); }

    // ── mouse ────────────────────────────────────────────────────────────

    public boolean isMouseHeld()                { return !chatInputActive && mouseHeld; }
    public boolean isMouseJustPressed()         { return !chatInputActive && mouseJustPressed; }
    public boolean isMouseJustReleased()        { return !chatInputActive && mouseJustReleased; }
    public boolean isSecondaryMouseJustPressed(){ return !chatInputActive && secondaryMouseJustPressed; }
    public boolean isSecondaryMouseHeld()       { return !chatInputActive && secondaryMouseHeld; }
    public boolean isSecondaryMouseJustReleased(){ return !chatInputActive && secondaryMouseJustReleased; }
    public boolean hasMouse()                   { return mouseSeen; }
    public double  getMouseX()                  { return mouseX; }
    public double  getMouseY()                  { return mouseY; }
}