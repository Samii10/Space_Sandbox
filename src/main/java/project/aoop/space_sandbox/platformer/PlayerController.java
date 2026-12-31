package project.aoop.space_sandbox.platformer;

import project.aoop.space_sandbox.config.PhysicsConfig;

import java.util.List;

/** Fixed-step player movement and collision logic, independent of rendering and Spring. */
public final class PlayerController {

    public interface Events {
        default void jumped(PlatformerPlayer player) {}
        default void landed(PlatformerPlayer player, double impactSpeed) {}
        default void dashStarted(PlatformerPlayer player) {}
        default void headBonk(PlatformerPlayer player) {}
        default void fellIntoPit(PlatformerPlayer player) {}
        default void footstep(PlatformerPlayer player) {}
    }

    public record Controls(boolean left, boolean right, boolean jumpHeld,
                           boolean crouchHeld, boolean dashHeld) { }

    private static final Events NO_EVENTS = new Events() {};

    private boolean jumpHeldPrev;
    private boolean dashHeldPrev;
    private boolean wasDashing;
    private double vyBeforeMove;
    private double bottomBeforeMove;
    private double landImpact;

    public void reset() {
        reset(false, false);
    }

    public void reset(boolean jumpHeld, boolean dashHeld) {
        jumpHeldPrev = jumpHeld;
        dashHeldPrev = dashHeld;
        wasDashing = false;
        vyBeforeMove = 0;
        bottomBeforeMove = 0;
        landImpact = 0;
    }

    public double getVyBeforeMove() { return vyBeforeMove; }
    public double getBottomBeforeMove() { return bottomBeforeMove; }

    public void step(double dt, PlatformerPlayer player, Controls controls,
                     List<PlatformerTile> tiles, double levelWidth, double levelHeight,
                     Events events) {
        if (events == null) events = NO_EVENTS;
        if (player.isDead()) {
            jumpHeldPrev = controls.jumpHeld();
            dashHeldPrev = controls.dashHeld();
            wasDashing = false;
            return;
        }

        player.beginStep();
        double walkBefore = player.getWalkTimer();
        player.updateTimers(dt);
        boolean stunned = player.isStunned();
        boolean wasGrounded = player.isGrounded();

        double walkAfter = player.getWalkTimer();
        if (wasGrounded && walkAfter > 0
                && Math.floor(walkAfter / Math.PI) > Math.floor(walkBefore / Math.PI)) {
            events.footstep(player);
        }

        boolean jumpEdge = controls.jumpHeld() && !jumpHeldPrev;
        boolean dashEdge = controls.dashHeld() && !dashHeldPrev;
        jumpHeldPrev = controls.jumpHeld();
        dashHeldPrev = controls.dashHeld();

        if (jumpEdge && !stunned) {
            player.setJumpBufferTimer(PhysicsConfig.PLATFORMER_JUMP_BUFFER);
        }
        if (wasGrounded) {
            player.setCoyoteTimer(PhysicsConfig.PLATFORMER_COYOTE_TIME);
            player.resetAirDash();
        }

        double direction = stunned ? 0 : (controls.right() ? 1 : 0) - (controls.left() ? 1 : 0);
        if (direction != 0) player.setFacing((int) Math.signum(direction));

        if (dashEdge && !stunned && player.canDash()) {
            int dashDirection = direction != 0 ? (int) Math.signum(direction) : player.getFacing();
            player.startDash(dashDirection);
            events.dashStarted(player);
        }

        boolean dashing = player.isDashing();
        if (wasDashing && !dashing) {
            double cap = PhysicsConfig.PLATFORMER_MAX_SPEED;
            player.setVx(Math.max(-cap, Math.min(cap, player.getVx())));
        }
        wasDashing = dashing;

        boolean crouchInput = controls.crouchHeld() && wasGrounded && !dashing && !stunned;
        if (crouchInput) player.setCrouching(true);
        else if (player.isCrouching() && hasHeadroom(player, tiles)) player.setCrouching(false);

        if (dashing) {
            player.setVx(player.getDashDir() * PhysicsConfig.PLATFORMER_DASH_SPEED);
            player.setVy(0);
            player.setJetpacking(false);
        } else {
            if (!stunned) accelerate(dt, player, direction, wasGrounded);

            if (!stunned && player.getJumpBufferTimer() > 0 && player.getCoyoteTimer() > 0) {
                player.setVy(-PhysicsConfig.PLATFORMER_JUMP_SPEED);
                player.setGrounded(false);
                player.setCoyoteTimer(0);
                player.setJumpBufferTimer(0);
                player.setJumping(true);
                events.jumped(player);
            }

            if (player.isJumping() && !controls.jumpHeld() && player.getVy() < 0) {
                player.setVy(player.getVy() * PhysicsConfig.PLATFORMER_CUT_JUMP_MULTIPLIER);
                player.setJumping(false);
            }

            boolean jetpacking = player.isJumping() && controls.jumpHeld()
                    && !player.isGrounded() && player.getVy() < 0;
            player.setJetpacking(jetpacking);

            double gravity = player.getVy() < 0
                    ? PhysicsConfig.PLATFORMER_RISING_GRAVITY
                    : PhysicsConfig.PLATFORMER_FALLING_GRAVITY;
            if (!wasGrounded && controls.jumpHeld()
                    && Math.abs(player.getVy()) < PhysicsConfig.PLATFORMER_APEX_VELOCITY) {
                gravity *= PhysicsConfig.PLATFORMER_APEX_GRAVITY_MULT;
            }
            double thrust = jetpacking ? -PhysicsConfig.PLATFORMER_JETPACK_THRUST : 0;
            player.setVy(Math.max(-PhysicsConfig.PLATFORMER_JETPACK_MAX_RISE_SPEED,
                    Math.min(PhysicsConfig.PLATFORMER_MAX_FALL_SPEED,
                            player.getVy() + (gravity + thrust) * dt)));
        }

        vyBeforeMove = player.getVy();
        bottomBeforeMove = player.getY() + player.getHeight();
        landImpact = 0;
        player.setGrounded(false);
        moveX(dt, player, tiles, levelWidth);
        moveY(dt, player, tiles, events);
        if (dashing && Math.abs(player.getVx()) < 1) player.endDash();

        if (player.isGrounded() && !wasGrounded && landImpact > 0) {
            events.landed(player, landImpact);
        }
        if (player.getY() > levelHeight + PhysicsConfig.PLATFORMER_PIT_RESET_MARGIN) {
            events.fellIntoPit(player);
        }
    }

    private void accelerate(double dt, PlatformerPlayer player, double direction,
                            boolean grounded) {
        double maxSpeed = player.isCrouching()
                ? PhysicsConfig.PLATFORMER_CROUCH_MAX_SPEED
                : PhysicsConfig.PLATFORMER_MAX_SPEED;
        double control = grounded ? 1 : PhysicsConfig.PLATFORMER_AIR_CONTROL;
        double targetVx = direction * maxSpeed;
        double difference = targetVx - player.getVx();
        double acceleration = direction == 0
                ? PhysicsConfig.PLATFORMER_DECEL
                : PhysicsConfig.PLATFORMER_ACCEL * control;
        double step = acceleration * dt;
        if (Math.abs(difference) <= step) player.setVx(targetVx);
        else player.setVx(player.getVx() + Math.signum(difference) * step);
    }

    private void moveX(double dt, PlatformerPlayer player, List<PlatformerTile> tiles,
                       double levelWidth) {
        player.moveX(player.getVx() * dt);
        for (PlatformerTile tile : tiles) {
            if (!overlaps(player, tile)) continue;
            if (player.getVx() > 0) player.setX(tile.x() - player.getWidth());
            else if (player.getVx() < 0) player.setX(tile.x() + tile.width());
            player.setVx(0);
        }
        player.setX(Math.max(0, Math.min(levelWidth - player.getWidth(), player.getX())));
    }

    private void moveY(double dt, PlatformerPlayer player, List<PlatformerTile> tiles,
                       Events events) {
        player.moveY(player.getVy() * dt);
        for (PlatformerTile tile : tiles) {
            if (!overlaps(player, tile)) continue;
            if (player.getVy() > 0) {
                landImpact = Math.max(landImpact, player.getVy());
                player.setY(tile.y() - player.getHeight());
                player.setVy(0);
                player.setGrounded(true);
                player.setJumping(false);
            } else if (player.getVy() < 0) {
                double nudge = cornerNudge(player, tile, tiles);
                if (nudge != 0) {
                    player.setX(player.getX() + nudge);
                    continue;
                }
                player.setY(tile.y() + tile.height());
                player.setVy(0);
                player.setJumping(false);
                events.headBonk(player);
            }
        }
    }

    private double cornerNudge(PlatformerPlayer player, PlatformerTile tile,
                               List<PlatformerTile> tiles) {
        double correction = PhysicsConfig.PLATFORMER_CORNER_CORRECTION;
        double right = tile.x() + tile.width() - player.getX();
        double left = player.getX() + player.getWidth() - tile.x();
        double nudge = right <= correction && right <= left ? right + 0.01
                : left <= correction ? -(left + 0.01) : 0;
        if (nudge == 0) return 0;
        return blocked(player.getX() + nudge, player.getY(),
                player.getWidth(), player.getHeight(), tiles) ? 0 : nudge;
    }

    private static boolean blocked(double x, double y, double width, double height,
                                   List<PlatformerTile> tiles) {
        for (PlatformerTile tile : tiles) {
            if (x < tile.x() + tile.width() && x + width > tile.x()
                    && y < tile.y() + tile.height() && y + height > tile.y()) return true;
        }
        return false;
    }

    private static boolean overlaps(PlatformerPlayer player, PlatformerTile tile) {
        return player.getX() < tile.x() + tile.width()
                && player.getX() + player.getWidth() > tile.x()
                && player.getY() < tile.y() + tile.height()
                && player.getY() + player.getHeight() > tile.y();
    }

    private static boolean hasHeadroom(PlatformerPlayer player, List<PlatformerTile> tiles) {
        double standingHeight = PhysicsConfig.PLATFORMER_PLAYER_HEIGHT;
        double standingTop = player.getY() - (standingHeight - player.getHeight());
        return !blocked(player.getX(), standingTop, player.getWidth(), standingHeight, tiles);
    }
}