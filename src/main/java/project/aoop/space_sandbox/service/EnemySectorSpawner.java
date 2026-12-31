package project.aoop.space_sandbox.service;

import project.aoop.space_sandbox.config.PhysicsConfig;
import project.aoop.space_sandbox.entity.EnemyKind;
import project.aoop.space_sandbox.entity.EnemyRole;
import project.aoop.space_sandbox.entity.EnemyShip;
import project.aoop.space_sandbox.entity.Planet;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Creates the initial enemy roster for a sector, including its delayed wave. */
final class EnemySectorSpawner {

    static final double PATROL_RATE = 0.06;
    static final double PLANET_STATION_CLEARANCE = 20.0;
    static final double VENUS_SPAWN_INTERVAL = 1.5;

    record SpawnedSector(List<EnemyShip> active, List<EnemyShip> queued) {}

    SpawnedSector spawn(EnemySector sector, Planet planet, int level,
                        DifficultySettings difficultySettings, Random random) {
        int total = sector.total();
        int index = 0;
        int firstWave = level == 1 ? 2 : Math.max(4, sector.grunts() / 3);
        List<EnemyShip> active = new ArrayList<>();
        List<EnemyShip> queued = new ArrayList<>();

        for (int i = 0; i < sector.grunts(); i++) {
            EnemyShip enemy = newShip(planet, level, difficultySettings,
                    random, EnemyKind.GRUNT, index++, total);
            EnemyRole role = roleFor(level, i);
            enemy.setRole(role);
            if (role == EnemyRole.RUSHER) enemy.scaleHealth(0.6);
            if (role == EnemyRole.SNIPER) enemy.scaleHealth(0.8);
            enemy.setLaserCapable(role == EnemyRole.SNIPER
                    || (role == EnemyRole.GUNNER
                    && (sector.laserGrunts() < 0 || i < sector.laserGrunts())));
            if (i >= firstWave) queued.add(enemy);
            else active.add(enemy);
        }
        if (sector.boss() != null) {
            EnemyShip boss = newShip(planet, level, difficultySettings,
                    random, sector.boss(), index, total);
            boss.setLaserCapable(sector.laserDps() > 0);
            active.add(boss);
        }
        return new SpawnedSector(active, queued);
    }

    private EnemyShip newShip(Planet planet, int level,
                              DifficultySettings difficultySettings, Random random,
                              EnemyKind kind, int index, int total) {
        boolean venusOpeningGrunt = level == 1 && kind == EnemyKind.GRUNT;
        double angle = venusOpeningGrunt ? index * Math.PI * 2 / Math.max(1, total)
                : random.nextDouble() * Math.PI * 2;
        double clearance = venusOpeningGrunt
                ? PhysicsConfig.VENUS_ENEMY_SURFACE_CLEARANCE_MIN
                + random.nextDouble() * (PhysicsConfig.VENUS_ENEMY_SURFACE_CLEARANCE_MAX
                - PhysicsConfig.VENUS_ENEMY_SURFACE_CLEARANCE_MIN)
                : 0.0;
        double enemyRadius = EnemyShip.BASE_RADIUS * kind.scale;
        double radius = venusOpeningGrunt ? planet.getRadius() + enemyRadius + clearance
                : planet.getRadius() + enemyRadius + PLANET_STATION_CLEARANCE;
        double x = planet.getX() + Math.cos(angle) * radius;
        double y = planet.getY() + Math.sin(angle) * radius;
        EnemyShip enemy = new EnemyShip(kind,
                x, y, random.nextDouble() * Math.PI * 2, random.nextBoolean() ? 1 : -1);
        double rate = (random.nextBoolean() ? 1 : -1) * PATROL_RATE
                * (kind.isBoss() ? 0.5 : 1.0);
        double homeX = x - planet.getX(), homeY = y - planet.getY();
        enemy.setHome(Math.atan2(homeY, homeX), Math.hypot(homeX, homeY), rate);
        enemy.setSlot(index * Math.PI * 2 / Math.max(1, total));
        enemy.setRangeBias(kind.isBoss() ? 0 : -4 + random.nextDouble() * 10);
        enemy.setLaserCooldown(2.0 + random.nextDouble() * 8.0);
        enemy.setShieldsEnabled(kind == EnemyKind.BOSS_FINAL
                && difficultySettings.areBossShieldsEnabled());
        double levelHealth = kind.isBoss() ? 1.0 : 1.0 + 0.15 * (level - 1);
        if (venusOpeningGrunt) {
            levelHealth *= PhysicsConfig.VENUS_GRUNT_HEALTH_MULTIPLIER;
        }
        enemy.scaleHealth(levelHealth * difficultySettings.getEnemyHealthMultiplier());
        return enemy;
    }

    private EnemyRole roleFor(int level, int gruntIndex) {
        if (level < 3) return EnemyRole.GUNNER;
        if (gruntIndex % 4 == 3) return EnemyRole.RUSHER;
        if (level >= 5 && gruntIndex % 5 == 2) return EnemyRole.SNIPER;
        return EnemyRole.GUNNER;
    }
}