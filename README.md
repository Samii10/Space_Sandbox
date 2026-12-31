# Space Sandbox

A 2D top-down space exploration game built with Java, Spring Boot, and JavaFX. Pilot a ship through the solar system, land on planets, collect resources, and upgrade your ship to reach the next destination.

---

## Tech Stack

| Layer | Technology |
|---|---|
| Language | Java 21 |
| Framework | Spring Boot 4.1.1 — dependency injection only, no web server |
| UI / Rendering | JavaFX 21 — Canvas + AnimationTimer |
| Build | Gradle (Groovy) |

---

## Controls

| Key / Input | Action |
|---|---|
| W / ↑ | Thrust in space; W jumps on planetary surfaces |
| A / ← | Strafe left in space; A moves left on planetary surfaces |
| D / → | Strafe right in space; D moves right on planetary surfaces |
| S / ↓ | Reverse in space; S crouches on planetary surfaces |
| Shift | Boost while held |
| Space | Brake in space |
| Mouse movement | Aim the ship |
| Left Click (hold/release) | Fire; charge the laser and release to shoot |
| Right Click (hold) | Lock on and launch rockets |
| Q | Switch primary weapon (pulse ↔ laser) |
| V | Evasive drift |
| E | Dash |
| M | Open / close the solar system map |
| Scroll Wheel | Zoom in / out |
| Click Minimap / Planet on Map | Open the map / track a planet |
| F | Land at a nearby unlocked planet gate |
| I | Take off after the surface relay is destroyed |
| P (surface) | Attack the surface relay |
| Enter | Open / send co-op chat |
| Escape | Pause gameplay; close the open map |
| K (co-op) | Leave the co-op session |
| L / P (debug, space) | Increase / decrease campaign level |
| F3 (debug) | Grant debug resources |
| H / J (surface tests) | Test damage / test the surface laser |


## Planet Order & Level System

```
Level 1 → Venus           (opening encounter)
Level 2 → Mercury         (safe)
Level 3 → Mars            (enemies)
Level 4 → Jupiter         (Warden boss; defeat it to unlock its laser)
Level 5 → Saturn          (enemies)
Level 6 → Uranus          (enemies)
Level 7 → Neptune         (enemies)
Level 8 → Earth           (final boss)
```

### Surface Missions

Each planetary surface has a relay that must be destroyed before takeoff is enabled. Use **P** to attack it after clearing that surface's hostiles; **I** starts takeoff, which advances campaign level and refuels the ship. Every planet spawns 100 surface enemies. Planet gates stay available after their outer enemies are cleared. Platform resource collection is not implemented yet.

After Jupiter's outer enemies and surface relay are cleared, Jupiter and Saturn align on the same side of the asteroid belt. Fly through the marked Jupiter slingshot point to travel 70% of the way to Saturn.

### Gravity Rules Per Level

| Planet Status | Gravity | Zone Color |
|---|---|---|
| Current level | Orbit assist — ship naturally circles | Blue |
| Mastered (below level) | None — fly past freely | White (faint) |
| Locked (above level) | Strong unavoidable pull — crashes ship | Red (pulsing) |
| Sun | Raw gravity always — escapable with thrust | Orange |

---

## Speed & Thrust Per Level

| Level | Speed Limit | Thrust | Brake |
|---|---|---|---|
| 1 — Venus | 15.0 u/s | 0.08 | 0.17 |
| 2 — Mercury | 20.0 u/s | 0.17 | 0.33 |
| 3 — Mars | 25.0 u/s | 0.30 | 0.60 |
| 4 — Jupiter | 50.0 u/s | 0.50 | 1.00 |
| 5 — Saturn | 60.0 u/s | 0.83 | 1.67 |
| 6 — Uranus | 70.0 u/s | 1.33 | 2.67 |
| 7 — Neptune | 90.0 u/s | 2.00 | 4.00 |
| 8 — Earth | 100.0 u/s | 3.00 | 6.00 |

---

## Weapons

### Bullets
- Hold left click to fire continuously
- Both identical cannons fire together on every shot
- Twin cannons fire continuously from the energy system with no reload
- Speed scales with ship level and inherits ship velocity
- Fire rate increases each level

### Laser (unlocked by defeating the Warden at Level 4 — Jupiter)
- Switch to laser mode with right click
- The front laser emitter appears when the unlocked laser mode is selected
- Hold left click to charge (0% → 100% over 10 seconds)
- Release to fire — minimum 10% charge required
- Charge level determines size, speed, and lifetime
- Full charge: white pulsing ring appears around ship — "READY"

## Ship Upgrades & Inventory
- The pause menu provides Player → Ship and Player → Inventory.
- Defeating enemies awards upgrade points: Grunt 1, Warden 5, Dreadnought 10, and Annihilator 20.
- Defeated space enemies drop health (+10 normal, +50 boss); platform enemies also drop health. Hull and shield regenerate only when no enemy is within 100u.
- Boost and evasive movement consume a finite fuel reserve. Fuel does not regenerate automatically; destroying a surface relay refills it. Engine upgrades include fuel capacity and efficiency.
- Upgrade Engine for speed, acceleration, and fuel, Defense for shield capacity and safe-area repair, or Weapons for damage and fire rate.
- Each track has five tiers; the cost to buy the next tier equals its tier number.

### Difficulty
- Open Options from the title menu, or press Escape during a run to open Settings.
- Hard is the original balance; Medium reduces enemy health and incoming damage to 75%, while Easy reduces both to 50% and disables the Annihilator's segmented shields.
- Settings freeze the run and Escape resumes it. The selected difficulty is local to each co-op player.

### Combat presentation
- A custom crosshair replaces the operating-system pointer during play.
- Hold Shift with W/A/S/D to drift in screen directions (diagonals are supported). Drift is available anywhere, does not require an enemy threat, and does not increase the ship's speed limit.
- The final Annihilator fight begins when you enter Earth's arena. A visible boundary keeps the player and enemy ships inside until the boss is defeated; the trip to Earth remains unrestricted.
- Warden is player-sized, Dreadnought is 1.5× player size, and Annihilator is 2× player size.
- The camera transitions smoothly and locks at 0.5x when enemies are within 100 world units or the ship enters the asteroid belt; free-roam zoom remains adjustable.
- Clear edge arrows show the type and distance of every living off-screen enemy, even beyond 100 units. The Annihilator has three tracking shield sectors, each rendered as ten pieces; its rear is unshielded.
- The Annihilator fires a rapid, accurate single-shot machine-gun stream; it no longer uses a radial scatter burst. It disappears while its phase escorts remain, then returns with a telegraphed, dodgeable rocket salvo.

---

## Files By Feature

### Ship
| File | Role |
|---|---|
| `entity/Ship.java` | Stores x, y, vx, vy, angle, health. Methods: thrust, rotate, brake, update |
| `service/ShipService.java` | Coordinates input → ship. Applies speed cap per level |
| `input/InputHandler.java` | Tracks held keys and mouse state (W A D Space, clicks) |
| `render/ShipRenderer.java` | Draws ship.png at screen center, scales with zoom, shows charge ring |
| `camera/GameCamera.java` | Converts world coordinates → screen pixels. Smooth follow + zoom |

### Gravity
| File | Role |
|---|---|
| `physics/GravitySystem.java` | Applies orbit assist (planets) or raw pull (Sun) |
| `entity/CelestialBody.java` | Holds gravityRadius field — zone where gravity activates |
| `service/LevelService.java` | Decides which planets have active gravity per level |
| `config/PhysicsConfig.java` | G constant, ORBIT_ASSIST_RATE, RADIAL_DAMPEN_RATE, LOCKED_GRAVITY_MULT |

### Planets
| File | Role |
|---|---|
| `entity/CelestialBody.java` | Abstract base: name, x, y, mass, radius, gravityRadius |
| `entity/Planet.java` | Adds orbital data: semiMajorAxis, semiMinorAxis, period, orbitalAngle |
| `entity/Star.java` | The Sun — fixed at world (0, 0), always has gravity |
| `entity/Earth.java` | @Component so Moon can inject it as a dependency |
| `entity/Moon.java` | Orbits Earth (not Sun) — position = Earth + offset each frame |
| `physics/OrbitalMechanics.java` | Moves each planet along its ellipse every frame |
| `config/GameConfig.java` | Creates each planet as a Spring @Bean |
| `config/PhysicsConfig.java` | All planet constants: mass, radius, orbit size, gravity zone, start angle |
| `render/ProceduralPlanetRenderer.java` | Draws all planets with code — no image files needed |

### Shooting
| File | Role |
|---|---|
| `entity/Bullet.java` | Position, velocity, lifetime, charge level, laser flag |
| `service/CombatService.java` | Fires bullets, builds laser charge, moves projectiles, toggles weapon mode |
| `render/BulletRenderer.java` | Red rectangles for bullets, long red beam for laser (scales with charge) |
| `input/InputHandler.java` | Left click = fire/charge, right click = launch rockets, Q = switch weapon |

### Rendering
| File | Role |
|---|---|
| `render/GameRenderer.java` | Master renderer — calls all sub-renderers in correct order |
| `render/StarfieldRenderer.java` | 3-layer parallax procedural stars (infinite, hash-based, wrapping) |
| `render/PlanetRenderer.java` | Faint orbit rings for each planet |
| `render/ShipRenderer.java` | Ship image at screen center + charge ring overlay |
| `render/MinimapRenderer.java` | Log-scale minimap top-right. Click to expand |
| `render/HUDRenderer.java` | Level panel, navigation arrow, speed bar |
| `render/BulletRenderer.java` | Bullets and laser beams |
| `render/SolarSystemMap.java` | Full-screen map overlay with all planets. Click planet to track |
| `render/ProceduralPlanetRenderer.java` | Per-planet drawing: Earth has continents, Jupiter has bands, Saturn has rings |

### Level & Navigation
| File | Role |
|---|---|
| `service/LevelService.java` | Tracks level 1–8, which planets are accessible, speed/thrust/fire rate per level |
| `service/NavigationService.java` | Tracks arrow target — custom (player clicked) or default (progression) |

### Game Loop
| File | Role |
|---|---|
| `engine/GameLoop.java` | AnimationTimer ~60fps: input → planets → bullets → physics → crash → render |
| `engine/GameState.java` | MENU / RUNNING / PAUSED |
| `SpaceSandboxApplication.java` | Spring Boot entry point |
| `JavaFXLauncher.java` | Opens window, wires Spring beans, attaches keyboard/mouse |

---

## Package Structure

```
src/main/java/project/aoop/space_sandbox/
│
├── SpaceSandboxApplication.java
├── JavaFXLauncher.java
│
├── config/
│   ├── PhysicsConfig.java       ← ALL constants live here
│   └── GameConfig.java          ← planet @Bean factory
│
├── engine/
│   ├── GameLoop.java
│   └── GameState.java
│
├── entity/
│   ├── CelestialBody.java
│   ├── Star.java
│   ├── Planet.java
│   ├── Earth.java
│   ├── Moon.java
│   ├── Ship.java
│   └── Bullet.java
│
├── physics/
│   ├── GravitySystem.java
│   └── OrbitalMechanics.java
│
├── service/
│   ├── LevelService.java
│   ├── ShipService.java
│   ├── CombatService.java
│   └── NavigationService.java
│
├── render/
│   ├── GameRenderer.java
│   ├── StarfieldRenderer.java
│   ├── PlanetRenderer.java
│   ├── ProceduralPlanetRenderer.java
│   ├── ShipRenderer.java
│   ├── BulletRenderer.java
│   ├── MinimapRenderer.java
│   ├── HUDRenderer.java
│   └── SolarSystemMap.java
│
├── camera/
│   └── GameCamera.java
│
├── input/
│   └── InputHandler.java
│
└── controller/
    ├── GameSceneController.java
    ├── MainMenuController.java
    ├── LandingSceneController.java
    └── PlatformerSceneController.java

src/main/resources/
├── application.properties        ← spring.main.web-application-type=none
├── fxml/                         ← JavaFX scene layouts
├── sprites/
│   └── ship.png                  ← player ship image
└── tiles/                        ← planet surface tiles (platformer, future)
```

---

## One Frame — What Happens at 60fps

```
GameLoop.handle(now):
  dt = nanoseconds elapsed / 1,000,000,000

  Input:
    W held       → ShipService.thrustForward(dt)
                    → ship.thrust(power, dt) → vx += cos(angle)×power×dt
                    → cap at levelService.getSpeedLimit()
    A / D held   → ship.rotateLeft/Right(dt)
    Space held   → ship.brake(dt) → gradual deceleration
    Mouse held   → combatService.onMouseHeld(ship, dt)
                    → bullet: fire if cooldown done
                    → laser: build charge toward 100%
    Mouse release → combatService.onMouseReleased(ship)
                    → laser: fire if charge >= 10%

  Planets:
    OrbitalMechanics.update(planet, dt) × 8 planets
      → angle += 2π / period × dt
      → x = semiMajor × cos(angle)
      → y = semiMinor × sin(angle)
    Moon.updateAroundEarth(dt)
      → x = earth.x + orbitRadius × cos(angle)
      → y = earth.y + orbitRadius × sin(angle)

  Bullets:
    CombatService.update(dt, ship)
      → move each bullet: x += vx×dt
      → laser attached to ship: stays at ship position
      → remove expired bullets

  Physics:
    GravitySystem.applyGravity(ship, bodies, dt)
      → locked planet  → strong raw pull toward center
      → active planet  → orbit assist: blend tangential, dampen radial
      → mastered       → skip entirely
      → Sun            → raw pull always
    ship.update(dt) → x += vx×dt, y += vy×dt

  Crash checks:
    Sun surface touched       → DESTROYED
    Locked planet touched     → DESTROYED (pulled in)
    Active planet slow touch  → LAND (visitPlanet, push out, stop)
    Active planet fast touch  → BOUNCE (reflect velocity × 0.4)

  Camera:
    GameCamera.follow(ship.x, ship.y, dt)
      → cameraX += (ship.x - cameraX) × 5 × dt   (smooth lerp)

  Render (back to front):
    1. StarfieldRenderer    → black background + 3 parallax star layers
    2. PlanetRenderer       → faint orbit ring ellipses
    3. GameRenderer         → gravity zone rings (color by status)
    4. ProceduralRenderer   → Sun + all 8 planets drawn with code
    5. BulletRenderer       → bullets and laser beams
    6. ShipRenderer         → ship.png at screen center
    7. MinimapRenderer      → log-scale minimap top-right
    8. HUDRenderer          → level panel + navigation arrow + speed bar
    9. SolarSystemMap       → full map overlay (when open)
```

---

## Game Flow

```
Launch
  └── Spring boots → creates all @Component / @Service beans
        └── JavaFXLauncher opens window
              └── GameState = RUNNING → GameLoop starts
                    │
                    ├── Open space → free flight, no gravity
                    │
                    ├── Enter active planet zone (blue ring)
                    │     └── Orbit assist → ship circles naturally
                    │           └── Thrust inward → approach surface
                    │                 ├── Speed ≤ safe → LAND
                    │                 └── Speed > safe → BOUNCE
                    │
                    ├── Enter locked planet zone (red ring)
                    │     └── Strong gravity → ship spirals in → CRASH
                    │
                    ├── Enter Sun zone (orange ring)
                    │     └── Raw gravity → thrust to escape
                    │           └── Touch surface → DESTROYED
                    │
                    └── Press L → levelUp()
                          └── New speed / thrust limits
                                New planet gravity zone activates
                                Previous planet zones go white (mastered)
```

---

## What Still Needs Building

| Feature | Package |
|---|---|
| Main menu — start screen, settings, quit | `controller/MainMenuController`, `fxml/menu.fxml` |
| Planet surface mini-game (Mario-style) | `platformer/` |
| Landing cinematic animation | `animation/`, `landing/` |
| Resource collection system | `resource/` |
| Enemy ships on hostile planets | `service/EnemyService` |
| Scene transitions (space ↔ platformer) | `controller/` |
| Asteroid belt — between Mars and Jupiter, shoot or dodge | `entity/Asteroid`, `entity/AsteroidBelt`, `service/AsteroidService` |
| Kuiper belt — display only, Pluto visible but not interactive | `entity/KuiperBelt`, `render/KuiperRenderer` |
