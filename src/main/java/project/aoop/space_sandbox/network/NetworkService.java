package project.aoop.space_sandbox.network;

import jakarta.annotation.PreDestroy;
import javafx.application.Platform;
import org.springframework.stereotype.Service;
import org.springframework.context.event.EventListener;
import project.aoop.space_sandbox.event.GameEvents;
import project.aoop.space_sandbox.entity.Bullet;
import project.aoop.space_sandbox.entity.Moon;
import project.aoop.space_sandbox.entity.Planet;
import project.aoop.space_sandbox.entity.RemoteShip;
import project.aoop.space_sandbox.entity.Ship;
import project.aoop.space_sandbox.physics.OrbitalMechanics;
import project.aoop.space_sandbox.service.CombatService;
import project.aoop.space_sandbox.service.LevelService;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.Closeable;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

/**
 * Two-player co-op over TCP on the local network.
 * Every player simulates their OWN ship; the network just tells the other side what happened.
 * Game objects are only touched on the JavaFX thread; the network threads only move text.
 */
@Service
public class NetworkService {

    private static final System.Logger LOGGER =
            System.getLogger(NetworkService.class.getName());
    private static final long RUNTIME_WARNING_INTERVAL_MILLIS = 5_000;
    private static long lastRuntimeWarningMillis;

    public enum Mode { OFFLINE, HOST, CLIENT }

    public static final int PORT = 9090;

    private static final int    PROTOCOL            = 3;
    private static final int    MAX_CHAT_LENGTH     = 200;
    private static final long   TIMEOUT_NANOS       = 6_000_000_000L;   // silence for 6 s = gone
    private static final int    TICK_MS             = 50;               // 20 updates per second
    private static final double PLANET_SYNC_SECONDS = 0.5;
    private static final double CLIENT_SPAWN_OFFSET = 7.0;              // world units beside the host

    /** Immutable copy of the local ship: the safe way to hand it to another thread. */
    private record ShipSnapshot(double x, double y, double vx, double vy,
                                double angle, int health, boolean thrusting) {}

    // game objects: JavaFX thread only
    private final CombatService    combatService;
    private final LevelService     levelService;
    private final RemoteShip       remote;
    private final OrbitalMechanics orbitalMechanics;
    private final List<Planet>     planets;

    // shared between threads
    private final Object                lock      = new Object();   // guards the session fields below
    private final Object                writeLock = new Object();   // one writer at a time
    private final BlockingQueue<String> outbound  = new LinkedBlockingQueue<>();
    private final Queue<Msg>            inbound   = new ConcurrentLinkedQueue<>();
    private final AtomicBoolean         closed    = new AtomicBoolean(true);

    private volatile Mode             mode            = Mode.OFFLINE;
    private volatile boolean          connected       = false;
    private volatile long             lastRxNanos;
    private volatile ShipSnapshot     localSnap;
    private volatile int              pendingLevel    = -1;
    private volatile boolean          pendingLaserUnlocked;
    private volatile int              hostLevelMirror = 1;
    private volatile boolean          hostLaserMirror;
    private volatile String           roomCode        = "";
    private volatile Consumer<String> noticeListener;
    private volatile Consumer<ChatMessage> chatListener;
    private volatile Consumer<WarpMessage> warpListener;
    private volatile Consumer<FlowMessage> flowListener;
    private volatile Consumer<PickupMessage> pickupListener;

    public record ChatMessage(String sender, String text) {}
    public record WarpMessage(boolean started, String from, String to) {}
    public record FlowMessage(String event, int level) {}
    public record PickupMessage(boolean spawned, double x, double y, double vx, double vy) {}

    // current session (guarded by lock)
    private ExecutorService          pool;
    private ScheduledExecutorService ticker;
    private ServerSocket             serverSocket;
    private Socket                   socket;
    private BufferedReader           in;
    private BufferedWriter           out;
    private int                      tickCount;      // ticker thread only

    // JavaFX-thread-only state
    private Ship    localShip;
    private boolean placed;
    private int     lastSentLevel;
    private boolean lastSentLaserUnlocked;
    private double  planetTimer;

    public NetworkService(CombatService combatService, LevelService levelService,
                          RemoteShip remote, OrbitalMechanics orbitalMechanics,
                          List<Planet> planets) {
        this.combatService    = combatService;
        this.levelService     = levelService;
        this.remote           = remote;
        this.orbitalMechanics = orbitalMechanics;
        this.planets          = planets;
        combatService.setFireListener(this::onLocalFire);
    }

    // ════════════════════════════════════════════════════════════════════
    //  Hosting and joining (call from the JavaFX thread)
    // ════════════════════════════════════════════════════════════════════

    public void hostCoop(Consumer<String> onWaiting, Runnable onPartnerJoined,
                         Consumer<String> onError) {
        if (mode != Mode.OFFLINE) { onError.accept("A co-op session is already open."); return; }

        String ip = LanAddress.find();
        if (ip == null) {
            onError.accept("No network found. Connect to Wi-Fi (or a hotspot) first.");
            return;
        }

        openSession(Mode.HOST);
        try {
            ServerSocket ss = new ServerSocket();
            ss.setReuseAddress(true);
            ss.bind(new InetSocketAddress(PORT));
            synchronized (lock) { serverSocket = ss; }
        } catch (IOException e) {
            shutdownSession();
            onError.accept("Could not open port " + PORT + " (is another copy already hosting?).");
            return;
        }

        roomCode = RoomCode.fromIp(ip);
        onWaiting.accept(roomCode);

        ExecutorService p;
        synchronized (lock) { p = pool; }
        p.execute(() -> acceptLoop(onPartnerJoined, onError));
    }

    public void joinCoop(String code, Runnable onConnected, Consumer<String> onError) {
        if (mode != Mode.OFFLINE) { onError.accept("A co-op session is already open."); return; }

        String ip = RoomCode.toIp(code);
        if (ip == null) {
            onError.accept("That room code isn't valid. Codes look like KQXF-2M7.");
            return;
        }

        openSession(Mode.CLIENT);
        ExecutorService p;
        synchronized (lock) { p = pool; }

        p.execute(() -> {
            Socket s = new Socket();
            try {
                s.connect(new InetSocketAddress(ip, PORT), 4000);
                s.setTcpNoDelay(true);
                s.setSoTimeout(4000);
                BufferedReader r = new BufferedReader(new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8));
                BufferedWriter w = new BufferedWriter(new OutputStreamWriter(s.getOutputStream(), StandardCharsets.UTF_8));

                writeNow(w, Msg.of(MessageType.HELLO, PROTOCOL));
                Msg reply = Msg.decode(readProtocolLine(r));

                if (reply == null) throw new IOException("the host sent nothing");
                if (reply.type == MessageType.FULL) {
                    setupFailed(s, onError, "That room already has two players.");
                    return;
                }
                if (reply.type == MessageType.BYE) {
                    setupFailed(s, onError, "The host refused: " + reply.s(0));
                    return;
                }
                if (reply.type != MessageType.WELCOME) throw new IOException("unexpected reply");
                if (reply.i(0) != PROTOCOL) throw new IOException("incompatible host protocol");

                pendingLevel = reply.i(1);
                pendingLaserUnlocked = reply.b(2);
                s.setSoTimeout(0);
                if (adopt(s, r, w)) {
                    Platform.runLater(() -> {
                        if (isSessionOpen(Mode.CLIENT)) onConnected.run();
                    });
                }
            } catch (SocketTimeoutException e) {
                setupFailed(s, onError, "No answer from the host. Same Wi-Fi? A firewall may be blocking port " + PORT + ".");
            } catch (IOException | RuntimeException e) {
                setupFailed(s, onError, "Could not connect: " + e.getMessage());
            }
        });
    }

    /** Cancel a lobby or leave a session. Safe to call any time. */
    public void close() {
        shutdownSession();
    }

    @PreDestroy
    public void shutdown() {
        shutdownSession();
    }

    // ════════════════════════════════════════════════════════════════════
    //  Called every frame by GameLoop (JavaFX thread)
    // ════════════════════════════════════════════════════════════════════

    public void update(double dt, Ship local, boolean thrusting) {
        if (mode == Mode.OFFLINE) return;

        localShip = local;
        publishLocal(local, thrusting);
        hostLevelMirror = levelService.getLevel();
        hostLaserMirror = levelService.hasLaser();
        if (!connected) return;

        remote.setConnected(true);

        if (pendingLevel > 0) {
            matchLevel(pendingLevel);
            levelService.setLaserUnlocked(pendingLaserUnlocked);
            pendingLevel = -1;
        }

        Msg m;
        while ((m = inbound.poll()) != null) {
            try {
                handle(m);
            } catch (RuntimeException failure) {
                logRuntimeFailure("processing an inbound message", failure);
            }
        }

        remote.interpolate(dt);
        if (mode == Mode.HOST) syncFromHost(dt);
    }

    /** Hands the newest copy of our ship to the network thread. */
    public void publishLocal(Ship s, boolean thrusting) {
        localSnap = new ShipSnapshot(s.getX(), s.getY(), s.getVx(), s.getVy(),
                s.getAngle(), s.getHealth(), thrusting);
    }

    private void handle(Msg m) {
        if (!isAllowedInbound(mode, m.type)) return;
        switch (m.type) {
            case SHIP -> {
                remote.applySnapshot(m.d(0), m.d(1), m.d(2), m.d(3), m.d(4), m.i(5), m.b(6));
                if (mode == Mode.CLIENT && !placed && localShip != null) {
                    placed = true;                                   // guest starts beside the host
                    localShip.setX(m.d(0) + CLIENT_SPAWN_OFFSET);
                    localShip.setY(m.d(1) + CLIENT_SPAWN_OFFSET);
                    localShip.setVx(m.d(2));
                    localShip.setVy(m.d(3));
                }
            }
            case FIRE    -> combatService.spawnRemotePlasma(m.d(0), m.d(1), m.d(2), m.d(3), m.d(4), m.d(5));
            case BEAM    -> combatService.spawnRemoteBeam(m.d(0));
            case LEVEL   -> {
                int target = m.i(0);
                matchLevel(target);
                levelService.setLaserUnlocked(m.b(1));
            }
            case PLANETS -> applyPlanets(m);
            case WARP -> {
                Consumer<WarpMessage> listener = warpListener;
                if (listener != null) listener.accept(new WarpMessage(
                        "START".equals(m.s(0)), m.s(1), m.s(2)));
            }
            case FLOW -> {
                Consumer<FlowMessage> listener = flowListener;
                if (listener != null) listener.accept(new FlowMessage(m.s(0), m.i(1)));
            }
            case PICKUP -> {
                Consumer<PickupMessage> listener = pickupListener;
                if (listener != null) listener.accept("SPAWN".equals(m.s(0))
                        ? new PickupMessage(true, m.d(2), m.d(3), m.d(4), m.d(5))
                        : new PickupMessage(false, 0, 0, 0, 0));
            }
            case CHAT    -> receiveChat(m);
            default      -> { }
        }
    }

    private void receiveChat(Msg message) {
        if (message.size() != 1 || message.s(0).length() > 1100) return;
        try {
            String text = new String(Base64.getDecoder().decode(message.s(0)), StandardCharsets.UTF_8)
                    .replaceAll("[\\p{Cntrl}]", " ").trim();
            if (text.isEmpty() || text.length() > MAX_CHAT_LENGTH) return;
            Consumer<ChatMessage> listener = chatListener;
            if (listener != null) listener.accept(new ChatMessage(isHost() ? "P2" : "P1", text));
        } catch (IllegalArgumentException ignored) {
            // Ignore malformed chat payloads without affecting the session.
        }
    }

    public boolean sendChat(String message) {
        if (!connected || message == null) return false;
        String text = message.replaceAll("[\\p{Cntrl}]", " ").trim();
        if (text.isEmpty() || text.length() > MAX_CHAT_LENGTH) return false;

        String encoded = Base64.getEncoder().encodeToString(text.getBytes(StandardCharsets.UTF_8));
        send(Msg.of(MessageType.CHAT, encoded));
        Consumer<ChatMessage> listener = chatListener;
        if (listener != null) listener.accept(new ChatMessage("You", text));
        return true;
    }

    public void sendWarpState(boolean started, String from, String to) {
        if (mode == Mode.HOST && connected) {
            send(Msg.of(MessageType.WARP, started ? "START" : "FINISH", from, to));
        }
    }

    public void setWarpListener(Consumer<WarpMessage> listener) {
        warpListener = listener;
    }

    public void setFlowListener(Consumer<FlowMessage> listener) {
        flowListener = listener;
    }

    public void setPickupListener(Consumer<PickupMessage> listener) {
        pickupListener = listener;
    }

    @EventListener
    public void on(GameEvents.SectorCleared event) {
        sendFlowMessage("SPACE_CLEARED", event.level());
    }

    @EventListener
    public void on(GameEvents.GroundCleared event) {
        sendFlowMessage("GROUND_CLEARED", event.level());
    }

    @EventListener
    public void on(GameEvents.RelaySpawned event) {
        sendFlowMessage("RELAY_SPAWNED", event.level());
    }

    @EventListener
    public void on(GameEvents.RelayDestroyed event) {
        sendFlowMessage("RELAY_DESTROYED", event.level());
    }

    @EventListener
    public void on(GameEvents.PickupSpawned event) {
        if ("LASER_CORE".equals(event.id()) && mode == Mode.HOST && connected) {
            send(Msg.of(MessageType.PICKUP, "SPAWN", event.id(), event.x(), event.y(),
                    event.vx(), event.vy()));
        }
    }

    @EventListener
    public void on(GameEvents.PickupCollected event) {
        if ("LASER_CORE".equals(event.id()) && mode == Mode.HOST && connected) {
            send(Msg.of(MessageType.PICKUP, "COLLECTED", event.id()));
        }
    }

    private void sendFlowMessage(String event, int level) {
        if (mode == Mode.HOST && connected) {
            send(Msg.of(MessageType.FLOW, event, level));
        }
    }

    // the host's level is the shared level
    private void matchLevel(int target) {
        if (mode == Mode.HOST) return;
        for (int guard = 0; guard < 10 && levelService.getLevel() < target; guard++) levelService.levelUp();
        for (int guard = 0; guard < 10 && levelService.getLevel() > target; guard++) levelService.levelDown();
    }

    // keep both machines' planets in the same place
    private void applyPlanets(Msg m) {
        if (m.size() != planets.size()) return;

        Map<String, Planet> planetsByName = new HashMap<>();
        for (Planet planet : planets) planetsByName.put(planet.getName(), planet);
        Map<String, Double> angles = new HashMap<>();
        Set<String> seen = new HashSet<>();
        for (int i = 0; i < m.size(); i++) {
            String field = m.s(i);
            int separator = field.indexOf('=');
            if (separator <= 0 || separator != field.lastIndexOf('=')) return;
            String name = field.substring(0, separator);
            if (!planetsByName.containsKey(name) || !seen.add(name)) return;
            double angle = Double.parseDouble(field.substring(separator + 1));
            if (!Double.isFinite(angle)) return;
            angles.put(name, angle);
        }
        if (angles.size() != planetsByName.size()) return;

        for (Planet planet : planets) planet.setOrbitalAngle(angles.get(planet.getName()));
        // planets first, then the Moon (it rides on Earth)
        for (Planet p : planets) if (!(p instanceof Moon)) orbitalMechanics.update(p, 0);
        for (Planet p : planets) if (p instanceof Moon mo) mo.updateAroundEarth(0);
    }

    private void syncFromHost(double dt) {
        int level = levelService.getLevel();
        boolean laserUnlocked = levelService.hasLaser();
        if (level != lastSentLevel || laserUnlocked != lastSentLaserUnlocked) {
            send(Msg.of(MessageType.LEVEL, level, laserUnlocked));
            lastSentLevel = level;
            lastSentLaserUnlocked = laserUnlocked;
        }

        planetTimer -= dt;
        if (planetTimer <= 0) {
            planetTimer = PLANET_SYNC_SECONDS;
            Object[] fields = new Object[planets.size()];
            for (int i = 0; i < fields.length; i++) {
                Planet p = planets.get(i);
                fields[i] = p.getName() + "=" + String.format(Locale.ROOT, "%.5f", p.getOrbitalAngle());
            }
            send(Msg.of(MessageType.PLANETS, fields));
        }
    }

    // CombatService tells us about every shot WE fire
    private void onLocalFire(Bullet b) {
        if (!connected) return;
        if (b.isLaser()) {
            send(Msg.of(MessageType.BEAM, b.getChargeLevel()));
        } else {
            send(Msg.of(MessageType.FIRE, b.getX(), b.getY(), b.getVx(), b.getVy(),
                    b.getAngle(), b.getLifetime()));
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  Network threads
    // ════════════════════════════════════════════════════════════════════

    // net-accept (host only)
    private void acceptLoop(Runnable onPartnerJoined, Consumer<String> onError) {
        ServerSocket ss;
        synchronized (lock) { ss = serverSocket; }

        while (ss != null && !closed.get()) {
            Socket s;
            try {
                s = ss.accept();                       // blocks until someone connects
            } catch (IOException e) {
                if (shutdownSession()) {
                    Platform.runLater(() -> onError.accept("The lobby closed unexpectedly."));
                }
                return;
            }

            try {
                if (connected) {                       // we already have our partner
                    refuse(s);
                    continue;
                }
                if (handshakeAsHost(s)) {
                    notice("Partner joined");
                    Platform.runLater(() -> {
                        if (isSessionOpen(Mode.HOST)) onPartnerJoined.run();
                    });
                }
            } catch (IOException | RuntimeException e) {
                if (e instanceof RuntimeException failure) {
                    logRuntimeFailure("handling an incoming connection", failure);
                }
                closeQuietly(s);
            }
        }
    }

    private boolean handshakeAsHost(Socket s) throws IOException {
        s.setTcpNoDelay(true);
        s.setSoTimeout(3000);
        BufferedReader r = new BufferedReader(new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8));
        BufferedWriter w = new BufferedWriter(new OutputStreamWriter(s.getOutputStream(), StandardCharsets.UTF_8));

        Msg hello = Msg.decode(readProtocolLine(r));
        if (hello == null || hello.type != MessageType.HELLO) {
            closeQuietly(s);
            return false;
        }
        if (hello.i(0) != PROTOCOL) {
            writeNow(w, Msg.of(MessageType.BYE, "Game versions differ"));
            closeQuietly(s);
            return false;
        }

        writeNow(w, Msg.of(MessageType.WELCOME, PROTOCOL, hostLevelMirror, hostLaserMirror));
        s.setSoTimeout(0);
        return adopt(s, r, w);
    }

    private void refuse(Socket s) {
        try {
            BufferedWriter w = new BufferedWriter(new OutputStreamWriter(s.getOutputStream(), StandardCharsets.UTF_8));
            writeNow(w, Msg.of(MessageType.FULL));
        } catch (IOException ignored) {
        } finally {
            closeQuietly(s);
        }
    }

    // start the three connection threads once the handshake is done
    private boolean adopt(Socket s, BufferedReader r, BufferedWriter w) {
        synchronized (lock) {
            if (closed.get()) { closeQuietly(s); return false; }
            socket = s;
            in = r;
            out = w;
            lastRxNanos = System.nanoTime();
            connected = true;
            pool.execute(this::readLoop);
            pool.execute(this::writeLoop);
            ticker.scheduleAtFixedRate(this::tick, 0, TICK_MS, TimeUnit.MILLISECONDS);
            return true;
        }
    }

    // net-reader
    private void readLoop() {
        BufferedReader r;
        synchronized (lock) { r = in; }
        if (r == null) return;

        try {
            String line;
            while ((line = readProtocolLine(r)) != null) {
                lastRxNanos = System.nanoTime();
                Msg m = Msg.decode(line);
                if (m == null || m.type == MessageType.PING) continue;
                if (m.type == MessageType.BYE) { fail("Your partner left the game."); return; }
                if (inbound.size() < 2000) inbound.add(m);
            }
            fail("Your partner closed the game.");
        } catch (IOException e) {
            fail("Connection lost.");
        }
    }

    static String readProtocolLine(BufferedReader reader) throws IOException {
        return NetworkProtocol.readLine(reader);
    }

    static boolean isAllowedInbound(Mode receiverMode, MessageType type) {
        return NetworkProtocol.isAllowedInbound(receiverMode, type);
    }

    // net-writer
    private void writeLoop() {
        BufferedWriter w;
        synchronized (lock) { w = out; }
        if (w == null) return;

        List<String> batch = new ArrayList<>();
        try {
            while (!closed.get()) {
                batch.add(outbound.take());            // waits until there is something to send
                outbound.drainTo(batch);               // grab everything else too, flush once
                synchronized (writeLock) {
                    for (String line : batch) {
                        w.write(line);
                        w.write('\n');
                    }
                    w.flush();
                }
                batch.clear();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (IOException e) {
            fail("Connection lost.");
        }
    }

    // net-tick: 20 times per second
    private void tick() {
        try {
            if (!connected) return;

            ShipSnapshot s = localSnap;
            if (s != null && outbound.size() < 40) {   // don't pile up state on a slow link
                send(Msg.of(MessageType.SHIP, s.x(), s.y(), s.vx(), s.vy(),
                        s.angle(), s.health(), s.thrusting()));
            }
            if (++tickCount % 20 == 0) send(Msg.of(MessageType.PING));

            if (System.nanoTime() - lastRxNanos > TIMEOUT_NANOS) {
                fail("Your partner stopped responding.");
            }
        } catch (RuntimeException failure) {
            logRuntimeFailure("running the network tick", failure);
        }
    }

    private static synchronized void logRuntimeFailure(String activity, RuntimeException failure) {
        long now = System.currentTimeMillis();
        if (now - lastRuntimeWarningMillis < RUNTIME_WARNING_INTERVAL_MILLIS) return;
        lastRuntimeWarningMillis = now;
        LOGGER.log(System.Logger.Level.WARNING,
                "Unexpected failure while " + activity, failure);
    }

    // ════════════════════════════════════════════════════════════════════
    //  Session plumbing
    // ════════════════════════════════════════════════════════════════════

    private void openSession(Mode m) {
        synchronized (lock) {
            closed.set(false);
            mode = m;
            connected = false;
            pendingLevel = -1;
            pendingLaserUnlocked = false;
            outbound.clear();
            inbound.clear();
            tickCount = 0;
            pool = Executors.newCachedThreadPool(daemonThreads("net"));
            ticker = Executors.newSingleThreadScheduledExecutor(daemonThreads("net-tick"));
        }
        placed = false;
        lastSentLevel = -1;
        lastSentLaserUnlocked = false;
        planetTimer = 0;
        hostLevelMirror = levelService.getLevel();
        hostLaserMirror = levelService.hasLaser();
    }

    /** Returns true if THIS call did the closing (false if it was already closed). */
    private boolean shutdownSession() {
        ExecutorService p;
        ScheduledExecutorService t;
        ServerSocket ss;
        Socket s;
        BufferedWriter w;
        boolean wasConnected;

        synchronized (lock) {
            if (closed.getAndSet(true)) return false;
            wasConnected = connected;
            connected = false;
            mode = Mode.OFFLINE;
            p = pool;   t = ticker;   ss = serverSocket;   s = socket;   w = out;
            pool = null; ticker = null; serverSocket = null; socket = null; in = null; out = null;
        }

        if (wasConnected && w != null) {
            try { writeNow(w, Msg.of(MessageType.BYE, "left")); } catch (IOException ignored) { }
        }
        closeQuietly(ss);        // wakes up the accept thread
        closeQuietly(s);         // wakes up the reader thread
        if (t != null) t.shutdownNow();
        if (p != null) p.shutdownNow();   // interrupts the writer thread
        outbound.clear();

        try {
            Platform.runLater(() -> {
                remote.setConnected(false);
                combatService.clearRemoteBullets();
            });
        } catch (IllegalStateException ignored) {
            // JavaFX is already shutting down
        }
        return true;
    }

    // something went wrong on a network thread
    private void fail(String reason) {
        if (shutdownSession()) notice(reason);
    }

    private void setupFailed(Socket s, Consumer<String> onError, String message) {
        closeQuietly(s);
        if (shutdownSession()) {
            Platform.runLater(() -> onError.accept(message));
        }
    }

    private boolean isSessionOpen(Mode expectedMode) {
        return !closed.get() && mode == expectedMode;
    }

    private void notice(String text) {
        Platform.runLater(() -> {
            Consumer<String> l = noticeListener;
            if (l != null) l.accept(text);
        });
    }

    private void send(Msg m) {
        outbound.offer(m.encode());
    }

    private void writeNow(BufferedWriter w, Msg m) throws IOException {
        synchronized (writeLock) {
            w.write(m.encode());
            w.write('\n');
            w.flush();
        }
    }

    private static ThreadFactory daemonThreads(String prefix) {
        AtomicInteger n = new AtomicInteger();
        return r -> {
            Thread t = new Thread(r, prefix + "-" + n.incrementAndGet());
            t.setDaemon(true);                     // never keeps the game open after the window closes
            return t;
        };
    }

    private static void closeQuietly(Closeable c) {
        try { if (c != null) c.close(); } catch (IOException ignored) { }
    }

    // ── getters ──────────────────────────────────────────────────────────

    public boolean isActive()    { return mode != Mode.OFFLINE; }
    public boolean isHost()      { return mode == Mode.HOST; }
    public boolean isClient()    { return mode == Mode.CLIENT; }
    public boolean isConnected() { return connected; }
    public String  getRoomCode() { return roomCode; }
    public void    setNoticeListener(Consumer<String> listener) { this.noticeListener = listener; }
    public void    setChatListener(Consumer<ChatMessage> listener) { this.chatListener = listener; }
}