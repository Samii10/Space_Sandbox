package project.aoop.space_sandbox.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import project.aoop.space_sandbox.config.PhysicsConfig;
import project.aoop.space_sandbox.entity.CelestialBody;
import project.aoop.space_sandbox.entity.Ship;
import project.aoop.space_sandbox.physics.GravitySystem;

import java.util.List;

@Service
public class ShipService {

    private final Ship          ship;
    private final GravitySystem gravitySystem;
    private final ShipStats stats;
    private final BoostService boostService;
    private double driftRemaining;
    private double driftDirectionX;
    private double driftDirectionY;
    private double dashRemaining;

    @Autowired
    public ShipService(Ship ship, GravitySystem gravitySystem, ShipStats stats,
                       BoostService boostService) {
        this.ship          = ship;
        this.gravitySystem = gravitySystem;
        this.stats = stats;
        this.boostService = boostService;
    }

    public ShipService(Ship ship, GravitySystem gravitySystem, LevelService levelService) {
        PlayerProfile profile = new PlayerProfile();
        this.ship = ship;
        this.gravitySystem = gravitySystem;
        this.stats = new ShipStats(profile, levelService);
        this.boostService = new BoostService(stats);
    }

    /** The mouse decides where the ship faces: it swings toward targetAngle. */
    public void aimAt(double targetAngle, double dt) {
        if (PhysicsConfig.TURN_RATE <= 0) {                 // instant
            ship.setAngle(targetAngle);
            return;
        }
        double diff = targetAngle - ship.getAngle();
        diff = Math.atan2(Math.sin(diff), Math.cos(diff));  // the short way round
        double step = PhysicsConfig.TURN_RATE * dt;
        ship.setAngle(ship.getAngle() + Math.max(-step, Math.min(step, diff)));
    }

    public void drive(double dt, double forward, double strafe) {
        drive(dt, forward, strafe, false);
    }

    public void drive(double dt, double forward, double strafe, boolean orbitAssistEngaged) {
        boostService.update(dt, orbitAssistEngaged);
        double limit = stats.getTopSpeed();
        double boostMax = limit * stats.getBoostSpeedMultiplier();
        boolean boosting = boostService.isActive();
        double cap = boosting ? boostMax : limit;
        double before = ship.getSpeed();

        boolean wantsMove = forward != 0 || strafe != 0;
        double  a         = ship.getAngle();

        // the direction the player wants to go in
        double dx, dy;
        if (PhysicsConfig.MOVE_RELATIVE_TO_SHIP) {
            double f = forward >= 0 ? forward : forward * PhysicsConfig.REVERSE_POWER;
            double s = strafe * PhysicsConfig.STRAFE_POWER;
            // front = (cos a, sin a), the ship's right-hand side = (-sin a, cos a)
            dx = f * Math.cos(a) - s * Math.sin(a);
            dy = f * Math.sin(a) + s * Math.cos(a);
        } else {
            dx = strafe;      // W = up the screen, D = right
            dy = -forward;
        }
        double len = Math.hypot(dx, dy);
        if (len > 1.0) { dx /= len; dy /= len; }      // diagonals aren't faster

        if (boosting && !wantsMove) {
            dx = Math.cos(a);
            dy = Math.sin(a);
        }

        boolean accelerating = wantsMove || boosting;
        if (accelerating) {
            double accel = limit / PhysicsConfig.ACCEL_TIME
                    * (boosting ? PhysicsConfig.BOOST_ACCEL_MULT : 1.0);
            ship.setVx(ship.getVx() + dx * accel * dt);
            ship.setVy(ship.getVy() + dy * accel * dt);
            double ceiling = Math.max(cap, before);
            if (ship.getSpeed() > ceiling) ship.scaleSpeedTo(ceiling);
        }

        double speed = ship.getSpeed();
        if (speed > cap) {
            double bleed = (boostMax - limit) / PhysicsConfig.BOOST_BLEED_TIME;
            ship.scaleSpeedTo(Math.max(cap, speed - bleed * dt));
        } else if (!accelerating) {
            // nothing held: coast down
            ship.scaleSpeedTo(Math.max(0, speed - limit / stats.getCoastDownTime() * dt));
        }
    }

    public void brake(double dt) {
        ship.brake(dt, stats.getBrakePower());
    }

    public boolean evasiveDrift(double directionX, double directionY) {
        if (!boostService.tryEvasiveDodge()) return false;
        double length = Math.hypot(directionX, directionY);
        if (length < 1e-6) return false;
        driftDirectionX = directionX / length;
        driftDirectionY = directionY / length;
        driftRemaining = PhysicsConfig.EVASIVE_DRIFT_DURATION;
        return true;
    }

    public boolean dash(double directionX, double directionY) {
        double length = Math.hypot(directionX, directionY);
        if (length < 1e-6 || boostService.tryDash() != Reactor.Result.OK) return false;
        directionX /= length;
        directionY /= length;
        double impulse = stats.getTopSpeed() * PhysicsConfig.SPACE_DASH_IMPULSE_FRACTION;
        ship.setVx(ship.getVx() + directionX * impulse);
        ship.setVy(ship.getVy() + directionY * impulse);
        driftDirectionX = directionX;
        driftDirectionY = directionY;
        dashRemaining = PhysicsConfig.SPACE_DASH_DURATION;
        return true;
    }

    public void update(List<CelestialBody> bodies, double dt) {
        gravitySystem.applyGravity(ship, bodies, dt);
        ship.update(dt);
        if (dashRemaining > 0) {
            dashRemaining = Math.max(0, dashRemaining - dt);
            if (dashRemaining == 0) {
                double cap = stats.getTopSpeed()
                        * (boostService.isActive() ? stats.getBoostSpeedMultiplier() : 1.0);
                if (ship.getSpeed() > cap) ship.scaleSpeedTo(cap);
            }
        }
        if (driftRemaining > 0) {
            double driftTime = Math.min(dt, driftRemaining);
            ship.setX(ship.getX() + driftDirectionX * PhysicsConfig.EVASIVE_DRIFT_SPEED * driftTime);
            ship.setY(ship.getY() + driftDirectionY * PhysicsConfig.EVASIVE_DRIFT_SPEED * driftTime);
            driftRemaining = Math.max(0, driftRemaining - dt);
        }
    }

    public void resetDrift() {
        boostService.reset();
        dashRemaining = 0;
        driftRemaining = 0;
        driftDirectionX = 0;
        driftDirectionY = 0;
    }

    public boolean isDashing() { return dashRemaining > 0; }
    public boolean isOrbitAssistEngaged(List<? extends CelestialBody> bodies) {
        return gravitySystem.isOrbitAssistEngaged(ship, bodies);
    }
    public Ship getShip() { return ship; }
}