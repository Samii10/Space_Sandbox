package project.aoop.space_sandbox.platformer;

import project.aoop.space_sandbox.config.PhysicsConfig;
import project.aoop.space_sandbox.config.PhysicsConfig.PlatformerPlanetDifficulty;
import project.aoop.space_sandbox.config.PhysicsConfig.PlatformerEnemyPersonality;
import project.aoop.space_sandbox.config.PhysicsConfig.PlatformerEnemyPersonalityProfile;

import java.util.List;
import java.util.Random;

/**
 * Reusable patrol/detect/shoot/dead platformer enemy.
 */
public class PlatformerEnemy {

    public enum State { PATROL, DETECT, SHOOT, DEAD }
    private record Landing(double centerX, double surfaceY) { }

    private double x;
    private double y;
    private double previousX;
    private double previousY;
    private final double patrolLeft;
    private final double patrolRight;
    private final PlatformerPlanetDifficulty difficulty;
    private final PlatformerEnemyPersonalityProfile personalityProfile;
    private final Random random;
    private int facing = 1;
    private int health;
    private double vy;
    private double horizontalVelocity;
    private double desiredHorizontalVelocity;
    private double activationBlend = 1;
    private double shootCooldown;
    private double deathTimer;
    private double aiDecisionTimer;
    private double aiElapsed;
    private double turnPauseRemaining;
    private double recoveryRunRemaining;
    private double stuckElapsed;
    private double stuckCheckX;
    private double stuckCheckY;
    private double lastSeenX;
    private double lastSeenY;
    private double lastSeenTimer;
    private double jumpCooldown;
    private double jumpTargetX;
    private double jumpTargetY;
    private final PlatformerEnemyAnimation animation =
            new PlatformerEnemyAnimation();
    private double reactionTimer;
    private double dodgeDecisionTimer;
    private double strafeTimer;
    private double shotTargetX;
    private double shotTargetY;
    private int spriteFacing = 1;
    private int strafeDirection = 1;
    private int retreatTieDirection = 1;
    private State state = State.PATROL;
    private boolean boss;
    private boolean active = true;
    private boolean grounded;
    private boolean patrolMovementIntent;
    private boolean patrolTurnLatched;
    private boolean jumpingToTarget;
    private boolean jumpingToHigherPlatform;
    private boolean hasSpottedPlayer;
    private double debugGroundProbeX;
    private boolean debugGroundCheckHit;
    private double debugWallStartX;
    private double debugWallEndX;
    private double debugWallY;
    private boolean debugWallCheckHit;
    private double debugGapStartX;
    private double debugGapEndX;
    private double debugGapY;
    private boolean debugGapDetected;
    private boolean debugGapLandingFound;

    public PlatformerEnemy(double x, double y,
                           double patrolLeft, double patrolRight) {
        this(x, y, patrolLeft, patrolRight,
                new PlatformerPlanetDifficulty(
                        "Default",
                        PhysicsConfig.PLATFORMER_ENEMY_MAX_HEALTH,
                        PhysicsConfig.PLATFORMER_ENEMY_DAMAGE,
                        PhysicsConfig.PLATFORMER_ENEMY_SHOOT_COOLDOWN,
                        PhysicsConfig.PLATFORMER_ENEMY_DETECTION_RANGE
                                / PhysicsConfig.PLATFORMER_ENEMY_DETECTION_RANGE_UNIT_SCALE),
                defaultPersonality(), defaultSeed(x, y));
    }

    public PlatformerEnemy(double x, double y,
                           double patrolLeft, double patrolRight,
                           PlatformerPlanetDifficulty difficulty) {
        this(x, y, patrolLeft, patrolRight, difficulty,
                defaultPersonality(), defaultSeed(x, y));
    }

    public PlatformerEnemy(double x, double y,
                           double patrolLeft, double patrolRight,
                           PlatformerPlanetDifficulty difficulty,
                           PlatformerEnemyPersonalityProfile personalityProfile,
                           long randomSeed) {
        this.x = x;
        this.y = y;
        previousX = x;
        previousY = y;
        this.patrolLeft = patrolLeft;
        this.patrolRight = patrolRight;
        this.difficulty = difficulty;
        this.personalityProfile = personalityProfile;
        random = new Random(randomSeed);
        health = difficulty.enemyHealth();
        stuckCheckX = x;
        stuckCheckY = y;
        dodgeDecisionTimer = randomBetween(
                PhysicsConfig.PLATFORMER_ENEMY_DODGE_INTERVAL_MIN,
                PhysicsConfig.PLATFORMER_ENEMY_DODGE_INTERVAL_MAX);
        strafeDirection = random.nextBoolean() ? 1 : -1;
        retreatTieDirection = random.nextBoolean() ? 1 : -1;
        aiDecisionTimer = random.nextDouble()
                * PhysicsConfig.PLATFORMER_ENEMY_AI_INTERVAL_SECONDS;
    }

    private static PlatformerEnemyPersonalityProfile defaultPersonality() {
        return PhysicsConfig.PLATFORMER_ENEMY_PERSONALITIES.get(
                PlatformerEnemyPersonality.AGGRESSIVE);
    }

    private static long defaultSeed(double x, double y) {
        return Double.doubleToLongBits(x) * 31
                + Double.doubleToLongBits(y);
    }

    public void update(double dt, PlatformerPlayer player,
                       List<PlatformerTile> tiles,
                       java.util.function.Consumer<PlatformerEnemy> shootAction) {
        update(dt, player, tiles, shootAction, List.of());
    }

    public void update(double dt, PlatformerPlayer player,
                       List<PlatformerTile> tiles,
                       java.util.function.Consumer<PlatformerEnemy> shootAction,
                       List<PlatformerEnemy> otherEnemies) {
        updateInternal(dt, player, tiles, shootAction, otherEnemies, false);
    }

    public void updateScheduled(double dt, PlatformerPlayer player,
                                List<PlatformerTile> tiles,
                                java.util.function.Consumer<PlatformerEnemy> shootAction,
                                List<PlatformerEnemy> otherEnemies) {
        updateInternal(dt, player, tiles, shootAction, otherEnemies, true);
    }

    private void updateInternal(
            double dt,
            PlatformerPlayer player,
            List<PlatformerTile> tiles,
            java.util.function.Consumer<PlatformerEnemy> shootAction,
            List<PlatformerEnemy> otherEnemies,
            boolean scheduleDecisions) {
        if (!active) return;
        if (state == State.DEAD) {
            deathTimer = Math.max(0, deathTimer - dt);
            return;
        }

        boolean wasGrounded = grounded;
        previousX = x;
        previousY = y;
        if (scheduleDecisions) {
            aiElapsed += dt;
            aiDecisionTimer -= dt;
            if (aiDecisionTimer <= 0) {
                double decisionDt = aiElapsed;
                aiElapsed = 0;
                do {
                    aiDecisionTimer += PhysicsConfig.PLATFORMER_ENEMY_AI_INTERVAL_SECONDS;
                } while (aiDecisionTimer <= 0);
                updateDecision(
                        decisionDt, player, tiles);
            }
        } else {
            updateDecision(dt, player, tiles);
        }

        activationBlend = Math.min(1,
                activationBlend + dt
                        / PhysicsConfig.PLATFORMER_ENEMY_ACTIVATION_RAMP_SECONDS);
        if (state != State.DEAD) {
            integrateHorizontal(dt, tiles);
            moveVertically(dt, tiles);
            applySeparation(otherEnemies, dt, tiles);
            animation.update(dt, horizontalVelocity, vy, grounded,
                    !wasGrounded && grounded,
                    () -> shootAction.accept(this));
            if (!animation.isShotPending()
                    && Math.abs(horizontalVelocity) > 0.5) {
                spriteFacing = (int) Math.signum(horizontalVelocity);
            }
        }
    }

    private void updateDecision(
            double dt,
            PlatformerPlayer player,
            List<PlatformerTile> tiles) {
        if (!active || state == State.DEAD) return;

        desiredHorizontalVelocity = 0;
        patrolMovementIntent = false;
        shootCooldown = Math.max(0, shootCooldown - dt);
        jumpCooldown = Math.max(0, jumpCooldown - dt);
        dodgeDecisionTimer = Math.max(0, dodgeDecisionTimer - dt);
        strafeTimer = Math.max(0, strafeTimer - dt);
        double playerCenterX = player.getX() + player.getWidth() / 2;
        double playerCenterY = player.getY() + player.getHeight() / 2;
        double enemyCenterX = x + getWidth() / 2;
        double enemyCenterY = y + getHeight() / 2;
        double dx = playerCenterX - enemyCenterX;
        double dy = playerCenterY - enemyCenterY;
        boolean inRange = Math.hypot(dx, dy) <= getDetectionRangeWorld();
        boolean canSee = inRange && hasLineOfSight(
                enemyCenterX, enemyCenterY,
                playerCenterX, playerCenterY, tiles);

        if (canSee) {
            if (!hasSpottedPlayer) {
                hasSpottedPlayer = true;
                reactionTimer = randomBetween(
                        PhysicsConfig.PLATFORMER_ENEMY_REACTION_DELAY_MIN,
                        PhysicsConfig.PLATFORMER_ENEMY_REACTION_DELAY_MAX);
            } else {
                reactionTimer = Math.max(0, reactionTimer - dt);
            }
            facing = dx >= 0 ? 1 : -1;
            lastSeenX = playerCenterX;
            lastSeenY = playerCenterY;
            lastSeenTimer = PhysicsConfig.PLATFORMER_ENEMY_MEMORY_SECONDS;
            turnPauseRemaining = 0;
            recoveryRunRemaining = 0;
            resetStuckCheck();
            double distance = Math.hypot(dx, dy);
            boolean inShootingRange = distance
                    <= PhysicsConfig.PLATFORMER_ENEMY_SHOOTING_RANGE;
            boolean fire = inShootingRange && reactionTimer <= 0
                    && shootCooldown <= 0;

            if (jumpingToTarget) {
                state = State.DETECT;
                moveChasingToward(jumpTargetX,
                        PhysicsConfig.PLATFORMER_ENEMY_RUN_SPEED);
            } else if (distance
                    < personalityProfile.preferredMinimumRange()) {
                state = State.DETECT;
                int awayDirection = dx > 0 ? -1 : dx < 0
                        ? 1 : retreatTieDirection;
                requestMovement(
                        awayDirection,
                        PhysicsConfig.PLATFORMER_ENEMY_RUN_SPEED
                                * personalityProfile.retreatSpeedMultiplier());
                strafeTimer = 0;
            } else if (distance
                    > personalityProfile.preferredMaximumRange()) {
                state = State.DETECT;
                tryStartChaseJump(playerCenterX, playerCenterY, tiles);
                moveChasingToward(
                        jumpingToTarget ? jumpTargetX : playerCenterX,
                        PhysicsConfig.PLATFORMER_ENEMY_RUN_SPEED
                                * personalityProfile.approachSpeedMultiplier());
            } else {
                state = State.DETECT;
                if (inShootingRange && reactionTimer <= 0) {
                    updateShootingDodge();
                }
            }

            if (fire) {
                state = State.SHOOT;
                prepareShotAim(playerCenterX, playerCenterY);
                spriteFacing = facing;
                animation.requestShot();
                shootCooldown = randomizedShootingCooldown();
            }
            updateDebugChecks(tiles);
            return;
        }

        lastSeenTimer = Math.max(0, lastSeenTimer - dt);
        if (lastSeenTimer > 0) {
            reactionTimer = Math.max(0, reactionTimer - dt);
            state = State.DETECT;
            turnPauseRemaining = 0;
            recoveryRunRemaining = 0;
            if (jumpingToTarget) {
                moveChasingToward(jumpTargetX,
                        PhysicsConfig.PLATFORMER_ENEMY_RUN_SPEED);
            } else {
                if (Math.abs(lastSeenX - enemyCenterX) > 1) {
                    facing = lastSeenX > enemyCenterX ? 1 : -1;
                }
                tryStartChaseJump(lastSeenX, lastSeenY, tiles);
                moveChasingToward(
                        jumpingToTarget ? jumpTargetX : lastSeenX,
                        PhysicsConfig.PLATFORMER_ENEMY_RUN_SPEED
                                * personalityProfile.approachSpeedMultiplier());
            }
            updateDebugChecks(tiles);
            return;
        }

        hasSpottedPlayer = false;
        reactionTimer = 0;
        state = State.PATROL;
        patrolMovementIntent = true;
        double speed = getPatrolSpeed(dt, tiles);
        desiredHorizontalVelocity = speed;
        updateStuckDetector(dt, speed != 0);
        updateDebugChecks(tiles);
    }

    private void moveChasingToward(double targetX, double speed) {
        if (jumpingToTarget) targetX = jumpTargetX;
        double targetDelta = targetX - (x + getWidth() / 2);
        if (Math.abs(targetDelta) <= 1) return;
        if (jumpingToHigherPlatform
                && y + getHeight() >= jumpTargetY) {
            return;
        }

        facing = targetDelta > 0 ? 1 : -1;
        requestMovement(facing, speed);
    }

    private void requestMovement(int direction, double speed) {
        desiredHorizontalVelocity = Math.signum(direction) * speed;
    }

    private void integrateHorizontal(double dt, List<PlatformerTile> tiles) {
        int direction = Math.abs(horizontalVelocity) > 0.01
                ? (int) Math.signum(horizontalVelocity)
                : (int) Math.signum(desiredHorizontalVelocity);
        if (direction != 0) {
            double stoppingDistance = horizontalVelocity * horizontalVelocity
                    / (2 * PhysicsConfig.PLATFORMER_ENEMY_HORIZONTAL_DECELERATION);
            double turnLookAhead = patrolMovementIntent
                    ? Math.max(
                            PhysicsConfig.PLATFORMER_ENEMY_TURN_HYSTERESIS,
                            stoppingDistance)
                    : Math.max(
                            PhysicsConfig.PLATFORMER_ENEMY_WALL_CHECK_DISTANCE,
                            stoppingDistance);
            double boundaryDistance = direction > 0
                    ? patrolRight - getWidth() - x
                    : x - patrolLeft;
            boolean patrolBoundary =
                    patrolMovementIntent
                            && boundaryDistance <= turnLookAhead;
            double wallLookAhead = patrolMovementIntent
                    ? turnLookAhead
                    : Math.max(
                            PhysicsConfig.PLATFORMER_ENEMY_WALL_CHECK_DISTANCE,
                            stoppingDistance);
            boolean wallAhead = hasWallAhead(direction,
                    wallLookAhead, tiles);
            double groundLookAhead = patrolMovementIntent
                    ? turnLookAhead : stoppingDistance;
            boolean ledgeAhead = !jumpingToTarget
                    && !hasGroundAhead(direction, groundLookAhead, tiles);
            if (patrolBoundary || wallAhead || ledgeAhead) {
                desiredHorizontalVelocity = 0;
                if (patrolMovementIntent) beginTurn();
            }
        }

        double targetVelocity =
                desiredHorizontalVelocity * activationBlend;
        boolean reversing = horizontalVelocity * targetVelocity < 0;
        boolean decelerating = targetVelocity == 0
                || reversing
                || Math.abs(targetVelocity) < Math.abs(horizontalVelocity);
        double acceleration = decelerating
                ? PhysicsConfig.PLATFORMER_ENEMY_HORIZONTAL_DECELERATION
                : PhysicsConfig.PLATFORMER_ENEMY_HORIZONTAL_ACCELERATION;
        double velocityStep = acceleration * dt;
        double velocityDifference = targetVelocity - horizontalVelocity;
        if (Math.abs(velocityDifference) <= velocityStep) {
            horizontalVelocity = targetVelocity;
        } else {
            horizontalVelocity += Math.signum(velocityDifference)
                    * velocityStep;
        }

        double remaining = Math.abs(horizontalVelocity * dt);
        if (remaining <= 0.001) return;
        direction = (int) Math.signum(horizontalVelocity);
        while (remaining > 0.001) {
            if (hasWallAhead(direction, 0.001, tiles)
                    || (!jumpingToTarget
                    && !hasGroundAhead(direction, 0, tiles))) {
                horizontalVelocity = 0;
                desiredHorizontalVelocity = 0;
                if (patrolMovementIntent) beginTurn();
                return;
            }

            double step = Math.min(1, remaining);
            if (patrolMovementIntent) {
                double available = direction > 0
                        ? patrolRight - getWidth() - x
                        : x - patrolLeft;
                if (available <= 0.001) {
                    horizontalVelocity = 0;
                    desiredHorizontalVelocity = 0;
                    beginTurn();
                    return;
                }
                step = Math.min(step, available);
            }

            double nextX = x + direction * step;
            boolean blocked = false;
            for (PlatformerTile tile : tiles) {
                if (nextX < tile.x() + tile.width()
                        && nextX + getWidth() > tile.x()
                        && y < tile.y() + tile.height()
                        && y + getHeight() > tile.y()) {
                    blocked = true;
                    break;
                }
            }
            if (blocked) {
                horizontalVelocity = 0;
                desiredHorizontalVelocity = 0;
                if (patrolMovementIntent) beginTurn();
                return;
            }

            x = nextX;
            remaining -= step;
            if (patrolMovementIntent
                    && (x <= patrolLeft + 0.001
                    || x + getWidth() >= patrolRight - 0.001)) {
                horizontalVelocity = 0;
                desiredHorizontalVelocity = 0;
                beginTurn();
                return;
            }
        }
    }

    private void updateShootingDodge() {
        if (strafeTimer > 0) {
            requestMovement(
                    strafeDirection,
                    PhysicsConfig.PLATFORMER_ENEMY_DODGE_STRAFE_SPEED);
            return;
        }
        if (dodgeDecisionTimer > 0) return;

        dodgeDecisionTimer = randomBetween(
                PhysicsConfig.PLATFORMER_ENEMY_DODGE_INTERVAL_MIN,
                PhysicsConfig.PLATFORMER_ENEMY_DODGE_INTERVAL_MAX);
        double choice = random.nextDouble();
        if (choice < personalityProfile.strafeChance()) {
            strafeDirection = random.nextBoolean() ? 1 : -1;
            strafeTimer = randomBetween(
                    PhysicsConfig.PLATFORMER_ENEMY_DODGE_DURATION_MIN,
                    PhysicsConfig.PLATFORMER_ENEMY_DODGE_DURATION_MAX);
            requestMovement(
                    strafeDirection,
                    PhysicsConfig.PLATFORMER_ENEMY_DODGE_STRAFE_SPEED);
        } else if (choice < personalityProfile.strafeChance()
                + personalityProfile.jumpDodgeChance()
                && grounded && jumpCooldown <= 0) {
            startJump(new Landing(x + getWidth() / 2, y + getHeight()),
                    false);
        }
    }

    private void moveSafelyInDirection(int direction, double distance,
                                       List<PlatformerTile> tiles) {
        if (direction == 0 || distance <= 0 || jumpingToTarget) return;
        int originalFacing = facing;
        facing = direction;
        try {
            double remaining = distance;
            while (remaining > 0.001) {
                if (hasWallAhead(tiles) || !hasGroundAhead(tiles)) return;
                double step = Math.min(1, remaining);
                double nextX = x + direction * step;
                boolean blocked = false;
                for (PlatformerTile tile : tiles) {
                    if (nextX < tile.x() + tile.width()
                            && nextX + getWidth() > tile.x()
                            && y < tile.y() + tile.height()
                            && y + getHeight() > tile.y()) {
                        blocked = true;
                        break;
                    }
                }
                if (blocked) return;
                x = nextX;
                remaining -= step;
            }
        } finally {
            facing = originalFacing;
        }
    }

    private void applySeparation(List<PlatformerEnemy> others, double dt,
                                 List<PlatformerTile> tiles) {
        if (jumpingToTarget || !grounded || others.isEmpty()) return;
        double centerX = x + getWidth() / 2;
        double centerY = y + getHeight() / 2;
        double push = 0;
        for (PlatformerEnemy other : others) {
            if (other == this || !other.active || !other.isAlive()) continue;
            double otherCenterY = other.y + other.getHeight() / 2;
            if (Math.abs(centerY - otherCenterY) > getHeight() * 0.6) {
                continue;
            }
            double dx = centerX - (other.x + other.getWidth() / 2);
            if (Math.abs(dx)
                    >= PhysicsConfig.PLATFORMER_ENEMY_SEPARATION_DISTANCE) {
                continue;
            }
            int direction = Math.abs(dx) < 0.001
                    ? retreatTieDirection : dx > 0 ? 1 : -1;
            push += direction
                    * (PhysicsConfig.PLATFORMER_ENEMY_SEPARATION_DISTANCE
                    - Math.abs(dx)) * 0.5;
        }
        if (Math.abs(push) < 0.001) return;
        double maxMovement =
                PhysicsConfig.PLATFORMER_ENEMY_SEPARATION_SPEED * dt;
        double movement = Math.copySign(
                Math.min(Math.abs(push), maxMovement), push);
        moveSafelyInDirection(movement > 0 ? 1 : -1,
                Math.abs(movement), tiles);
    }

    private void prepareShotAim(double targetX, double targetY) {
        double jitter = personalityProfile.aimJitter();
        shotTargetX = targetX + randomBetween(-jitter, jitter);
        shotTargetY = targetY + randomBetween(-jitter, jitter);
    }

    private double randomizedShootingCooldown() {
        double variation = personalityProfile.cooldownVariation();
        double scale = 1 + randomBetween(-variation, variation);
        return difficulty.shootingCooldownSeconds() * scale;
    }

    private double randomBetween(double minimum, double maximum) {
        return minimum + random.nextDouble() * (maximum - minimum);
    }

    private void tryStartChaseJump(double targetX, double targetY,
                                   List<PlatformerTile> tiles) {
        if (!grounded || jumpCooldown > 0) return;

        if (targetY < y + getHeight() / 2) {
            Landing higherLanding = findHigherLanding(targetX, tiles);
            if (higherLanding != null) {
                startJump(higherLanding, true);
                return;
            }
        }

        PlatformerTile obstacle = findJumpObstacleAhead(tiles);
        if (obstacle != null) {
            Landing obstacleLanding =
                    findLandingBeyondObstacle(obstacle, tiles);
            if (obstacleLanding != null) {
                startJump(obstacleLanding, false);
                return;
            }
        }

        if (!hasGroundAhead(tiles)) {
            Landing gapLanding = findGapLanding(tiles);
            if (gapLanding != null) startJump(gapLanding, false);
        }
    }

    private void startJump(Landing landing, boolean higherPlatform) {
        jumpTargetX = landing.centerX();
        jumpTargetY = landing.surfaceY();
        vy = -PhysicsConfig.PLATFORMER_ENEMY_JUMP_FORCE;
        grounded = false;
        jumpingToTarget = true;
        jumpingToHigherPlatform = higherPlatform;
        jumpCooldown =
                PhysicsConfig.PLATFORMER_ENEMY_JUMP_COOLDOWN_SECONDS;
    }

    private Landing findHigherLanding(double targetX,
                                      List<PlatformerTile> tiles) {
        double centerX = x + getWidth() / 2;
        double feetY = y + getHeight();
        Landing best = null;
        double bestDistance = Double.POSITIVE_INFINITY;
        for (PlatformerTile tile : tiles) {
            if (!isStandable(tile) || tile.width() < getWidth()) continue;
            double height = feetY - tile.y();
            if (height <= 0
                    || height > PhysicsConfig.PLATFORMER_ENEMY_MAX_JUMP_HEIGHT
                    || centerX + getWidth() / 2 > tile.x()
                    && centerX - getWidth() / 2 < tile.x() + tile.width()) {
                continue;
            }
            double minCenterX = tile.x() + getWidth() / 2;
            double maxCenterX = tile.x() + tile.width() - getWidth() / 2;
            double landingX = Math.max(
                    minCenterX, Math.min(targetX, maxCenterX));
            double distance = Math.abs(landingX - centerX);
            if (distance > PhysicsConfig.PLATFORMER_ENEMY_MAX_JUMP_DISTANCE) {
                landingX = centerX < minCenterX
                        ? minCenterX : centerX > maxCenterX ? maxCenterX
                                : landingX;
                distance = Math.abs(landingX - centerX);
            }
            if (distance > PhysicsConfig.PLATFORMER_ENEMY_MAX_JUMP_DISTANCE
                    || distance >= bestDistance) {
                continue;
            }
            best = new Landing(landingX, tile.y());
            bestDistance = distance;
        }
        return best;
    }

    private PlatformerTile findJumpObstacleAhead(List<PlatformerTile> tiles) {
        double edgeX = facing > 0 ? x + getWidth() : x;
        double feetY = y + getHeight();
        PlatformerTile nearest = null;
        double nearestGap = Double.POSITIVE_INFINITY;
        for (PlatformerTile tile : tiles) {
            if (tile.y() >= feetY || tile.y() + tile.height() <= y) continue;
            double clearance = feetY - tile.y();
            if (clearance <= 0
                    || clearance
                    > PhysicsConfig.PLATFORMER_ENEMY_MAX_JUMP_HEIGHT) {
                continue;
            }

            double gap = facing > 0
                    ? tile.x() - edgeX
                    : edgeX - (tile.x() + tile.width());
            if (gap < -0.001
                    || gap > PhysicsConfig.PLATFORMER_ENEMY_JUMP_OBSTACLE_CHECK_DISTANCE
                    || gap >= nearestGap) {
                continue;
            }
            nearest = tile;
            nearestGap = gap;
        }
        return nearest;
    }

    private Landing findLandingBeyondObstacle(
            PlatformerTile obstacle, List<PlatformerTile> tiles) {
        double landingX = facing > 0
                ? obstacle.x() + obstacle.width() + getWidth() / 2 + 1
                : obstacle.x() - getWidth() / 2 - 1;
        double centerX = x + getWidth() / 2;
        if (Math.abs(landingX - centerX)
                > PhysicsConfig.PLATFORMER_ENEMY_MAX_JUMP_DISTANCE) {
            return null;
        }
        return findLandingSurface(landingX, tiles);
    }

    private Landing findGapLanding(List<PlatformerTile> tiles) {
        PlatformerTile support = findCurrentSupport(tiles);
        if (support == null) return null;

        double supportEdge = facing > 0
                ? support.x() + support.width() : support.x();
        double centerX = x + getWidth() / 2;
        Landing best = null;
        double smallestGap = Double.POSITIVE_INFINITY;
        for (PlatformerTile tile : tiles) {
            if (tile == support || !isStandable(tile)
                    || tile.width() < getWidth()) {
                continue;
            }

            double landingNearEdge = facing > 0
                    ? tile.x() : tile.x() + tile.width();
            double gap = facing > 0
                    ? landingNearEdge - supportEdge
                    : supportEdge - landingNearEdge;
            if (gap <= 0
                    || gap > PhysicsConfig.PLATFORMER_ENEMY_MAX_JUMP_DISTANCE
                    || gap >= smallestGap) {
                continue;
            }

            double landingCenter = facing > 0
                    ? tile.x() + getWidth() / 2
                    : tile.x() + tile.width() - getWidth() / 2;
            if (Math.abs(landingCenter - centerX)
                    > PhysicsConfig.PLATFORMER_ENEMY_MAX_JUMP_DISTANCE) {
                continue;
            }
            double heightDelta = tile.y() - (y + getHeight());
            if (heightDelta
                        < -PhysicsConfig.PLATFORMER_ENEMY_MAX_JUMP_HEIGHT
                    || heightDelta
                        > PhysicsConfig.PLATFORMER_ENEMY_GROUND_CHECK_DEPTH) {
                continue;
            }
            best = new Landing(landingCenter, tile.y());
            smallestGap = gap;
        }
        return best;
    }

    private Landing findLandingSurface(double centerX,
                                       List<PlatformerTile> tiles) {
        double feetY = y + getHeight();
        PlatformerTile best = null;
        double bestDelta = Double.POSITIVE_INFINITY;
        for (PlatformerTile tile : tiles) {
            if (!isStandable(tile)
                    || centerX - getWidth() / 2 < tile.x()
                    || centerX + getWidth() / 2 > tile.x() + tile.width()) {
                continue;
            }
            double delta = tile.y() - feetY;
            if (delta < -PhysicsConfig.PLATFORMER_ENEMY_MAX_JUMP_HEIGHT
                    || delta
                        > PhysicsConfig.PLATFORMER_ENEMY_GROUND_CHECK_DEPTH
                    || Math.abs(delta) >= bestDelta) {
                continue;
            }
            best = tile;
            bestDelta = Math.abs(delta);
        }
        return best == null ? null : new Landing(centerX, best.y());
    }

    private PlatformerTile findCurrentSupport(List<PlatformerTile> tiles) {
        double centerX = x + getWidth() / 2;
        double feetY = y + getHeight();
        PlatformerTile best = null;
        double bestDelta = Double.POSITIVE_INFINITY;
        for (PlatformerTile tile : tiles) {
            if (!isStandable(tile)
                    || centerX < tile.x()
                    || centerX > tile.x() + tile.width()) {
                continue;
            }
            double delta = Math.abs(tile.y() - feetY);
            if (delta > PhysicsConfig.PLATFORMER_ENEMY_GROUND_CHECK_DEPTH
                    || delta >= bestDelta) {
                continue;
            }
            best = tile;
            bestDelta = delta;
        }
        return best;
    }

    private void updateDebugChecks(List<PlatformerTile> tiles) {
        double feetY = y + getHeight();
        debugGroundProbeX = facing > 0
                ? x + getWidth() + PhysicsConfig.PLATFORMER_ENEMY_GROUND_CHECK_OFFSET
                : x - PhysicsConfig.PLATFORMER_ENEMY_GROUND_CHECK_OFFSET;
        debugGroundCheckHit = hasGroundAhead(tiles);

        debugWallStartX = facing > 0 ? x + getWidth() : x;
        debugWallEndX = debugWallStartX
                + facing
                * PhysicsConfig.PLATFORMER_ENEMY_JUMP_OBSTACLE_CHECK_DISTANCE;
        debugWallY = y + getHeight() / 2;
        debugWallCheckHit = hasWallAhead(tiles)
                || findJumpObstacleAhead(tiles) != null;

        debugGapStartX = facing > 0 ? x + getWidth() : x;
        debugGapEndX = debugGapStartX
                + facing * PhysicsConfig.PLATFORMER_ENEMY_MAX_JUMP_DISTANCE;
        debugGapY = feetY;
        debugGapDetected = !debugGroundCheckHit;
        debugGapLandingFound = findGapLanding(tiles) != null;
    }

    public boolean snapToGround(List<PlatformerTile> tiles) {
        double centerX = x + getWidth() / 2;
        double feetY = y + getHeight();
        PlatformerTile nearest = null;
        for (PlatformerTile tile : tiles) {
            if (!isStandable(tile)
                    || centerX < tile.x()
                    || centerX > tile.x() + tile.width()
                    || tile.y() < feetY - 0.001) {
                continue;
            }
            if (nearest == null || tile.y() < nearest.y()) nearest = tile;
        }
        if (nearest == null) return false;

        y = nearest.y() - getHeight();
        vy = 0;
        grounded = true;
        previousX = x;
        previousY = y;
        resetStuckCheck();
        return true;
    }

    public boolean canMoveSafelyInDirection(
            int direction, List<PlatformerTile> tiles) {
        if (direction == 0) return false;
        int previousFacing = facing;
        facing = direction > 0 ? 1 : -1;
        try {
            double maximumX = patrolRight - getWidth();
            double availableDistance = facing > 0
                    ? maximumX - x : x - patrolLeft;
            if (availableDistance <= 0.001
                    || hasWallAhead(tiles)
                    || !hasGroundAhead(tiles)) {
                return false;
            }

            double step = Math.min(2, availableDistance);
            double testX = x + facing * step;
            for (PlatformerTile tile : tiles) {
                boolean overlaps = testX < tile.x() + tile.width()
                        && testX + getWidth() > tile.x()
                        && y < tile.y() + tile.height()
                        && y + getHeight() > tile.y();
                if (overlaps) return false;
            }
            return true;
        } finally {
            facing = previousFacing;
        }
    }

    public void faceDirection(int direction) {
        if (direction != 0) {
            facing = direction > 0 ? 1 : -1;
            spriteFacing = facing;
        }
    }

    public void setActive(boolean active) {
        if (this.active == active) return;
        this.active = active;
        horizontalVelocity = 0;
        desiredHorizontalVelocity = 0;
        aiElapsed = 0;
        if (active) {
            activationBlend = 0;
        } else {
            activationBlend = 1;
        }
        previousX = x;
        previousY = y;
    }

    public double getInterpolatedX(double alpha) {
        double weight = Math.max(0, Math.min(1, alpha));
        return previousX + (x - previousX) * weight;
    }

    public double getInterpolatedY(double alpha) {
        double weight = Math.max(0, Math.min(1, alpha));
        return previousY + (y - previousY) * weight;
    }

    private double getPatrolSpeed(double dt, List<PlatformerTile> tiles) {
        if (turnPauseRemaining > 0) {
            turnPauseRemaining = Math.max(0, turnPauseRemaining - dt);
            if (turnPauseRemaining == 0) facing *= -1;
            return 0;
        }

        if (patrolTurnLatched) {
            if (hasWallAhead(tiles) || !hasGroundAhead(tiles)) return 0;
            patrolTurnLatched = false;
        }

        if (patrolRight - patrolLeft
                    < PhysicsConfig.PLATFORMER_ENEMY_MIN_PATROL_SPAN) {
            return 0;
        }
        if (hasWallAhead(tiles) || !hasGroundAhead(tiles)) {
            beginTurn();
            return 0;
        }

        if (recoveryRunRemaining > 0) {
            recoveryRunRemaining = Math.max(0, recoveryRunRemaining - dt);
            return facing * PhysicsConfig.PLATFORMER_ENEMY_RUN_SPEED;
        }
        return facing * PhysicsConfig.PLATFORMER_ENEMY_PATROL_SPEED;
    }

    private boolean hasWallAhead(List<PlatformerTile> tiles) {
        return hasWallAhead(facing,
                PhysicsConfig.PLATFORMER_ENEMY_WALL_CHECK_DISTANCE, tiles);
    }

    private boolean hasWallAhead(int direction, double detectionDistance,
                                 List<PlatformerTile> tiles) {
        double edgeX = direction > 0 ? x + getWidth() : x;
        double top = y + 1;
        double bottom = y + getHeight() - 1;
        for (PlatformerTile tile : tiles) {
            if (tile.y() >= bottom || tile.y() + tile.height() <= top) continue;
            if (direction > 0) {
                double gap = tile.x() - edgeX;
                if (gap >= -0.001 && gap <= detectionDistance) return true;
            } else {
                double gap = edgeX - (tile.x() + tile.width());
                if (gap >= -0.001 && gap <= detectionDistance) return true;
            }
        }
        return false;
    }

    private boolean hasGroundAhead(List<PlatformerTile> tiles) {
        return hasGroundAhead(facing, 0, tiles);
    }

    private boolean hasGroundAhead(int direction, double extraDistance,
                                   List<PlatformerTile> tiles) {
        double feetY = y + getHeight();
        double probeX = direction > 0
                ? x + getWidth()
                        + PhysicsConfig.PLATFORMER_ENEMY_GROUND_CHECK_OFFSET
                        + extraDistance
                : x - PhysicsConfig.PLATFORMER_ENEMY_GROUND_CHECK_OFFSET
                        - extraDistance;
        double maxStepUp = PhysicsConfig.PLATFORMER_MAX_STEP_UP;
        double maxDrop = PhysicsConfig.PLATFORMER_ENEMY_GROUND_CHECK_DEPTH;
        for (PlatformerTile tile : tiles) {
            if (!isStandable(tile)
                    || probeX < tile.x()
                    || probeX > tile.x() + tile.width()) {
                continue;
            }
            double surfaceDelta = tile.y() - feetY;
            if (surfaceDelta >= -maxStepUp && surfaceDelta <= maxDrop) {
                return true;
            }
        }
        return false;
    }

    private boolean isStandable(PlatformerTile tile) {
        return tile.kind() == PlatformerTile.Kind.GROUND
                || tile.kind() == PlatformerTile.Kind.PLATFORM;
    }

    private void beginTurn() {
        if (patrolTurnLatched) return;
        patrolTurnLatched = true;
        turnPauseRemaining =
                PhysicsConfig.PLATFORMER_ENEMY_TURN_PAUSE_SECONDS;
        resetStuckCheck();
    }

    private void moveVertically(double dt, List<PlatformerTile> tiles) {
        double gravity = vy < 0
                ? PhysicsConfig.PLATFORMER_RISING_GRAVITY
                : PhysicsConfig.PLATFORMER_FALLING_GRAVITY;
        vy = Math.max(-PhysicsConfig.PLATFORMER_JUMP_SPEED,
                Math.min(PhysicsConfig.PLATFORMER_MAX_FALL_SPEED,
                        vy + gravity * dt));
        y += vy * dt;
        grounded = false;
        for (PlatformerTile tile : tiles) {
            if (!overlaps(tile)) continue;
            if (vy > 0) {
                y = tile.y() - getHeight();
                vy = 0;
                grounded = true;
                jumpingToTarget = false;
                jumpingToHigherPlatform = false;
            } else if (vy < 0) {
                y = tile.y() + tile.height();
                vy = 0;
            }
        }
    }

    private boolean overlaps(PlatformerTile tile) {
        return x < tile.x() + tile.width()
                && x + getWidth() > tile.x()
                && y < tile.y() + tile.height()
                && y + getHeight() > tile.y();
    }

    private void updateStuckDetector(double dt, boolean tryingToMove) {
        if (!tryingToMove) {
            resetStuckCheck();
            return;
        }
        stuckElapsed += dt;
        if (stuckElapsed < PhysicsConfig.PLATFORMER_ENEMY_STUCK_SECONDS) return;

        double progress = Math.hypot(x - stuckCheckX, y - stuckCheckY);
        if (progress < PhysicsConfig.PLATFORMER_ENEMY_STUCK_MIN_PROGRESS) {
            facing *= -1;
            recoveryRunRemaining =
                    PhysicsConfig.PLATFORMER_ENEMY_STUCK_RECOVERY_SECONDS;
            turnPauseRemaining = 0;
        }
        resetStuckCheck();
    }

    private void resetStuckCheck() {
        stuckCheckX = x;
        stuckCheckY = y;
        stuckElapsed = 0;
    }

    private boolean hasLineOfSight(double startX, double startY,
                                   double endX, double endY,
                                   List<PlatformerTile> tiles) {
        double dx = endX - startX;
        double dy = endY - startY;
        double length = Math.hypot(dx, dy);
        if (length < 1e-6) return true;
        int steps = (int) Math.ceil(length / 12.0);
        for (int i = 1; i < steps; i++) {
            double t = (double) i / steps;
            double px = startX + dx * t;
            double py = startY + dy * t;
            for (PlatformerTile tile : tiles) {
                if (px >= tile.x() && px <= tile.x() + tile.width()
                        && py >= tile.y() && py <= tile.y() + tile.height()) {
                    return false;
                }
            }
        }
        return true;
    }

    public void takeDamage(int amount) {
        if (state == State.DEAD || amount <= 0) return;
        health = Math.max(0, health - amount);
        if (health == 0) {
            state = State.DEAD;
            deathTimer = PhysicsConfig.PLATFORMER_ENEMY_DEATH_EFFECT_SECONDS;
            animation.die();
        } else {
            animation.hit();
        }
    }

    public boolean isAlive() { return state != State.DEAD; }
    public boolean hasFinishedDeathEffect() {
        return state == State.DEAD && deathTimer <= 0;
    }
    public double getX() { return x; }
    public double getY() { return y; }
    public double getVy() { return vy; }
    public double getHorizontalVelocity() { return horizontalVelocity; }
    public boolean isActive() { return active; }
    public double getWidth() { return PhysicsConfig.PLATFORMER_ENEMY_WIDTH; }
    public double getHeight() { return PhysicsConfig.PLATFORMER_ENEMY_HEIGHT; }
    public int getFacing() { return facing; }
    public int getSpriteFacing() { return spriteFacing; }
    public double getMuzzleX() {
        return x + getWidth() / 2
                + spriteFacing * PhysicsConfig.PLATFORMER_ENEMY_MUZZLE_OFFSET_X;
    }
    public double getMuzzleY() {
        return y + PhysicsConfig.PLATFORMER_ENEMY_MUZZLE_OFFSET_Y
                - animation.getShootRecoil();
    }
    public int getHealth() { return health; }
    public boolean isBoss() { return boss; }
    public void setBoss(boolean boss) { this.boss = boss; }
    public int getMaxHealth() { return difficulty.enemyHealth(); }
    public int getLaserDamage() { return difficulty.laserDamage(); }
    public PlatformerEnemyPersonality getPersonality() {
        return personalityProfile.personality();
    }
    public double getShotTargetX() { return shotTargetX; }
    public double getShotTargetY() { return shotTargetY; }
    public double getDetectionRangeWorld() {
        return difficulty.detectionRange()
                * PhysicsConfig.PLATFORMER_ENEMY_DETECTION_RANGE_UNIT_SCALE;
    }
    public State getState() { return state; }
    public PlatformerEnemyAnimation getAnimation() { return animation; }
    public double getDebugGroundProbeX() { return debugGroundProbeX; }
    public boolean isDebugGroundCheckHit() { return debugGroundCheckHit; }
    public double getDebugWallStartX() { return debugWallStartX; }
    public double getDebugWallEndX() { return debugWallEndX; }
    public double getDebugWallY() { return debugWallY; }
    public boolean isDebugWallCheckHit() { return debugWallCheckHit; }
    public double getDebugGapStartX() { return debugGapStartX; }
    public double getDebugGapEndX() { return debugGapEndX; }
    public double getDebugGapY() { return debugGapY; }
    public boolean isDebugGapDetected() { return debugGapDetected; }
    public boolean isDebugGapLandingFound() {
        return debugGapLandingFound;
    }
    public double getDeathProgress() {
        if (state != State.DEAD) return 1;
        double duration =
                PhysicsConfig.PLATFORMER_ENEMY_DEATH_EFFECT_SECONDS;
        return Math.max(0, Math.min(1, 1 - deathTimer / duration));
    }
}
