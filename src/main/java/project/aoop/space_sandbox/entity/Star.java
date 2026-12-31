package project.aoop.space_sandbox.entity;

import org.springframework.stereotype.Component;
import project.aoop.space_sandbox.config.PhysicsConfig;

@Component
public class Star extends CelestialBody {

    public Star() {
        super("Sun", PhysicsConfig.SUN_MASS, PhysicsConfig.SUN_RADIUS);
        this.x = PhysicsConfig.SUN_X;
        this.y = PhysicsConfig.SUN_Y;
        this.gravityRadius = PhysicsConfig.SUN_GRAVITY_RADIUS;
    }
}