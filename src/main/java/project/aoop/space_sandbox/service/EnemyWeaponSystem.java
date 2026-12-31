package project.aoop.space_sandbox.service;

import project.aoop.space_sandbox.config.PhysicsConfig;
import project.aoop.space_sandbox.entity.Bullet;
import project.aoop.space_sandbox.entity.EnemyKind;
import project.aoop.space_sandbox.entity.EnemyShip;

import java.util.Random;

/** Plasma firing and its aim/cooldown tuning for enemy ships. */
final class EnemyWeaponSystem {
    private static final double BULLET_SPEED_FACTOR = 1.6;

    private final CombatService combat;
    private final LevelService levels;
    private final Random random;

    EnemyWeaponSystem(CombatService combat, LevelService levels, Random random) {
        this.combat = combat;
        this.levels = levels;
        this.random = random;
    }

    double bulletSpeed(EnemyKind kind) {
        double baseSpeed = Math.max(20.0,
                levels.getEnemySpeedReference() * BULLET_SPEED_FACTOR);
        return baseSpeed * (kind == EnemyKind.BOSS_FINAL ? 0.7 : 1.0);
    }

    double reactionFor(EnemyShip enemy, EnemySector sector) {
        return switch (enemy.getKind()) {
            case GRUNT -> 2.2 - 1.4 * sector.accuracy() + random.nextDouble() * 0.4;
            case BOSS_LOW -> 1.1;
            case BOSS_MID -> 1.0;
            case BOSS_FINAL -> enemy.getPhase() >= 3 ? 0.6 : 0.9;
        };
    }

    void firePlasma(EnemyShip enemy, double accuracy, EnemySector sector, int level) {
        EnemyKind kind = enemy.getKind();
        int shots = shotsPerVolley(kind);
        double spread = 0.005 + 0.04 * (1.0 - accuracy);
        double baseAngle = enemy.getAngle() + (random.nextDouble() - 0.5) * 2 * spread;
        double[] muzzle = enemy.toWorld(EnemyShip.MUZZLE_X, EnemyShip.MUZZLE_Y);
        double speed = bulletSpeed(kind);
        double lifetime = kind.reach / speed;

        for (int i = 0; i < shots; i++) {
            double angle = baseAngle + (i - (shots - 1) / 2.0) * 0.12;
            double vx = Math.cos(angle) * speed + enemy.getVx();
            double vy = Math.sin(angle) * speed + enemy.getVy();
            int damage = kind.bulletDamage;
            if (level == 1 && kind == EnemyKind.GRUNT) {
                damage = (int) Math.round(
                        damage * PhysicsConfig.VENUS_GRUNT_DAMAGE_MULTIPLIER);
            }
            combat.getBullets().add(Bullet.enemyPlasma(
                    muzzle[0], muzzle[1], vx, vy, angle, lifetime).withDamage(damage));
        }

        double cooldown = cooldownFor(enemy, sector);
        if (kind == EnemyKind.GRUNT && level > 1) {
            if (enemy.getBurstLeft() <= 0) enemy.setBurstLeft(3);
            enemy.setBurstLeft(enemy.getBurstLeft() - 1);
            if (enemy.getBurstLeft() > 0) cooldown = 0.2;
        }
        if (kind == EnemyKind.BOSS_FINAL) {
            if (enemy.getBurstLeft() <= 0) enemy.setBurstLeft(6 + enemy.getPhase());
            enemy.setBurstLeft(enemy.getBurstLeft() - 1);
            if (enemy.getBurstLeft() == 0) cooldown = 1.6 - 0.2 * enemy.getPhase();
        }
        enemy.setFireCooldown(cooldown);
        enemy.setOpenerReady(false);
        enemy.flashMuzzle();
    }

    private static int shotsPerVolley(EnemyKind kind) {
        return switch (kind) {
            case GRUNT -> 1;
            case BOSS_LOW -> 3;
            case BOSS_MID -> 5;
            case BOSS_FINAL -> 1;
        };
    }

    private double cooldownFor(EnemyShip enemy, EnemySector sector) {
        return switch (enemy.getKind()) {
            case GRUNT -> 1.6 - 0.6 * sector.accuracy() + random.nextDouble() * 0.3;
            case BOSS_LOW -> 1.3;
            case BOSS_MID -> 1.0;
            case BOSS_FINAL -> enemy.getPhase() == 1 ? 0.22
                    : (enemy.getPhase() == 2 ? 0.16 : 0.12);
        };
    }
}