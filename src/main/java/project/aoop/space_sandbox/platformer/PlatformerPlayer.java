package project.aoop.space_sandbox.platformer;

import project.aoop.space_sandbox.config.PhysicsConfig;

/**
 * Mutable platformer player state, including position, velocity, facing, and timers.
 */
public class PlatformerPlayer {

    private double x;
    private double y;
    private double prevX;
    private double prevY;
    private double vx;
    private double vy;
    private final double width = PhysicsConfig.PLATFORMER_PLAYER_WIDTH;
    private final double height = PhysicsConfig.PLATFORMER_PLAYER_HEIGHT;
    private final double crouchHeight = PhysicsConfig.PLATFORMER_CROUCH_HEIGHT;
    private int facing = 1;
    private boolean grounded;
    private double coyoteTimer;
    private double jumpBufferTimer;
    private double projectileCooldown;
    private boolean jumping;
    private int health = PhysicsConfig.PLATFORMER_PLAYER_MAX_HEALTH;
    private double invincibilityTimer;
    private double flashTimer;
    private boolean flashVisible = true;
    private boolean crouching;
    private boolean jetpacking;
    private boolean dead;
    private double dashTimer;
    private double dashCooldown;
    private int dashDir = 1;
    private boolean airDashUsed;
    private double stunTimer;

    // Animation state
    private double walkTimer;

    public PlatformerPlayer(double x, double y) {
        this.x = x;
        this.y = y;
        prevX = x;
        prevY = y;
    }

    public void beginStep() {
        prevX = x;
        prevY = y;
    }

    public double getInterpolatedX(double alpha) {
        return prevX + (x - prevX) * clamp01(alpha);
    }

    public double getInterpolatedY(double alpha) {
        return prevY + (y - prevY) * clamp01(alpha);
    }

    private static double clamp01(double value) {
        return Math.max(0, Math.min(1, value));
    }

    public void updateTimers(double dt) {
        if (coyoteTimer > 0) coyoteTimer = Math.max(0, coyoteTimer - dt);
        if (jumpBufferTimer > 0) jumpBufferTimer = Math.max(0, jumpBufferTimer - dt);
        if (projectileCooldown > 0) projectileCooldown = Math.max(0, projectileCooldown - dt);
        if (stunTimer > 0) stunTimer = Math.max(0, stunTimer - dt);
        if (dashTimer > 0) dashTimer = Math.max(0, dashTimer - dt);
        if (dashCooldown > 0) dashCooldown = Math.max(0, dashCooldown - dt);
        if (invincibilityTimer > 0) {
            invincibilityTimer = Math.max(0, invincibilityTimer - dt);
            flashTimer += dt;
            if (flashTimer >= PhysicsConfig.PLATFORMER_PLAYER_FLASH_INTERVAL) {
                flashTimer -= PhysicsConfig.PLATFORMER_PLAYER_FLASH_INTERVAL;
                flashVisible = !flashVisible;
            }
        } else if (!dead) {
            flashTimer = 0;
            flashVisible = true;
        }

        // Advance walk cycle proportional to horizontal speed while grounded.
        if (grounded && Math.abs(vx) > 5.0) {
            walkTimer += dt * (Math.abs(vx) / 140.0) * 10.0;
        } else {
            walkTimer = 0;
        }
    }

    public boolean takeDamage(int amount) {
        if (amount <= 0 || dead || invincibilityTimer > 0 || dashTimer > 0) return false;
        health = Math.max(0, health - amount);
        flashTimer = 0;
        flashVisible = false;
        if (health == 0) {
            dead = true;
            vx = 0;
            dashTimer = 0;
            jetpacking = false;
        } else {
            invincibilityTimer = PhysicsConfig.PLATFORMER_PLAYER_INVINCIBILITY_SECONDS;
        }
        return true;
    }

    /** Test-friendly damage entry point used by platformer combat code. */
    public boolean TakeDamage(int amount) {
        return takeDamage(amount);
    }

    public boolean takeNonLethalDamage(int amount) {
        if (amount <= 0 || dead) return false;
        health = Math.max(1, health - amount);
        invincibilityTimer = PhysicsConfig.PLATFORMER_PLAYER_INVINCIBILITY_SECONDS;
        flashTimer = 0;
        flashVisible = false;
        return true;
    }

    public void applyKnockback(double sourceX) {
        double centerX = x + width / 2;
        int away = centerX < sourceX ? -1 : 1;
        vx = away * PhysicsConfig.PLATFORMER_HURT_KNOCKBACK_X;
        vy = -PhysicsConfig.PLATFORMER_HURT_KNOCKBACK_Y;
        stunTimer = PhysicsConfig.PLATFORMER_HURT_STUN;
        grounded = false;
        jumping = false;
        jetpacking = false;
        coyoteTimer = 0;
        jumpBufferTimer = 0;
    }

    public void teleport(double newX, double newY) {
        x = newX;
        y = newY;
        prevX = newX;
        prevY = newY;
        vx = 0;
        vy = 0;
        grounded = false;
        jumping = false;
        jetpacking = false;
        dashTimer = 0;
        stunTimer = 0;
    }

    public void reviveAt(double newX, double newY, double invincibleSeconds) {
        reset(newX, newY);
        invincibilityTimer = Math.max(0, invincibleSeconds);
        flashTimer = 0;
        flashVisible = true;
    }

    public boolean canDash() {
        return !dead && !crouching && stunTimer <= 0 && dashTimer <= 0
                && dashCooldown <= 0 && (grounded || !airDashUsed);
    }

    public void startDash(int direction) {
        dashDir = direction >= 0 ? 1 : -1;
        facing = dashDir;
        dashTimer = PhysicsConfig.PLATFORMER_DASH_TIME;
        dashCooldown = PhysicsConfig.PLATFORMER_DASH_COOLDOWN;
        if (!grounded) airDashUsed = true;
    }

    public void endDash() { dashTimer = 0; }
    public void resetAirDash() { airDashUsed = false; }
    public boolean isDashing() { return dashTimer > 0; }
    public int getDashDir() { return dashDir; }

    public void moveX(double amount) {
        x += amount;
    }

    public void moveY(double amount) {
        y += amount;
    }

    public double getX() { return x; }
    public double getY() { return y; }
    public double getVx() { return vx; }
    public double getVy() { return vy; }
    public double getWidth() { return width; }
    public double getHeight() { return crouching() ? crouchHeight : height; }
    public int getFacing() { return facing; }
    public boolean isGrounded() { return grounded; }
    public double getCoyoteTimer() { return coyoteTimer; }
    public double getJumpBufferTimer() { return jumpBufferTimer; }
    public double getProjectileCooldown() { return projectileCooldown; }
    public boolean isJumping() { return jumping; }
    public int getHealth() { return health; }
    public int getMaxHealth() { return PhysicsConfig.PLATFORMER_PLAYER_MAX_HEALTH; }
    public double getHealthFraction() {
        return (double) health / PhysicsConfig.PLATFORMER_PLAYER_MAX_HEALTH;
    }
    public int heal(int amount) {
        if (amount <= 0) return 0;
        int previous = health;
        health = Math.min(PhysicsConfig.PLATFORMER_PLAYER_MAX_HEALTH, health + amount);
        return health - previous;
    }
    public boolean isInvincible() { return invincibilityTimer > 0; }
    public boolean isFlashVisible() { return flashVisible; }
    public double getWalkTimer() { return walkTimer; }
    public boolean isJetpacking() { return jetpacking; }
    public boolean isDead() { return dead; }
    public boolean isStunned() { return stunTimer > 0; }

    public void setX(double x) { this.x = x; }
    public void setY(double y) { this.y = y; }
    public void setVx(double vx) { this.vx = vx; }
    public void setVy(double vy) { this.vy = vy; }
    public void setFacing(int facing) { if (facing != 0) this.facing = facing; }
    public void setGrounded(boolean grounded) {
        this.grounded = grounded;
        if (grounded) coyoteTimer = PhysicsConfig.PLATFORMER_COYOTE_TIME;
    }
    public void setCoyoteTimer(double timer) { coyoteTimer = timer; }
    public void setJumpBufferTimer(double timer) { jumpBufferTimer = timer; }
    public void setProjectileCooldown(double timer) { projectileCooldown = timer; }
    public void setJumping(boolean jumping) { this.jumping = jumping; }
    public void setJetpacking(boolean jetpacking) { this.jetpacking = jetpacking; }

    public boolean isCrouching() { return crouching; }
    public void setCrouching(boolean crouching) {
        if (this.crouching == crouching) return;
        double feetY = y + getHeight();
        this.crouching = crouching;
        y = feetY - getHeight();
    }
    private boolean crouching() { return crouching; }

    public void reset(double x, double y) {
        this.x = x;
        this.y = y;
        prevX = x;
        prevY = y;
        vx = 0;
        vy = 0;
        facing = 1;
        grounded = false;
        coyoteTimer = 0;
        jumpBufferTimer = 0;
        projectileCooldown = 0;
        jumping = false;
        crouching = false;
        health = PhysicsConfig.PLATFORMER_PLAYER_MAX_HEALTH;
        invincibilityTimer = 0;
        flashTimer = 0;
        flashVisible = true;
        walkTimer = 0;
        jetpacking = false;
        dead = false;
        dashTimer = 0;
        dashCooldown = 0;
        dashDir = 1;
        airDashUsed = false;
        stunTimer = 0;
    }
}
