package project.aoop.space_sandbox.platformer;

import project.aoop.space_sandbox.config.PhysicsConfig;

/**
 * Mutable platformer player state, including position, velocity, facing, and timers.
 */
public class PlatformerPlayer {

    private double x;
    private double y;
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

    // Animation state
    private double walkTimer;

    public PlatformerPlayer(double x, double y) {
        this.x = x;
        this.y = y;
    }

    public void updateTimers(double dt) {
        if (coyoteTimer > 0) coyoteTimer = Math.max(0, coyoteTimer - dt);
        if (jumpBufferTimer > 0) jumpBufferTimer = Math.max(0, jumpBufferTimer - dt);
        if (projectileCooldown > 0) projectileCooldown = Math.max(0, projectileCooldown - dt);
        if (invincibilityTimer > 0) {
            invincibilityTimer = Math.max(0, invincibilityTimer - dt);
            flashTimer += dt;
            if (flashTimer >= PhysicsConfig.PLATFORMER_PLAYER_FLASH_INTERVAL) {
                flashTimer -= PhysicsConfig.PLATFORMER_PLAYER_FLASH_INTERVAL;
                flashVisible = !flashVisible;
            }
        } else {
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

    public void takeDamage(int amount) {
        if (amount <= 0 || invincibilityTimer > 0) return;

        health = Math.max(0, health - amount);
        if (health == 0) {
            respawnAtStart();
            invincibilityTimer = PhysicsConfig.PLATFORMER_PLAYER_INVINCIBILITY_SECONDS;
            flashTimer = 0;
            flashVisible = false;
            return;
        }

        invincibilityTimer = PhysicsConfig.PLATFORMER_PLAYER_INVINCIBILITY_SECONDS;
        flashTimer = 0;
        flashVisible = false;
    }

    /** Test-friendly damage entry point used by platformer combat code. */
    public void TakeDamage(int amount) {
        takeDamage(amount);
    }

    public void respawnAtStart() {
        int currentHealth = health;
        reset(PhysicsConfig.PLATFORMER_START_X,
                PhysicsConfig.PLATFORMER_START_Y);
        health = currentHealth;
    }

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
    }
}
