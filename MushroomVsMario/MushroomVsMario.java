import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.*;
import java.net.URI;
import java.net.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.List;

public class MushroomVsMario extends JPanel implements ActionListener, KeyListener, MouseListener, MouseMotionListener {
    // ==================== КОНСТАНТЫ ====================
    static int W = 800, H = 450, GROUND = H - 60;
    static final double GRAVITY = 0.7;
    static final String WIKI_LUDOMANIA = "https://ru.wikipedia.org/wiki/Лудомания";
    static final int PVP_W = 2000, PVP_H = 1125, PVP_GROUND = PVP_H - 150;
    static final int PVP_ROUND_FRAMES = 150 * 60;
    static final int LAN_LB_PORT = 8888, LAN_PVP_PORT = 8889, LAN_MAX_PLAYERS = 4;
    static final String SETTINGS_FILE = System.getProperty("user.home") + "/.mushroom_vs_mario_settings.txt";
    static final String LB_FILE = System.getProperty("user.home") + "/.mushroom_vs_mario_leaderboard.txt";
    static final String[] LB_MODES = {"Обычная", "Миша", "СВОбода", "PvP"};
    static final Color[] PVP_HAT_PALETTE = {
        new Color(233, 69, 96), new Color(100, 150, 255), new Color(100, 220, 100),
        new Color(255, 200, 50), new Color(180, 100, 255)
    };
    static final String[][] SETTINGS_TABS = {
        {"player.left", "player.right", "player.jump"},
        {"p1.left", "p1.right", "p1.jump", "p1.shoot"},
        {"p2.left", "p2.right", "p2.jump", "p2.shoot"}
    };
    static final String[] SETTINGS_TAB_NAMES = {"Одиночный", "PvP Игрок 1", "PvP Игрок 2"};
    static final String[] SETTINGS_ACTION_LABELS = {
        "Влево", "Вправо", "Прыжок",
        "Влево", "Вправо", "Прыжок", "Выстрел",
        "Влево", "Вправо", "Прыжок", "Выстрел"
    };

    static JFrame mainFrame;
    static MushroomVsMario instance;
    boolean isFullscreen = false;
    Rectangle savedBounds;
    boolean savedUndecorated;
    double viewScale = 1.0, viewOffsetX = 0, viewOffsetY = 0;

    private static final BasicStroke STROKE_THIN = new BasicStroke(1f);
    private static final BasicStroke SHIELD_DASH = new BasicStroke(2f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND, 1f, new float[]{6, 6}, 0);
    private static final Color SHIELD_GLOW = new Color(77, 208, 225);
    private static final Font HUD_FONT_BIG   = new Font("SansSerif", Font.BOLD, 18);
    private static final Font HUD_FONT_MED   = new Font("SansSerif", Font.BOLD, 15);
    private static final Font HUD_FONT_SMALL = new Font("SansSerif", Font.BOLD, 14);
    private static final Font LAW_FONT       = new Font("SansSerif", Font.BOLD, 13);
    private static final AlphaComposite AC_CLEAR = AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 1f);
    private static final Color[] VICTORY_COLORS = {
        new Color(255, 215, 0), new Color(255, 100, 50), new Color(50, 200, 255),
        new Color(230, 69, 96), Color.WHITE, new Color(100, 255, 100)
    };

    enum ScreenState { TITLE, PLAYING, PAUSED, GAME_OVER, VICTORY, UPGRADE_SELECT,
                       PVP_NAME_INPUT, PVP_PLAYING, PVP_RESULT, LEADERBOARD,
                       LAN_IP_INPUT, LAN_HOST_LOBBY, LAN_PVP_PLAYING, SETTINGS,
                       MULTIPLAYER_MENU }
    ScreenState screenState = ScreenState.TITLE;
    int titleTime = 0;
    boolean mishaMode = false, svobodaMode = false;
    int mouseX = 0, mouseY = 0;
    boolean mousePressed = false;
    int shootCooldown = 0;
    Set<Integer> keys = new HashSet<>();
    javax.swing.Timer timer;

    // Улучшения
    double currentMoveSpeed = 5, currentJumpForce = -14, playerBulletSpeed = 14;
    int playerDamage = 1, playerFireCooldown = 120, playerMultiShot = 1, playerPiercing = 0;
    int playerMaxLives = 3, upgradeLevel = 0;
    int[] upgradeCounts = new int[10];
    List<Upgrade> currentUpgradeChoices = new ArrayList<>();

    // Лидерборд / имя
    Map<String, List<LeaderboardEntry>> leaderboards = new HashMap<>();
    String currentPlayerName = "Игрок", lastUsedName = "Игрок", currentMode = "Обычная", nameInputText = "";
    int leaderboardTab = 0;

    // Настройки
    Map<String, Integer> keyBindings = new HashMap<>();
    String waitingForKey = null;
    int settingsTab = 0;

    // LAN
    ServerSocket lbServerSocket = null;
    boolean lbServerRunning = false;
    String lanStatusMessage = "", lanIpInput = "";
    int lanStatusTimer = 0, lanIpPurpose = 0;
    LanPvpHost lanHost = null;
    LanPvpClient lanClient = null;
    List<LanPlayer> lanPlayers = Collections.synchronizedList(new ArrayList<>());
    List<PvpBullet> lanBullets = Collections.synchronizedList(new ArrayList<>());
    int lanRoundTimer = PVP_ROUND_FRAMES, lanMyPlayerId = -1;

    // Кнопки
    Rectangle mishaToggleRect   = new Rectangle();
    Rectangle svobodaToggleRect = new Rectangle();
    Rectangle multiplayerBtn    = new Rectangle();
    Rectangle leaderboardBtn    = new Rectangle();
    Rectangle titleNameField    = new Rectangle();
    Rectangle settingsBtn       = new Rectangle();
    Rectangle restartBtnRect    = new Rectangle();
    Rectangle menuBtnRect       = new Rectangle();
    Rectangle buyBtnRect        = new Rectangle();
    Rectangle leaderboardBackBtn= new Rectangle();
    Rectangle[] leaderboardTabRects = new Rectangle[4];
    Rectangle settingsBackBtn   = new Rectangle();
    Rectangle settingsResetBtn  = new Rectangle();
    Rectangle[] settingsTabRects = new Rectangle[3];
    Rectangle[] settingsKeyBtns = new Rectangle[4];
    Rectangle mpLocalBtn        = new Rectangle();
    Rectangle mpLanHostBtn      = new Rectangle();
    Rectangle mpLanJoinBtn      = new Rectangle();
    Rectangle mpLbHostBtn       = new Rectangle();
    Rectangle mpLbSyncBtn       = new Rectangle();
    Rectangle mpBackBtn         = new Rectangle();
    boolean titleNameFocus = false;

    Rectangle pvpP1NameRect = new Rectangle();
    Rectangle pvpP2NameRect = new Rectangle();
    Rectangle[] pvpP1ColorRects = new Rectangle[5];
    Rectangle[] pvpP2ColorRects = new Rectangle[5];
    Rectangle pvpStartBtnRect = new Rectangle();
    String pvpP1Name = "Игрок 1", pvpP2Name = "Игрок 2";
    int pvpFocusField = 0, pvpP1Hat = 0, pvpP2Hat = 1;

    Rectangle lanIpField   = new Rectangle();
    Rectangle lanIpOkBtn   = new Rectangle();
    Rectangle lanStartBtn  = new Rectangle();
    Rectangle lanCancelBtn = new Rectangle();

    Rectangle getResumeBtnRect()       { return new Rectangle(W/2 - 180, H/2 - 100, 360, 50); }
    Rectangle getPauseRestartBtnRect() { return new Rectangle(W/2 - 180, H/2 - 30, 360, 50); }
    Rectangle getPauseMenuBtnRect()    { return new Rectangle(W/2 - 180, H/2 + 40, 360, 50); }

    // ==================== КЛАССЫ ====================
    static class LeaderboardEntry {
        String name; int score;
        LeaderboardEntry(String name, int score) { this.name = name; this.score = score; }
    }
    static class LanPlayer {
        int id; String name; int colorIndex;
        double x, y, vx = 0, vy = 0; int w = 40, h = 50;
        boolean onGround = true; int jumps = 0;
        int score = 0, comboStreak = 0;
        boolean shield = false;
        int invuln = 0, shootCooldown = 0, rapidFireTimer = 0, shotgunTimer = 0;
        Platform platform = null;
        double walkFrame = 0; int facing = 1;
        volatile boolean inLeft = false, inRight = false, inUp = false, inShoot = false;
    }
    static class PvpPlayer {
        double x, y, vx = 0, vy = 0; int w = 40, h = 50;
        boolean onGround = true; int jumps = 0;
        int score = 0, comboStreak = 0;
        boolean shield = false; int shieldFlash = 0, invuln = 0;
        int shootCooldown = 0, rapidFireTimer = 0, shotgunTimer = 0;
        String name = ""; int hatColorIndex = 0;
        Platform platform = null; double walkFrame = 0; int facing = 1, squash = 0;
    }
    static class PvpBullet { double x, y, vx, vy; int owner; int life = 200; }
    static class PvpPowerup { double x, y; int w = 36, h = 36; int type; int life = 300; }

    PvpPlayer pvpP1 = new PvpPlayer(), pvpP2 = new PvpPlayer();
    List<PvpBullet> pvpBullets = new ArrayList<>();
    List<PvpPowerup> pvpPowerups = new ArrayList<>();
    int pvpRoundTimer = PVP_ROUND_FRAMES, pvpPowerupSpawnTimer = 300;
    boolean pvpPaused = false;
    int pvpHoldExitTimer = 0;

    static class Upgrade { int id; String name, desc; Color color;
        Upgrade(int id, String n, String d, Color c) { this.id = id; name = n; desc = d; color = c; } }
    static class Player { double x = 150, y = GROUND - 50; int w = 40, h = 50;
        double vy = 0, vx = 0; boolean onGround = true; int jumps = 0, squash = 0, invuln = 0;
        Platform platform = null; boolean shield = false; int shieldFlash = 0, comboStreak = 0;
        double walkFrame = 0; int facing = 1; }
    static class Mario { double x = 600, y = GROUND - 55; int w = 36, h = 55; int dir = -1;
        double speed = 1.5, baseSpeed = 1.5; int speedTimer = 0; double speedVariance = 0.4;
        boolean alive = true; int hitTimer = 0; double walkFrame = 0; boolean fireMode = false;
        int fireCooldown = 0, deaths = 0; double vy = 0; boolean onGround = true;
        int jumpCooldown = 0, jumpAnim = 0, squash = 0; Platform platform = null;
        boolean present = true; boolean raccoonMode = false; int bombCooldown = 90; }
    static class Bowser { double x = 0, y = GROUND - 80; int w = 70, h = 80; int dir = -1;
        double speed = 0.8; boolean alive = false; int hp = 3, maxHp = 3;
        int hitTimer = 0, invuln = 0, fireCooldown = 120, minionCooldown = 180;
        double walkFrame = 0; boolean active = false; }
    static class Nintendo { double x = 0, y = 0; int w = 180, h = 180; int hp = 20, maxHp = 20;
        int phase = 1; boolean alive = false, active = false; int hitTimer = 0, invuln = 0;
        double vx = 2.5, vy = 1.5; double walkFrame = 0;
        int throwCooldown = 120, lawsuitCooldown = 90, bulletCooldown = 150; }
    static class Minion { double x, y, baseY, vx; int w = 34, h = 34;
        double phase, amplitude, walkFrame = 0; boolean alive = true, camo = false; }
    static class Platform { double x, y; int w, h; double phase;
        boolean active = true, lit = false; int litTimer = 0;
        Platform(double x, double y, int w, int h, double phase) {
            this.x = x; this.y = y; this.w = w; this.h = h; this.phase = phase; } }
    static class Fireball { double x, y, vx, vy; int r = 7, life = 240; }
    static class Particle { double x, y, vx, vy; int life, maxLife; Color color; double size;
        Particle(double x, double y, double vx, double vy, int life, Color c, double s) {
            this.x = x; this.y = y; this.vx = vx; this.vy = vy; this.life = life; this.maxLife = life;
            this.color = c; this.size = s; } }
    static class PlayerBullet { double x, y, vx, vy; int life = 120; int pierce = 0; }
    static class Bomb { double x, y, vy; int life = 300; }
    static class EnemyProjectile { double x, y, vx, vy; int life = 500; int w = 44, h = 56, r = 8;
        int bouncesLeft = 0; double rotation = 0, rotationSpeed = 0;
        Color color = new Color(255, 252, 240); Color borderColor = new Color(220, 30, 30);
        String label = "ИСК"; int type = 0; }

    Player player = new Player();
    Mario mario = new Mario();
    Bowser bowser = new Bowser();
    Nintendo nintendo = new Nintendo();
    List<Minion> minions = new ArrayList<>();
    List<Platform> platforms = new ArrayList<>();
    List<Fireball> fireballs = new ArrayList<>();
    List<Particle> particles = new ArrayList<>();
    List<PlayerBullet> playerBullets = new ArrayList<>();
    List<Bomb> bombs = new ArrayList<>();
    List<EnemyProjectile> enemyProjs = new ArrayList<>();

    int bossCount = 0, score = 0, lives = 3, best = 0;
    double cameraShake = 0;
    int combo = 0, comboTimer = 0;
    long time = 0;
    int bossBannerTimer = 0, shieldBannerTimer = 0, nintendoBannerTimer = 0, phase2BannerTimer = 0, nintendoLightCooldown = 0;
    long victoryStartTime = 0;

    // ==================== LAN INNER ====================
    class LanPvpHost {
        ServerSocket serverSocket;
        volatile boolean running = true;
        List<LanConnection> connections = Collections.synchronizedList(new ArrayList<>());
        int nextId = 1;
        Thread acceptThread, tickThread;

        void start(int port) throws IOException {
            serverSocket = new ServerSocket(port);
            lanPlayers.clear();
            LanPlayer hostPlayer = new LanPlayer();
            hostPlayer.id = 0; hostPlayer.name = pvpP1Name.isEmpty() ? "Хост" : pvpP1Name;
            hostPlayer.colorIndex = pvpP1Hat;
            hostPlayer.x = 200; hostPlayer.y = PVP_GROUND - hostPlayer.h;
            lanPlayers.add(hostPlayer);
            lanMyPlayerId = 0;
            initPvpPlatforms();
            lanBullets.clear();
            lanRoundTimer = PVP_ROUND_FRAMES;
            acceptThread = new Thread(() -> {
                while (running) {
                    try {
                        Socket s = serverSocket.accept();
                        if (lanPlayers.size() >= LAN_MAX_PLAYERS) { s.close(); continue; }
                        LanConnection c = new LanConnection(s, nextId++);
                        connections.add(c); c.start();
                    } catch (IOException ex) { break; }
                }
            });
            acceptThread.setDaemon(true); acceptThread.start();
            tickThread = new Thread(this::runLoop);
            tickThread.setDaemon(true); tickThread.start();
        }
        void runLoop() {
            long last = System.currentTimeMillis();
            while (running) {
                long now = System.currentTimeMillis();
                if (now - last >= 16) {
                    last = now;
                    try { tickHost(); broadcastState(); } catch (Exception ignored) {}
                }
                try { Thread.sleep(2); } catch (InterruptedException e) { break; }
            }
        }
        void broadcastState() {
            StringBuilder sb = new StringBuilder("STATE|");
            sb.append(lanRoundTimer).append("|");
            synchronized (lanPlayers) {
                for (LanPlayer p : lanPlayers) {
                    sb.append(p.id).append(",").append((int)p.x).append(",").append((int)p.y).append(",")
                      .append(p.onGround ? 1 : 0).append(",").append(p.score).append(",")
                      .append(p.shield ? 1 : 0).append(",").append(p.comboStreak).append(",")
                      .append(p.colorIndex).append(",")
                      .append(p.rapidFireTimer > 0 ? 1 : 0).append(",").append(p.shotgunTimer > 0 ? 1 : 0).append(",")
                      .append(p.name.replace(",", "").replace("|", "").replace(";", "")).append(";");
                }
            }
            sb.append("|BULLETS|");
            synchronized (lanBullets) {
                for (PvpBullet b : lanBullets)
                    sb.append((int)b.x).append(",").append((int)b.y).append(",").append(b.owner).append(";");
            }
            String msg = sb.toString() + "\n";
            synchronized (connections) {
                for (LanConnection c : new ArrayList<>(connections)) c.send(msg);
            }
        }
        void stop() {
            running = false;
            try { if (serverSocket != null) serverSocket.close(); } catch (IOException ignored) {}
            synchronized (connections) {
                for (LanConnection c : new ArrayList<>(connections)) c.close();
                connections.clear();
            }
        }
        class LanConnection {
            Socket socket; BufferedReader reader; PrintWriter writer;
            int playerId; volatile boolean alive = true;
            LanConnection(Socket s, int pid) throws IOException {
                socket = s; playerId = pid;
                reader = new BufferedReader(new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8));
                writer = new PrintWriter(new OutputStreamWriter(s.getOutputStream(), StandardCharsets.UTF_8), true);
            }
            void start() {
                new Thread(() -> {
                    try {
                        String hello = reader.readLine();
                        if (hello != null && hello.startsWith("JOIN|")) {
                            String[] parts = hello.split("\\|");
                            if (parts.length >= 3) {
                                LanPlayer p = new LanPlayer();
                                p.id = playerId; p.name = parts[1];
                                try { p.colorIndex = Integer.parseInt(parts[2]); } catch (Exception e) { p.colorIndex = 0; }
                                p.x = 100 + Math.random() * (PVP_W - 200);
                                p.y = PVP_GROUND - p.h;
                                synchronized (lanPlayers) { lanPlayers.add(p); }
                                send("WELCOME|" + playerId + "|" + PVP_W + "|" + PVP_H + "|" + PVP_GROUND + "\n");
                                StringBuilder plats = new StringBuilder("PLATFORMS|");
                                for (Platform pl : platforms)
                                    plats.append((int)pl.x).append(",").append((int)pl.y).append(",")
                                         .append(pl.w).append(",").append(pl.h).append(";");
                                send(plats.toString() + "\n");
                            }
                        }
                        String line;
                        while (alive && (line = reader.readLine()) != null) {
                            if (line.startsWith("INPUT|")) {
                                String[] parts = line.split("\\|");
                                if (parts.length >= 2) {
                                    String[] flags = parts[1].split(",");
                                    LanPlayer p = null;
                                    synchronized (lanPlayers) { for (LanPlayer pp : lanPlayers) if (pp.id == playerId) { p = pp; break; } }
                                    if (p != null && flags.length >= 4) {
                                        p.inLeft = "1".equals(flags[0]); p.inRight = "1".equals(flags[1]);
                                        p.inUp = "1".equals(flags[2]); p.inShoot = "1".equals(flags[3]);
                                    }
                                }
                            }
                        }
                    } catch (IOException ignored) {}
                    close();
                    synchronized (lanPlayers) { for (int i = lanPlayers.size() - 1; i >= 0; i--) if (lanPlayers.get(i).id == playerId) lanPlayers.remove(i); }
                    synchronized (connections) { connections.remove(this); }
                }).start();
            }
            void send(String msg) { try { writer.print(msg); writer.flush(); } catch (Exception ignored) {} }
            void close() { alive = false; try { socket.close(); } catch (IOException ignored) {} }
        }
    }
    class LanPvpClient {
        Socket socket; BufferedReader reader; PrintWriter writer;
        volatile boolean running = true; Thread readThread; int assignedId = -1;
        void connect(String ip, int port, String name, int colorIndex) throws IOException {
            socket = new Socket();
            socket.connect(new InetSocketAddress(ip, port), 5000);
            socket.setSoTimeout(0);
            reader = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
            writer = new PrintWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8), true);
            writer.println("JOIN|" + name.replace("|", "").replace(",", "").replace(";", "") + "|" + colorIndex);
            readThread = new Thread(this::readLoop);
            readThread.setDaemon(true); readThread.start();
        }
        void readLoop() {
            try {
                String line;
                while (running && (line = reader.readLine()) != null) handleLine(line);
            } catch (IOException ignored) {}
            if (running) {
                running = false;
                SwingUtilities.invokeLater(() -> {
                    if (screenState == ScreenState.LAN_PVP_PLAYING) {
                        lanStatusMessage = "Отключён от хоста"; lanStatusTimer = 300; returnToTitle();
                    }
                });
            }
        }
        void handleLine(String line) {
            try {
                if (line.startsWith("GAME_OVER")) {
                    running = false;
                    SwingUtilities.invokeLater(() -> returnToTitle());
                    return;
                }
                if (line.startsWith("WELCOME|")) {
                    String[] parts = line.split("\\|");
                    assignedId = Integer.parseInt(parts[1]);
                    lanMyPlayerId = assignedId;
                    W = Integer.parseInt(parts[2]);
                    H = Integer.parseInt(parts[3]);
                    GROUND = Integer.parseInt(parts[4]);
                } else if (line.startsWith("PLATFORMS|")) {
                    platforms.clear();
                    for (String e : line.substring(10).split(";")) {
                        if (e.isEmpty()) continue;
                        String[] p = e.split(",");
                        if (p.length >= 4) platforms.add(new Platform(
                            Double.parseDouble(p[0]), Double.parseDouble(p[1]),
                            Integer.parseInt(p[2]), Integer.parseInt(p[3]), 0));
                    }
                } else if (line.startsWith("STATE|")) {
                    parseState(line.substring(6));
                }
            } catch (Exception ignored) {}
        }
        void parseState(String data) {
            String[] sections = data.split("\\|", -1);
            if (sections.length < 4) return;
            try { lanRoundTimer = Integer.parseInt(sections[0]); } catch (Exception ignored) {}
            List<LanPlayer> newPlayers = new ArrayList<>();
            for (String pstr : sections[1].split(";")) {
                if (pstr.isEmpty()) continue;
                String[] p = pstr.split(",", -1);
                if (p.length < 11) continue;
                try {
                    LanPlayer np = new LanPlayer();
                    np.id = Integer.parseInt(p[0]);
                    np.x = Double.parseDouble(p[1]);
                    np.y = Double.parseDouble(p[2]);
                    np.onGround = "1".equals(p[3]);
                    np.score = Integer.parseInt(p[4]);
                    np.shield = "1".equals(p[5]);
                    np.comboStreak = Integer.parseInt(p[6]);
                    np.colorIndex = Integer.parseInt(p[7]);
                    np.rapidFireTimer = "1".equals(p[8]) ? 300 : 0;
                    np.shotgunTimer = "1".equals(p[9]) ? 180 : 0;
                    np.name = p[10];
                    LanPlayer old = null;
                    synchronized (lanPlayers) { for (LanPlayer op : lanPlayers) if (op.id == np.id) { old = op; break; } }
                    if (old != null) {
                        np.inLeft = old.inLeft; np.inRight = old.inRight;
                        np.inUp = old.inUp; np.inShoot = old.inShoot;
                        np.walkFrame = old.walkFrame;
                    }
                    newPlayers.add(np);
                } catch (Exception ignored) {}
            }
            synchronized (lanPlayers) { lanPlayers.clear(); lanPlayers.addAll(newPlayers); }
            List<PvpBullet> nb = new ArrayList<>();
            for (String bstr : sections[3].split(";")) {
                if (bstr.isEmpty()) continue;
                String[] b = bstr.split(",");
                if (b.length < 3) continue;
                try {
                    PvpBullet nbl = new PvpBullet();
                    nbl.x = Double.parseDouble(b[0]);
                    nbl.y = Double.parseDouble(b[1]);
                    nbl.owner = Integer.parseInt(b[2]);
                    nb.add(nbl);
                } catch (Exception ignored) {}
            }
            synchronized (lanBullets) { lanBullets.clear(); lanBullets.addAll(nb); }
        }
        void sendInput(boolean left, boolean right, boolean up, boolean shoot) {
            try { writer.println("INPUT|" + (left?1:0) + "," + (right?1:0) + "," + (up?1:0) + "," + (shoot?1:0)); }
            catch (Exception ignored) {}
        }
        void stop() { running = false; try { socket.close(); } catch (IOException ignored) {} }
    }

    // ==================== КОНСТРУКТОР ====================
    public MushroomVsMario() {
        setPreferredSize(new Dimension(W, H));
        setBackground(Color.BLACK);
        setFocusable(true);
        addKeyListener(this); addMouseListener(this); addMouseMotionListener(this);
        for (int i = 0; i < 5; i++) {
            pvpP1ColorRects[i] = new Rectangle();
            pvpP2ColorRects[i] = new Rectangle();
        }
        for (int i = 0; i < 4; i++) leaderboardTabRects[i] = new Rectangle();
        for (int i = 0; i < 3; i++) settingsTabRects[i] = new Rectangle();
        for (int i = 0; i < 4; i++) settingsKeyBtns[i] = new Rectangle();
        loadSettings();
        loadLeaderboards();
        updateButtonRects();
        resetMario();
        timer = new javax.swing.Timer(16, this);
        timer.start();
    }
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            mainFrame = new JFrame("🍄 Грибок против Марио");
            mainFrame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            instance = new MushroomVsMario();
            mainFrame.add(instance);
            mainFrame.pack();
            mainFrame.setLocationRelativeTo(null);
            mainFrame.setResizable(true);
            mainFrame.setMinimumSize(new Dimension(480, 270));
            mainFrame.setVisible(true);
            mainFrame.setExtendedState(JFrame.MAXIMIZED_BOTH);
            instance.requestFocusInWindow();
        });
    }
    void toggleFullscreen() {
        GraphicsDevice gd = GraphicsEnvironment.getLocalGraphicsEnvironment().getDefaultScreenDevice();
        if (!isFullscreen) {
            savedBounds = mainFrame.getBounds();
            savedUndecorated = mainFrame.isUndecorated();
            mainFrame.dispose(); mainFrame.setUndecorated(true); mainFrame.setVisible(true);
            gd.setFullScreenWindow(mainFrame); isFullscreen = true;
        } else {
            gd.setFullScreenWindow(null); mainFrame.dispose();
            mainFrame.setUndecorated(savedUndecorated); mainFrame.setBounds(savedBounds);
            mainFrame.setVisible(true); isFullscreen = false;
        }
        requestFocusInWindow();
    }
    static Color rgba(int r, int g, int b, double a) {
        return new Color(r, g, b, (int)(Math.max(0, Math.min(1, a)) * 255));
    }
    void spawnParticles(double x, double y, Color color, int count) {
        if (particles.size() > 400) return;
        for (int i = 0; i < count; i++)
            particles.add(new Particle(x, y, (Math.random() - 0.5) * 8, (Math.random() - 0.8) * 8,
                40 + (int)(Math.random() * 20), color, 2 + Math.random() * 3));
    }

    // ==================== SETTINGS ====================
    void loadSettings() {
        keyBindings.clear();
        keyBindings.put("player.left", KeyEvent.VK_LEFT);
        keyBindings.put("player.right", KeyEvent.VK_RIGHT);
        keyBindings.put("player.jump", KeyEvent.VK_SPACE);
        keyBindings.put("p1.left", KeyEvent.VK_A);
        keyBindings.put("p1.right", KeyEvent.VK_D);
        keyBindings.put("p1.jump", KeyEvent.VK_W);
        keyBindings.put("p1.shoot", KeyEvent.VK_S);
        keyBindings.put("p2.left", KeyEvent.VK_LEFT);
        keyBindings.put("p2.right", KeyEvent.VK_RIGHT);
        keyBindings.put("p2.jump", KeyEvent.VK_UP);
        keyBindings.put("p2.shoot", KeyEvent.VK_DOWN);
        File f = new File(SETTINGS_FILE);
        if (!f.exists()) return;
        try (BufferedReader br = new BufferedReader(new InputStreamReader(new FileInputStream(f), StandardCharsets.UTF_8))) {
            String line;
            while ((line = br.readLine()) != null) {
                String[] p = line.split("\t");
                if (p.length >= 2) {
                    try { keyBindings.put(p[0], Integer.parseInt(p[1])); } catch (Exception ignored) {}
                }
            }
        } catch (Exception ignored) {}
    }
    void saveSettings() {
        try (BufferedWriter bw = new BufferedWriter(new OutputStreamWriter(new FileOutputStream(SETTINGS_FILE), StandardCharsets.UTF_8))) {
            for (Map.Entry<String, Integer> e : keyBindings.entrySet()) {
                bw.write(e.getKey() + "\t" + e.getValue());
                bw.newLine();
            }
        } catch (Exception ignored) {}
    }
    void resetSettingsToDefaults() {
        keyBindings.clear();
        keyBindings.put("player.left", KeyEvent.VK_LEFT);
        keyBindings.put("player.right", KeyEvent.VK_RIGHT);
        keyBindings.put("player.jump", KeyEvent.VK_SPACE);
        keyBindings.put("p1.left", KeyEvent.VK_A);
        keyBindings.put("p1.right", KeyEvent.VK_D);
        keyBindings.put("p1.jump", KeyEvent.VK_W);
        keyBindings.put("p1.shoot", KeyEvent.VK_S);
        keyBindings.put("p2.left", KeyEvent.VK_LEFT);
        keyBindings.put("p2.right", KeyEvent.VK_RIGHT);
        keyBindings.put("p2.jump", KeyEvent.VK_UP);
        keyBindings.put("p2.shoot", KeyEvent.VK_DOWN);
        saveSettings();
    }
    boolean isPressed(String action) {
        Integer code = keyBindings.get(action);
        return code != null && keys.contains(code);
    }
    String getKeyName(int code) {
        switch (code) {
            case KeyEvent.VK_LEFT: return "←";
            case KeyEvent.VK_RIGHT: return "→";
            case KeyEvent.VK_UP: return "↑";
            case KeyEvent.VK_DOWN: return "↓";
            case KeyEvent.VK_SPACE: return "ПРОБЕЛ";
            case KeyEvent.VK_ENTER: return "ENTER";
            case KeyEvent.VK_ESCAPE: return "ESC";
            case KeyEvent.VK_SHIFT: return "SHIFT";
            case KeyEvent.VK_CONTROL: return "CTRL";
            default: return KeyEvent.getKeyText(code).toUpperCase();
        }
    }

    // ==================== LEADERBOARD ====================
    void loadLeaderboards() {
        leaderboards.clear();
        for (String mode : LB_MODES) leaderboards.put(mode, new ArrayList<>());
        File f = new File(LB_FILE);
        if (!f.exists()) return;
        try (BufferedReader br = new BufferedReader(new InputStreamReader(new FileInputStream(f), StandardCharsets.UTF_8))) {
            String line;
            while ((line = br.readLine()) != null) {
                String[] parts = line.split("\t");
                if (parts.length >= 3) {
                    try {
                        leaderboards.computeIfAbsent(parts[0], k -> new ArrayList<>())
                            .add(new LeaderboardEntry(parts[2], Integer.parseInt(parts[1])));
                    } catch (NumberFormatException ignored) {}
                }
            }
        } catch (Exception ignored) {}
        for (String m : leaderboards.keySet()) sortLeaderboard(m);
    }
    void sortLeaderboard(String mode) {
        List<LeaderboardEntry> list = leaderboards.get(mode);
        if (list == null) return;
        list.sort((a, b) -> Integer.compare(b.score, a.score));
        while (list.size() > 10) list.remove(list.size() - 1);
    }
    void saveLeaderboards() {
        try (BufferedWriter bw = new BufferedWriter(new OutputStreamWriter(new FileOutputStream(LB_FILE), StandardCharsets.UTF_8))) {
            for (Map.Entry<String, List<LeaderboardEntry>> e : leaderboards.entrySet())
                for (LeaderboardEntry en : e.getValue()) {
                    bw.write(e.getKey() + "\t" + en.score + "\t" + en.name);
                    bw.newLine();
                }
        } catch (Exception ignored) {}
    }
    void addScoreToLeaderboard(String mode, String name, int sc) {
        if (sc <= 0 || name == null || name.trim().isEmpty()) return;
        leaderboards.computeIfAbsent(mode, k -> new ArrayList<>()).add(new LeaderboardEntry(name.trim(), sc));
        sortLeaderboard(mode);
        saveLeaderboards();
    }
    void startSinglePlayerWithName() {
        if (nameInputText.trim().isEmpty()) nameInputText = lastUsedName;
        lastUsedName = nameInputText.trim();
        currentPlayerName = lastUsedName;
        currentMode = mishaMode ? "Миша" : (svobodaMode ? "СВОбода" : "Обычная");
        titleNameFocus = false;
        startGame();
    }
    boolean isOnLeaderboardTab(int mx, int my) {
        for (Rectangle r : leaderboardTabRects) if (r != null && r.contains(mx, my)) return true;
        return false;
    }

    // ==================== LAN LEADERBOARD ====================
    void startLeaderboardServer() {
        if (lbServerRunning) {
            lbServerRunning = false;
            try { if (lbServerSocket != null) lbServerSocket.close(); } catch (IOException ignored) {}
            lbServerSocket = null;
            lanStatusMessage = "Сервер остановлен"; lanStatusTimer = 300;
            return;
        }
        try {
            lbServerSocket = new ServerSocket(LAN_LB_PORT);
            lbServerRunning = true;
            lanStatusMessage = "Сервер: " + getLanIpAddress() + ":" + LAN_LB_PORT;
            lanStatusTimer = 400;
            Thread t = new Thread(() -> {
                while (lbServerRunning) {
                    try {
                        Socket s = lbServerSocket.accept();
                        new Thread(() -> serveLeaderboardClient(s)).start();
                    } catch (IOException ex) { break; }
                }
            });
            t.setDaemon(true); t.start();
        } catch (IOException ex) {
            lanStatusMessage = "Ошибка: " + ex.getMessage(); lanStatusTimer = 300;
        }
    }
    void serveLeaderboardClient(Socket s) {
        try (BufferedReader r = new BufferedReader(new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8));
             PrintWriter w = new PrintWriter(new OutputStreamWriter(s.getOutputStream(), StandardCharsets.UTF_8), true)) {
            String cmd = r.readLine();
            if ("GET".equals(cmd)) {
                for (Map.Entry<String, List<LeaderboardEntry>> e : leaderboards.entrySet())
                    for (LeaderboardEntry le : e.getValue())
                        w.println(e.getKey() + "\t" + le.score + "\t" + le.name);
                w.println("END");
            }
        } catch (IOException ignored) {}
    }
    void syncLeaderboardFromLan(String ip) {
        if (ip == null || ip.trim().isEmpty()) {
            lanStatusMessage = "IP не введён"; lanStatusTimer = 300; return;
        }
        ip = ip.trim();
        try (Socket s = new Socket()) {
            s.connect(new InetSocketAddress(ip, LAN_LB_PORT), 3000);
            s.setSoTimeout(5000);
            BufferedReader r = new BufferedReader(new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8));
            PrintWriter w = new PrintWriter(new OutputStreamWriter(s.getOutputStream(), StandardCharsets.UTF_8), true);
            w.println("GET");
            Map<String, List<LeaderboardEntry>> remote = new HashMap<>();
            String line;
            while ((line = r.readLine()) != null) {
                if ("END".equals(line)) break;
                String[] parts = line.split("\t");
                if (parts.length >= 3) {
                    try {
                        remote.computeIfAbsent(parts[0], k -> new ArrayList<>())
                            .add(new LeaderboardEntry(parts[2], Integer.parseInt(parts[1])));
                    } catch (NumberFormatException ignored) {}
                }
            }
            for (Map.Entry<String, List<LeaderboardEntry>> e : remote.entrySet()) {
                List<LeaderboardEntry> local = leaderboards.computeIfAbsent(e.getKey(), k -> new ArrayList<>());
                for (LeaderboardEntry re : e.getValue()) {
                    boolean exists = false;
                    for (LeaderboardEntry le : local) if (le.name.equals(re.name) && le.score == re.score) { exists = true; break; }
                    if (!exists) local.add(re);
                }
                sortLeaderboard(e.getKey());
            }
            saveLeaderboards();
            lanStatusMessage = "Синхр. с " + ip + " OK"; lanStatusTimer = 300;
        } catch (IOException ex) {
            lanStatusMessage = "Ошибка: " + ex.getMessage(); lanStatusTimer = 300;
        }
    }
    String getLanIpAddress() {
        try {
            Enumeration<NetworkInterface> ifs = NetworkInterface.getNetworkInterfaces();
            while (ifs.hasMoreElements()) {
                NetworkInterface ni = ifs.nextElement();
                if (ni.isLoopback() || !ni.isUp()) continue;
                Enumeration<InetAddress> addrs = ni.getInetAddresses();
                while (addrs.hasMoreElements()) {
                    InetAddress a = addrs.nextElement();
                    if (a instanceof Inet4Address) return a.getHostAddress();
                }
            }
        } catch (Exception ignored) {}
        return "127.0.0.1";
    }

    // ==================== LAN PVP ====================
    void startLanPvpHost() {
        try {
            lanHost = new LanPvpHost();
            lanHost.start(LAN_PVP_PORT);
            screenState = ScreenState.LAN_HOST_LOBBY;
        } catch (IOException ex) {
            lanStatusMessage = "Ошибка: " + ex.getMessage(); lanStatusTimer = 300;
        }
    }
    void joinLanPvp(String ip) {
        if (ip == null || ip.trim().isEmpty()) { lanStatusMessage = "IP не введён"; lanStatusTimer = 300; return; }
        try {
            lanClient = new LanPvpClient();
            String myName = nameInputText.trim().isEmpty() ? lastUsedName : nameInputText.trim();
            lanClient.connect(ip.trim(), LAN_PVP_PORT, myName, pvpP1Hat);
            screenState = ScreenState.LAN_PVP_PLAYING;
        } catch (IOException ex) {
            lanStatusMessage = "Не удалось: " + ex.getMessage(); lanStatusTimer = 300;
        }
    }
    void updateLanHost() {
        if (lanHost == null || !lanHost.running) return;
        LanPlayer hp = null;
        synchronized (lanPlayers) { for (LanPlayer p : lanPlayers) if (p.id == 0) { hp = p; break; } }
        if (hp == null) return;
        hp.inLeft  = isPressed("p1.left")  || keys.contains(KeyEvent.VK_LEFT);
        hp.inRight = isPressed("p1.right") || keys.contains(KeyEvent.VK_RIGHT);
        hp.inUp    = isPressed("p1.jump")  || keys.contains(KeyEvent.VK_UP);
        hp.inShoot = isPressed("p1.shoot") || keys.contains(KeyEvent.VK_DOWN) || keys.contains(KeyEvent.VK_SPACE);
    }
    void tickHost() {
        if (lanPlayers.isEmpty()) return;
        if (screenState != ScreenState.LAN_PVP_PLAYING) return;
        lanRoundTimer--;
        if (lanRoundTimer <= 0) {
            lanRoundTimer = 0;
            for (LanPlayer p : lanPlayers) addScoreToLeaderboard("PvP", p.name, p.score);
            synchronized (lanHost.connections) {
                for (LanPvpHost.LanConnection c : new ArrayList<>(lanHost.connections)) c.send("GAME_OVER\n");
            }
            try { Thread.sleep(200); } catch (Exception ignored) {}
            if (lanHost != null) { lanHost.stop(); lanHost = null; }
            SwingUtilities.invokeLater(() -> {
                screenState = ScreenState.TITLE; titleTime = 0;
                W = 800; H = 450; GROUND = H - 60;
                keys.clear(); mousePressed = false; updateButtonRects();
            });
            return;
        }
        List<LanPlayer> snapshot;
        synchronized (lanPlayers) { snapshot = new ArrayList<>(lanPlayers); }
        for (LanPlayer p : snapshot) updateLanPlayerPhysics(p, snapshot);
        synchronized (lanBullets) {
            for (int i = lanBullets.size() - 1; i >= 0; i--) {
                PvpBullet b = lanBullets.get(i);
                b.x += b.vx; b.y += b.vy; b.life--;
                for (LanPlayer p : snapshot) {
                    if (p.id == b.owner || p.invuln > 0) continue;
                    if (b.x > p.x && b.x < p.x + p.w && b.y > p.y && b.y < p.y + p.h) {
                        if (p.shield) { p.shield = false; p.invuln = 60; }
                        else {
                            p.invuln = 90; p.comboStreak = 0;
                            for (LanPlayer k : snapshot) if (k.id == b.owner) {
                                k.score += 100; k.comboStreak++;
                                if (k.comboStreak >= 3 && !k.shield) { k.shield = true; k.comboStreak = 0; }
                                else if (k.comboStreak >= 3) k.comboStreak = 0;
                                break;
                            }
                            p.x = 100 + Math.random() * (PVP_W - 200);
                            p.y = PVP_GROUND - p.h;
                            p.vx = 0; p.vy = 0; p.onGround = true;
                        }
                        lanBullets.remove(i);
                        break;
                    }
                }
                if (i < lanBullets.size() && (b.life <= 0 || b.x < -50 || b.x > PVP_W + 50 || b.y < -50 || b.y > PVP_H + 50))
                    lanBullets.remove(i);
            }
        }
    }
    void updateLanPlayerPhysics(LanPlayer p, List<LanPlayer> others) {
        if (p.invuln > 0) p.invuln--;
        if (p.shootCooldown > 0) p.shootCooldown--;
        if (p.rapidFireTimer > 0) p.rapidFireTimer--;
        if (p.shotgunTimer > 0) p.shotgunTimer--;
        if (p.inLeft) { p.vx = -5; p.facing = -1; }
        else if (p.inRight) { p.vx = 5; p.facing = 1; }
        else p.vx *= 0.8;
        if (Math.abs(p.vx) > 0.5) p.walkFrame += 0.22;
        if (p.inUp && (p.onGround || p.jumps < 2)) {
            p.vy = -14; p.onGround = false; p.jumps++; p.platform = null; p.inUp = false;
        }
        double prevY = p.y;
        p.x += p.vx; p.vy += GRAVITY; p.y += p.vy;
        if (p.x < 0) p.x = 0;
        if (p.x + p.w > PVP_W) p.x = PVP_W - p.w;
        Platform lp = null;
        if (p.vy > 0) lp = checkPlatformLanding(prevY, p.y, p.x, p.w, p.h, p.vy);
        if (p.y + p.h >= PVP_GROUND) {
            p.y = PVP_GROUND - p.h; p.vy = 0; p.onGround = true; p.jumps = 0; p.platform = null;
        } else if (lp != null) {
            p.y = lp.y - p.h; p.vy = 0; p.onGround = true; p.jumps = 0; p.platform = lp;
        } else {
            if (p.platform != null && !isStandingOnPlatform(p.platform, p.x, p.w, p.y, p.h)) {
                p.platform = null; p.onGround = false;
            } else if (p.platform == null) p.onGround = false;
        }
        if (p.inShoot && p.shootCooldown <= 0) {
            LanPlayer target = null; double minD = Double.MAX_VALUE;
            for (LanPlayer o : others) {
                if (o.id == p.id) continue;
                double dx = (o.x + o.w/2) - (p.x + p.w/2), dy = (o.y + o.h/2) - (p.y + p.h/2);
                double d = Math.sqrt(dx*dx + dy*dy);
                if (d < minD) { minD = d; target = o; }
            }
            if (target != null) {
                double px = p.x + p.w/2, py = p.y + p.h/2;
                double dx = (target.x + target.w/2) - px, dy = (target.y + target.h/2) - py;
                double baseAng = Math.atan2(dy, dx);
                int cnt = p.shotgunTimer > 0 ? 3 : 1;
                synchronized (lanBullets) {
                    for (int i = 0; i < cnt; i++) {
                        double ang = baseAng + (i - (cnt - 1) / 2.0) * 0.12;
                        PvpBullet b = new PvpBullet();
                        b.x = px; b.y = py;
                        b.vx = Math.cos(ang) * 25; b.vy = Math.sin(ang) * 25;
                        b.owner = p.id;
                        lanBullets.add(b);
                    }
                }
                p.shootCooldown = p.rapidFireTimer > 0 ? 60 : 120;
            }
        }
    }
    void updateLanClient() {
        if (lanClient == null) return;
        boolean left  = isPressed("p1.left")  || keys.contains(KeyEvent.VK_LEFT);
        boolean right = isPressed("p1.right") || keys.contains(KeyEvent.VK_RIGHT);
        boolean up    = isPressed("p1.jump")  || keys.contains(KeyEvent.VK_UP);
        boolean shoot = isPressed("p1.shoot") || keys.contains(KeyEvent.VK_DOWN) || keys.contains(KeyEvent.VK_SPACE);
        lanClient.sendInput(left, right, up, shoot);
        if (up) { keys.remove(KeyEvent.VK_W); keys.remove(KeyEvent.VK_UP); }
        // Локальная анимация для клиента
        LanPlayer me = null;
        synchronized (lanPlayers) { for (LanPlayer p : lanPlayers) if (p.id == lanMyPlayerId) { me = p; break; } }
        if (me != null && (left || right) && me.onGround) me.walkFrame += 0.22;
    }

    // ==================== PVP ====================
    void initPvpPlatforms() {
        platforms.clear();
        Random rand = new Random();
        int[] colCenters = {250, 1000, 1750};
        for (int col = 0; col < 3; col++) {
            int cx = colCenters[col] + rand.nextInt(80) - 40;
            int prevY = PVP_GROUND;
            int steps = 4 + rand.nextInt(2);
            for (int s = 0; s < steps; s++) {
                int w = 160 + rand.nextInt(60);
                int rise = 85 + rand.nextInt(25);
                int newY = prevY - rise;
                if (newY < 180) break;
                int dx = rand.nextInt(200) - 100;
                cx = Math.max(80, Math.min(PVP_W - w - 80, cx + dx));
                platforms.add(new Platform(cx, newY, w, 22, rand.nextDouble() * 6));
                prevY = newY;
            }
        }
        for (int i = 0; i < 2; i++) {
            int w = 200;
            int x = (i == 0 ? 625 : 1375) + rand.nextInt(100) - 50;
            x = Math.max(80, Math.min(PVP_W - w - 80, x));
            int y = PVP_GROUND - (90 + rand.nextInt(60));
            platforms.add(new Platform(x, y, w, 22, rand.nextDouble() * 6));
        }
    }
    void startPvpRound() {
        screenState = ScreenState.PVP_PLAYING;
        pvpPaused = false; pvpHoldExitTimer = 0;
        W = PVP_W; H = PVP_H; GROUND = H - 60;
        pvpBullets.clear(); pvpPowerups.clear(); particles.clear();
        initPvpPlatforms();
        pvpP1.x = 200; pvpP1.y = PVP_GROUND - pvpP1.h;
        pvpP1.vx = 0; pvpP1.vy = 0; pvpP1.onGround = true; pvpP1.jumps = 0;
        pvpP1.score = 0; pvpP1.comboStreak = 0; pvpP1.shield = false;
        pvpP1.invuln = 90; pvpP1.shootCooldown = 0;
        pvpP1.rapidFireTimer = 0; pvpP1.shotgunTimer = 0;
        pvpP1.name = pvpP1Name; pvpP1.hatColorIndex = pvpP1Hat;
        pvpP1.platform = null; pvpP1.facing = 1; pvpP1.walkFrame = 0;
        pvpP2.x = PVP_W - 200 - pvpP2.w; pvpP2.y = PVP_GROUND - pvpP2.h;
        pvpP2.vx = 0; pvpP2.vy = 0; pvpP2.onGround = true; pvpP2.jumps = 0;
        pvpP2.score = 0; pvpP2.comboStreak = 0; pvpP2.shield = false;
        pvpP2.invuln = 90; pvpP2.shootCooldown = 0;
        pvpP2.rapidFireTimer = 0; pvpP2.shotgunTimer = 0;
        pvpP2.name = pvpP2Name; pvpP2.hatColorIndex = pvpP2Hat;
        pvpP2.platform = null; pvpP2.facing = -1; pvpP2.walkFrame = 0;
        pvpRoundTimer = PVP_ROUND_FRAMES;
        pvpPowerupSpawnTimer = 300;
    }
    void updatePvp() {
        if (pvpPaused) {
            boolean holding = isPressed("p1.shoot") && isPressed("p2.shoot");
            if (holding) {
                pvpHoldExitTimer++;
                if (pvpHoldExitTimer >= 180) { pvpHoldExitTimer = 0; pvpPaused = false; returnToTitle(); }
            } else pvpHoldExitTimer = 0;
            return;
        }
        pvpRoundTimer--;
        if (pvpRoundTimer <= 0) {
            pvpRoundTimer = 0;
            addScoreToLeaderboard("PvP", pvpP1.name, pvpP1.score);
            addScoreToLeaderboard("PvP", pvpP2.name, pvpP2.score);
            screenState = ScreenState.PVP_RESULT;
            return;
        }
        updatePvpPlayer(pvpP1, pvpP2, 0);
        updatePvpPlayer(pvpP2, pvpP1, 1);
        updatePvpBullets();
        updatePvpPowerups();
        pvpPowerupSpawnTimer--;
        if (pvpPowerupSpawnTimer <= 0 && pvpPowerups.size() < 2) {
            spawnPvpPowerup();
            pvpPowerupSpawnTimer = 400 + (int)(Math.random() * 200);
        }
        for (Particle p : particles) { p.x += p.vx; p.y += p.vy; p.vy += 0.3; p.vx *= 0.98; p.life--; }
        particles.removeIf(p -> p.life <= 0);
    }
    void updatePvpPlayer(PvpPlayer pp, PvpPlayer opponent, int idx) {
        if (pp.invuln > 0) pp.invuln--;
        if (pp.shieldFlash > 0) pp.shieldFlash--;
        if (pp.shootCooldown > 0) pp.shootCooldown--;
        if (pp.rapidFireTimer > 0) pp.rapidFireTimer--;
        if (pp.shotgunTimer > 0) pp.shotgunTimer--;
        if (pp.squash > 0) pp.squash--;
        String pre = idx == 0 ? "p1." : "p2.";
        boolean left  = isPressed(pre + "left");
        boolean right = isPressed(pre + "right");
        boolean up    = isPressed(pre + "jump");
        boolean shoot = isPressed(pre + "shoot");
        if (left) { pp.vx = -5; pp.facing = -1; }
        else if (right) { pp.vx = 5; pp.facing = 1; }
        else pp.vx *= 0.8;
        if (Math.abs(pp.vx) > 0.5) pp.walkFrame += 0.22;
        if (up && (pp.onGround || pp.jumps < 2)) {
            pp.vy = -14; pp.onGround = false; pp.jumps++; pp.platform = null;
            Integer jc = keyBindings.get(pre + "jump");
            if (jc != null) keys.remove(jc);
        }
        double prevY = pp.y;
        pp.x += pp.vx; pp.vy += GRAVITY; pp.y += pp.vy;
        if (pp.x < 0) pp.x = 0;
        if (pp.x + pp.w > PVP_W) pp.x = PVP_W - pp.w;
        Platform lp = null;
        if (pp.vy > 0) lp = checkPlatformLanding(prevY, pp.y, pp.x, pp.w, pp.h, pp.vy);
        if (pp.y + pp.h >= PVP_GROUND) {
            pp.y = PVP_GROUND - pp.h; pp.vy = 0; pp.onGround = true; pp.jumps = 0; pp.platform = null;
        } else if (lp != null) {
            pp.y = lp.y - pp.h; pp.vy = 0; pp.onGround = true; pp.jumps = 0; pp.platform = lp;
        } else {
            if (pp.platform != null && !isStandingOnPlatform(pp.platform, pp.x, pp.w, pp.y, pp.h)) {
                pp.platform = null; pp.onGround = false;
            } else if (pp.platform == null) pp.onGround = false;
            else pp.onGround = true;
        }
        if (shoot && pp.shootCooldown <= 0) {
            shootPvpBullets(pp, opponent, idx);
            pp.shootCooldown = pp.rapidFireTimer > 0 ? 60 : 120;
        }
        for (int i = pvpPowerups.size() - 1; i >= 0; i--) {
            PvpPowerup pu = pvpPowerups.get(i);
            if (pp.x < pu.x + pu.w && pp.x + pp.w > pu.x && pp.y < pu.y + pu.h && pp.y + pp.h > pu.y) {
                applyPvpPowerup(pp, pu); pvpPowerups.remove(i);
            }
        }
    }
    void shootPvpBullets(PvpPlayer pp, PvpPlayer target, int owner) {
        double px = pp.x + pp.w/2, py = pp.y + pp.h/2;
        double dx = (target.x + target.w/2) - px, dy = (target.y + target.h/2) - py;
        double baseAng = Math.atan2(dy, dx);
        int cnt = pp.shotgunTimer > 0 ? 3 : 1;
        for (int i = 0; i < cnt; i++) {
            double ang = baseAng + (i - (cnt - 1) / 2.0) * 0.12;
            PvpBullet b = new PvpBullet();
            b.x = px; b.y = py;
            b.vx = Math.cos(ang) * 25; b.vy = Math.sin(ang) * 25;
            b.owner = owner;
            pvpBullets.add(b);
        }
    }
    void updatePvpBullets() {
        for (int i = pvpBullets.size() - 1; i >= 0; i--) {
            PvpBullet b = pvpBullets.get(i);
            b.x += b.vx; b.y += b.vy; b.life--;
            PvpPlayer target = b.owner == 0 ? pvpP2 : pvpP1;
            if (target.invuln == 0 && b.x > target.x && b.x < target.x + target.w &&
                b.y > target.y && b.y < target.y + target.h) {
                onPvpHit(target, b.owner); pvpBullets.remove(i); continue;
            }
            if (b.x < -50 || b.x > PVP_W + 50 || b.y < -50 || b.y > PVP_H + 50 || b.life <= 0)
                pvpBullets.remove(i);
        }
    }
    void onPvpHit(PvpPlayer victim, int killerOwner) {
        if (victim.shield) { victim.shield = false; victim.shieldFlash = 30; victim.invuln = 60; return; }
        PvpPlayer killer = killerOwner == 0 ? pvpP1 : pvpP2;
        killer.score += 100; killer.comboStreak++;
        if (killer.comboStreak >= 3 && !killer.shield) { killer.shield = true; killer.comboStreak = 0; killer.shieldFlash = 30; }
        else if (killer.comboStreak >= 3) killer.comboStreak = 0;
        victim.comboStreak = 0; victim.invuln = 90;
        spawnParticles(victim.x + victim.w/2.0, victim.y + victim.h/2.0, new Color(255, 100, 100), 20);
        respawnPvpPlayer(victim, killer);
    }
    void respawnPvpPlayer(PvpPlayer victim, PvpPlayer opponent) {
        double minD = 400, nx; int att = 0;
        do { nx = 100 + Math.random() * (PVP_W - 200 - victim.w); att++; }
        while (Math.abs(nx - opponent.x) < minD && att < 20);
        victim.x = nx; victim.y = PVP_GROUND - victim.h;
        victim.vx = 0; victim.vy = 0; victim.onGround = true; victim.platform = null; victim.jumps = 0;
    }
    void applyPvpPowerup(PvpPlayer pp, PvpPowerup pu) {
        switch (pu.type) {
            case 0: pp.rapidFireTimer = 300; break;
            case 1: pp.shield = true; pp.shieldFlash = 30; break;
            case 2: pp.shotgunTimer = 180; break;
        }
    }
    void updatePvpPowerups() {
        for (int i = pvpPowerups.size() - 1; i >= 0; i--) {
            PvpPowerup pu = pvpPowerups.get(i);
            pu.life--;
            if (pu.life <= 0) pvpPowerups.remove(i);
        }
    }
    void spawnPvpPowerup() {
        if (platforms.isEmpty()) return;
        Platform p = platforms.get((int)(Math.random() * platforms.size()));
        PvpPowerup pu = new PvpPowerup();
        pu.x = p.x + p.w/2 - 18; pu.y = p.y - 50;
        pu.type = (int)(Math.random() * 3); pu.life = 300;
        pvpPowerups.add(pu);
    }

    // ==================== SINGLE PLAYER ====================
    void initPlatforms() {
        platforms.clear();
        platforms.add(new Platform(120, GROUND - 100, 130, 16, 0));
        platforms.add(new Platform(330, GROUND - 170, 150, 16, 1.5));
        platforms.add(new Platform(570, GROUND - 110, 130, 16, 3));
    }
    void initPlatformsNintendo() {
        platforms.clear();
        platforms.add(new Platform(200, GROUND - 150, 180, 22, 0));
        platforms.add(new Platform(500, GROUND - 300, 180, 22, 1));
        platforms.add(new Platform(800, GROUND - 180, 180, 22, 2));
        platforms.add(new Platform(1100, GROUND - 400, 180, 22, 0.5));
        platforms.add(new Platform(1400, GROUND - 250, 180, 22, 1.5));
        platforms.add(new Platform(1700, GROUND - 450, 180, 22, 2.5));
        platforms.add(new Platform(2000, GROUND - 200, 180, 22, 3));
        platforms.add(new Platform(600, GROUND - 550, 180, 22, 4));
        platforms.add(new Platform(1200, GROUND - 550, 180, 22, 4.5));
        platforms.add(new Platform(1800, GROUND - 550, 180, 22, 5));
        platforms.add(new Platform(300, GROUND - 700, 180, 22, 5.5));
        platforms.add(new Platform(2100, GROUND - 700, 180, 22, 6));
    }
    Platform checkPlatformLanding(double prevY, double curY, double x, double w, double h, double vy) {
        if (vy <= 0) return null;
        for (Platform p : platforms) {
            if (!p.active) continue;
            if (!(x + w > p.x + 4 && x < p.x + p.w - 4)) continue;
            if (prevY + h <= p.y + 6 && curY + h >= p.y && curY < p.y) return p;
        }
        return null;
    }
    boolean isStandingOnPlatform(Platform pl, double x, double w, double y, double h) {
        if (pl == null || !pl.active) return false;
        return (x + w > pl.x + 4 && x < pl.x + pl.w - 4) && Math.abs((y + h) - pl.y) < 4;
    }
    void spawnFireball(double fx, double fy, double dirX, double vy, double speed) {
        Fireball f = new Fireball();
        f.x = fx; f.y = fy; f.vx = dirX * speed; f.vy = vy; fireballs.add(f);
    }
    void marioShoot() {
        int d = (player.x + player.w/2.0) > (mario.x + mario.w/2.0) ? 1 : -1;
        spawnFireball(mario.x + mario.w/2.0 + d * 20, mario.y + mario.h * 0.45, d, -2, 5.5);
    }
    void bowserShoot() {
        double cx = bowser.x + bowser.w/2.0, cy = bowser.y + bowser.h * 0.4;
        if (svobodaMode) {
            double dx = (player.x + player.w/2.0) - cx, dy = (player.y + player.h/2.0) - cy;
            double dist = Math.max(1, Math.sqrt(dx*dx + dy*dy));
            EnemyProjectile p = new EnemyProjectile();
            p.x = cx; p.y = cy; p.vx = dx/dist * 8; p.vy = dy/dist * 8;
            p.type = 1; p.r = 9; p.color = new Color(255, 120, 50); p.borderColor = new Color(255, 60, 20);
            enemyProjs.add(p);
        } else {
            double[] angles = bossCount >= 3 ? new double[]{-0.6,-0.3,0,0.3,0.6} : new double[]{-0.35,0,0.35};
            for (double a : angles) spawnFireball(cx + bowser.dir * 25, cy, bowser.dir * Math.cos(a), -2 + Math.sin(a) * 3, 4.5);
        }
    }
    void spawnPlayerBullets() {
        double px = player.x + player.w/2.0, py = player.y + player.h/2.0;
        double dx = mouseX - px, dy = mouseY - py;
        double baseAng = Math.atan2(dy, dx);
        for (int i = 0; i < playerMultiShot; i++) {
            double ang = baseAng + (i - (playerMultiShot - 1) / 2.0) * 0.15;
            PlayerBullet b = new PlayerBullet();
            b.x = px; b.y = py;
            b.vx = Math.cos(ang) * playerBulletSpeed; b.vy = Math.sin(ang) * playerBulletSpeed;
            b.pierce = playerPiercing;
            playerBullets.add(b);
        }
    }
    void spawnBomb() { Bomb b = new Bomb(); b.x = mario.x + mario.w/2.0; b.y = mario.y + mario.h * 0.4; b.vy = 2; bombs.add(b); }
    void spawnContract() {
        EnemyProjectile p = new EnemyProjectile();
        p.x = nintendo.x + nintendo.w/2.0; p.y = nintendo.y + nintendo.h * 0.7;
        double dx = (player.x + player.w/2.0) - p.x, dy = (player.y + player.h/2.0) - p.y;
        double dist = Math.max(1, Math.sqrt(dx*dx + dy*dy));
        p.vx = dx/dist * 4.5; p.vy = dy/dist * 4.5;
        p.type = 0; p.color = new Color(245, 240, 200); p.borderColor = new Color(100, 80, 20);
        p.label = "КОНТРАКТ"; p.rotationSpeed = (Math.random() - 0.5) * 0.15;
        enemyProjs.add(p);
    }
    void spawnRicochetBullet() {
        EnemyProjectile p = new EnemyProjectile();
        p.x = nintendo.x + nintendo.w/2.0; p.y = nintendo.y + nintendo.h * 0.7;
        double dx = (player.x + player.w/2.0) - p.x, dy = (player.y + player.h/2.0) - p.y;
        double dist = Math.max(1, Math.sqrt(dx*dx + dy*dy));
        p.vx = dx/dist * 7; p.vy = dy/dist * 7;
        p.type = 1; p.r = 7; p.bouncesLeft = 3;
        p.color = new Color(200, 80, 50); p.borderColor = new Color(120, 40, 20);
        enemyProjs.add(p);
    }
    void updateFireballs() {
        for (int i = fireballs.size() - 1; i >= 0; i--) {
            Fireball f = fireballs.get(i);
            f.x += f.vx; f.vy += 0.35; f.y += f.vy; f.life--;
            if (f.y + f.r >= GROUND) { f.y = GROUND - f.r; f.vy = -Math.abs(f.vy) * 0.75; if (Math.abs(f.vy) < 1) f.vy = -3; }
            double dx = f.x - (player.x + player.w/2.0), dy = f.y - (player.y + player.h/2.0);
            if (Math.sqrt(dx*dx + dy*dy) < f.r + player.w/2.0 - 5 && player.invuln == 0) { hitPlayer(); fireballs.remove(i); continue; }
            if (f.x < -30 || f.x > W + 30 || f.y > H + 30 || f.life <= 0) fireballs.remove(i);
        }
    }
    void updatePlayerBullets() {
        if (playerBullets.size() > 60) return;
        for (int i = playerBullets.size() - 1; i >= 0; i--) {
            PlayerBullet b = playerBullets.get(i);
            b.x += b.vx; b.y += b.vy; b.life--;
            boolean consumed = false;
            for (int j = minions.size() - 1; j >= 0; j--) {
                Minion m = minions.get(j);
                if (!m.alive) continue;
                if (b.x > m.x && b.x < m.x + m.w && b.y > m.y && b.y < m.y + m.h) {
                    m.alive = false;
                    if (b.pierce <= 0) { playerBullets.remove(i); consumed = true; }
                    else b.pierce--;
                    break;
                }
            }
            if (consumed) continue;
            if (nintendo.active && nintendo.alive && b.x > nintendo.x && b.x < nintendo.x + nintendo.w &&
                b.y > nintendo.y && b.y < nintendo.y + nintendo.h) {
                damageNintendo();
                if (b.pierce <= 0) { playerBullets.remove(i); continue; }
                b.pierce--; continue;
            }
            if (mario.present && mario.alive && b.x > mario.x && b.x < mario.x + mario.w &&
                b.y > mario.y && b.y < mario.y + mario.h) {
                killMario();
                if (b.pierce <= 0) { playerBullets.remove(i); continue; }
                b.pierce--; continue;
            }
            if (bowser.active && bowser.alive && b.x > bowser.x && b.x < bowser.x + bowser.w &&
                b.y > bowser.y && b.y < bowser.y + bowser.h) {
                damageBowser();
                if (b.pierce <= 0) { playerBullets.remove(i); continue; }
                b.pierce--; continue;
            }
            if (b.life <= 0 || b.x < 0 || b.x > W || b.y < 0 || b.y > H) playerBullets.remove(i);
        }
    }
    void updateBombs() {
        for (int i = bombs.size() - 1; i >= 0; i--) {
            Bomb b = bombs.get(i);
            b.vy += 0.4; b.y += b.vy; b.life--;
            boolean explode = false;
            if (b.y >= GROUND - 8) { b.y = GROUND - 8; explode = true; }
            double dx = (player.x + player.w/2.0) - b.x, dy = (player.y + player.h/2.0) - b.y;
            double dist = Math.sqrt(dx*dx + dy*dy);
            if (dist < 30 && player.invuln == 0) explode = true;
            if (b.life <= 0) explode = true;
            if (explode) {
                if (dist < 60 && player.invuln == 0) hitPlayer();
                bombs.remove(i);
            }
        }
    }
    void updateEnemyProjs() {
        for (int i = enemyProjs.size() - 1; i >= 0; i--) {
            EnemyProjectile p = enemyProjs.get(i);
            p.x += p.vx; p.y += p.vy; p.life--; p.rotation += p.rotationSpeed;
            boolean bounced = false;
            if (p.type == 0) {
                if (p.y + p.h/2 >= GROUND) { p.y = GROUND - p.h/2; p.vy = -Math.abs(p.vy) * 0.75; bounced = true; }
                if (p.x < 0) { p.x = 0; p.vx = Math.abs(p.vx); }
                if (p.x + p.w > W) { p.x = W - p.w; p.vx = -Math.abs(p.vx); }
            } else {
                if (p.x - p.r < 0) { p.x = p.r; p.vx = Math.abs(p.vx); bounced = true; }
                if (p.x + p.r > W) { p.x = W - p.r; p.vx = -Math.abs(p.vx); bounced = true; }
                if (p.y - p.r < 0) { p.y = p.r; p.vy = Math.abs(p.vy); bounced = true; }
                if (p.y + p.r > GROUND) { p.y = GROUND - p.r; p.vy = -Math.abs(p.vy); bounced = true; }
            }
            if (bounced && p.type == 1) { p.bouncesLeft--; if (p.bouncesLeft < 0) { enemyProjs.remove(i); continue; } }
            if (player.invuln == 0 && !mishaMode) {
                boolean hit;
                if (p.type == 0) hit = p.x < player.x + player.w && p.x + p.w > player.x && p.y < player.y + player.h && p.y + p.h > player.y;
                else {
                    double cx = Math.max(player.x, Math.min(p.x, player.x + player.w));
                    double cy = Math.max(player.y, Math.min(p.y, player.y + player.h));
                    double dx = p.x - cx, dy = p.y - cy;
                    hit = dx*dx + dy*dy < p.r * p.r;
                }
                if (hit) { hitPlayer(); enemyProjs.remove(i); continue; }
            }
            if (p.life <= 0 || p.y > H + 100) enemyProjs.remove(i);
        }
    }
    void hitPlayer() {
        if (player.shield) { player.shield = false; player.shieldFlash = 30; player.invuln = 60; cameraShake = 22; return; }
        lives--; player.comboStreak = 0; combo = 0; cameraShake = 18;
        player.invuln = 90; player.vx = 0; player.vy = -10;
        player.x = Math.min(100, W / 4.0); player.platform = null;
        if (lives <= 0) gameOver();
    }
    void gameOver() {
        screenState = ScreenState.GAME_OVER;
        best = Math.max(best, score);
        addScoreToLeaderboard(currentMode, currentPlayerName, score);
        W = 800; H = 450; GROUND = H - 60; updateButtonRects();
        nintendo.active = false; nintendo.alive = false; enemyProjs.clear();
    }
    void killMario() {
        mario.alive = false; mario.hitTimer = 30; mario.deaths++;
        mario.vy = 0; mario.onGround = true; mario.platform = null;
        combo++; comboTimer = 90; score += 100 * combo; cameraShake = 12;
        player.comboStreak++;
        if (player.comboStreak >= 3 && !player.shield) {
            player.shield = true; player.comboStreak = 0; shieldBannerTimer = 60;
        } else if (player.comboStreak >= 3) player.comboStreak = 0;
        if (mario.deaths == 3 && !mario.fireMode) mario.fireMode = true;
        if (svobodaMode && mario.deaths == 5 && !mario.raccoonMode) { mario.raccoonMode = true; mario.bombCooldown = 90; }
        if (mario.deaths == 7 && platforms.isEmpty()) initPlatforms();
        if (svobodaMode && mario.deaths % 4 == 0 && mario.deaths % 15 != 0) {
            screenState = ScreenState.UPGRADE_SELECT;
            currentUpgradeChoices = rollUpgrades(); return;
        }
        if (mario.deaths == 120) spawnNintendo();
        else if (mario.deaths % 15 == 0) spawnBowser();
        else {
            javax.swing.Timer t = new javax.swing.Timer(500, e -> {
                if (screenState == ScreenState.PLAYING && mario.present) resetMario();
                ((javax.swing.Timer)e.getSource()).stop();
            });
            t.setRepeats(false); t.start();
        }
    }
    void damageBowser() {
        if (bowser.invuln > 0 || !bowser.alive) return;
        bowser.hp -= playerDamage; bowser.invuln = 70; bowser.hitTimer = 15;
        if (bowser.hp <= 0) {
            bowser.alive = false; bowser.active = false; score += 500 * bossCount; minions.clear();
            javax.swing.Timer t = new javax.swing.Timer(800, e -> {
                if (screenState == ScreenState.PLAYING && !bowser.active) { mario.present = true; resetMario(); }
                ((javax.swing.Timer)e.getSource()).stop();
            });
            t.setRepeats(false); t.start();
        }
    }
    void damageNintendo() {
        if (nintendo.invuln > 0 || !nintendo.alive) return;
        nintendo.hp -= playerDamage; nintendo.invuln = 45; nintendo.hitTimer = 15;
        if (nintendo.hp <= 0) { if (nintendo.phase == 1) enterPhase2(); else triggerVictory(); }
    }
    void resetMario() {
        if (mishaMode) mario.x = 40;
        else {
            double minD = 250, nx; int att = 0;
            do { nx = 60 + Math.random() * (W - 120); att++; } while (Math.abs(nx - player.x) < minD && att < 20);
            mario.x = nx;
        }
        mario.y = GROUND - mario.h; mario.vy = 0; mario.onGround = true; mario.platform = null; mario.dir = 1;
        double bs = 1.5 + Math.min(mario.deaths * 0.012, 1.4) + Math.min(upgradeLevel * 0.1, 1.5);
        mario.speed = Math.max(1.0, bs + (Math.random() * 2 - 1) * mario.speedVariance);
        mario.speedTimer = 60 + (int)(Math.random() * 120);
        mario.alive = true; mario.hitTimer = 0;
        mario.fireCooldown = 60; mario.jumpCooldown = 50; mario.bombCooldown = 90;
        if (mario.deaths >= 3 || svobodaMode) mario.fireMode = true;
        if (svobodaMode && mario.deaths >= 5) mario.raccoonMode = true;
    }
    void spawnBowser() {
        bossCount++;
        bowser.active = true; bowser.alive = true;
        if (mishaMode) { bowser.x = 40; bowser.dir = 1; }
        else {
            double minD = 300, nx; int att = 0;
            do { nx = 50 + Math.random() * (W - bowser.w - 100); att++; }
            while (Math.abs(nx + bowser.w/2.0 - (player.x + player.w/2.0)) < minD && att < 20);
            bowser.x = nx;
            bowser.dir = (player.x + player.w/2.0) > (bowser.x + bowser.w/2.0) ? 1 : -1;
        }
        bowser.y = GROUND - bowser.h;
        bowser.maxHp = 2 + bossCount + upgradeLevel; bowser.hp = bowser.maxHp;
        bowser.speed = 0.6 + bossCount * 0.2 + upgradeLevel * 0.05;
        bowser.hitTimer = 0; bowser.invuln = 0; bowser.fireCooldown = 90;
        bowser.minionCooldown = svobodaMode ? 120 : 180;
        bowser.walkFrame = 0; bossBannerTimer = 150;
        mario.present = false; mario.alive = false;
    }
    void spawnNintendo() {
        nintendo.active = true; nintendo.alive = true; nintendo.phase = 1;
        nintendo.hp = 20 + upgradeLevel * 2; nintendo.maxHp = 20 + upgradeLevel * 2;
        nintendo.hitTimer = 0; nintendo.invuln = 0; nintendo.walkFrame = 0;
        nintendo.throwCooldown = 120; nintendo.lawsuitCooldown = 90; nintendo.bulletCooldown = 150;
        W = 2400; H = 1350; GROUND = H - 60;
        nintendo.x = W / 2.0 - nintendo.w / 2.0; nintendo.y = 200;
        nintendo.vx = 3; nintendo.vy = 1.8;
        player.x = W / 2.0 - player.w / 2.0; player.y = GROUND - player.h;
        player.vy = 0; player.vx = 0; player.onGround = true; player.platform = null;
        mario.present = false; mario.alive = false; bowser.active = false; bowser.alive = false;
        minions.clear(); fireballs.clear(); enemyProjs.clear();
        playerBullets.clear(); bombs.clear(); particles.clear();
        initPlatformsNintendo();
        nintendoBannerTimer = 180; nintendoLightCooldown = 120; phase2BannerTimer = 0;
    }
    void enterPhase2() {
        nintendo.phase = 2;
        nintendo.hp = 25 + upgradeLevel * 3; nintendo.maxHp = 25 + upgradeLevel * 3;
        nintendo.vx *= 1.8; nintendo.vy *= 1.8;
        nintendo.throwCooldown = 60; nintendo.lawsuitCooldown = 45; nintendo.bulletCooldown = 150;
        nintendo.invuln = 120; phase2BannerTimer = 200;
        minions.clear(); enemyProjs.clear(); fireballs.clear();
    }
    void spawnMinionFromNintendo() {
        Minion m = new Minion();
        m.x = nintendo.x + nintendo.w / 2.0 - m.w / 2.0;
        m.y = nintendo.y + nintendo.h * 0.7;
        m.baseY = m.y; m.vx = (Math.random() - 0.5) * 6;
        m.phase = Math.random() * Math.PI * 2;
        m.amplitude = 40 + Math.random() * 80;
        m.camo = svobodaMode; minions.add(m);
    }
    void spawnMinionFromBowser() {
        Minion m = new Minion();
        m.x = bowser.x + bowser.w / 2.0 - m.w / 2.0;
        m.y = bowser.y + bowser.h * 0.5;
        m.baseY = Math.max(80, m.y - 100);
        m.vx = (Math.random() < 0.5 ? -1 : 1) * (2 + Math.random() * 2);
        m.phase = Math.random() * Math.PI * 2;
        m.amplitude = 30 + Math.random() * 40;
        m.camo = true; minions.add(m);
    }
    void updateNintendo() {
        if (!nintendo.active || !nintendo.alive) return;
        if (nintendo.invuln > 0) nintendo.invuln--;
        if (nintendo.hitTimer > 0) nintendo.hitTimer--;
        if (mishaMode) return;
        nintendo.x += nintendo.vx; nintendo.y += nintendo.vy; nintendo.walkFrame += 0.08;
        if (nintendo.x < 20) { nintendo.x = 20; nintendo.vx = Math.abs(nintendo.vx); }
        if (nintendo.x + nintendo.w > W - 20) { nintendo.x = W - nintendo.w - 20; nintendo.vx = -Math.abs(nintendo.vx); }
        if (nintendo.y < 80) { nintendo.y = 80; nintendo.vy = Math.abs(nintendo.vy); }
        if (nintendo.y + nintendo.h > GROUND - 100) { nintendo.y = GROUND - nintendo.h - 100; nintendo.vy = -Math.abs(nintendo.vy); }
        nintendo.throwCooldown--;
        if (nintendo.throwCooldown <= 0) {
            spawnMinionFromNintendo();
            if (nintendo.phase == 2) { if (Math.random() < 0.4) spawnMinionFromNintendo(); nintendo.throwCooldown = 55 + (int)(Math.random() * 55); }
            else nintendo.throwCooldown = 90 + (int)(Math.random() * 80);
        }
        if (svobodaMode) {
            nintendo.lawsuitCooldown--;
            if (nintendo.lawsuitCooldown <= 0) { spawnContract(); nintendo.lawsuitCooldown = 60 + (int)(Math.random() * 50); }
            if (nintendo.phase == 2) {
                nintendo.bulletCooldown--;
                if (nintendo.bulletCooldown <= 0) { spawnRicochetBullet(); nintendo.bulletCooldown = 150; }
            }
        } else if (nintendo.phase == 2) {
            nintendo.lawsuitCooldown--;
            if (nintendo.lawsuitCooldown <= 0) { spawnContract(); nintendo.lawsuitCooldown = 70 + (int)(Math.random() * 70); }
        }
    }
    void updateNintendoPlatforms() {
        if (!nintendo.active || mishaMode) return;
        for (Platform p : platforms) { if (p.lit) { p.litTimer--; if (p.litTimer <= 0) { p.lit = false; p.litTimer = 0; } } }
        nintendoLightCooldown--;
        if (nintendoLightCooldown <= 0) {
            int lit = 0; for (Platform p : platforms) if (p.lit) lit++;
            if (lit < 2) {
                List<Platform> unlit = new ArrayList<>();
                for (Platform p : platforms) if (!p.lit) unlit.add(p);
                if (!unlit.isEmpty()) { Platform p = unlit.get((int)(Math.random() * unlit.size())); p.lit = true; p.litTimer = 120; }
            }
            nintendoLightCooldown = (nintendo.phase == 2 ? 60 : 90) + (int)(Math.random() * 90);
        }
    }
    void updateBowser() {
        if (!bowser.active || !bowser.alive) return;
        if (bowser.invuln > 0) bowser.invuln--;
        if (bowser.hitTimer > 0) bowser.hitTimer--;
        if (mishaMode) return;
        bowser.x += bowser.speed * bowser.dir;
        if (bowser.x <= 0) { bowser.x = 0; bowser.dir = 1; }
        if (bowser.x + bowser.w >= W) { bowser.x = W - bowser.w; bowser.dir = -1; }
        bowser.walkFrame += 0.1;
        bowser.fireCooldown--;
        if (bowser.fireCooldown <= 0) {
            bowserShoot();
            bowser.fireCooldown = Math.max(60, 130 - bossCount * 10 - upgradeLevel * 5) + (int)(Math.random() * 30);
        }
        if (svobodaMode) {
            bowser.minionCooldown--;
            if (bowser.minionCooldown <= 0) { spawnMinionFromBowser(); bowser.minionCooldown = 150 + (int)(Math.random() * 60); }
        }
    }
    void updateMinions() {
        for (Minion m : minions) {
            if (!m.alive) continue;
            if (!mishaMode) {
                m.walkFrame += 0.15; m.x += m.vx; m.phase += 0.05;
                m.y = m.baseY + Math.sin(m.phase) * m.amplitude;
                if (m.vx > 0 && m.x > W + 60) m.x = -40;
                else if (m.vx < 0 && m.x < -60) m.x = W + 40;
            }
            if (player.invuln == 0) {
                double dx = (player.x + player.w/2.0) - (m.x + m.w/2.0);
                double dy = (player.y + player.h/2.0) - (m.y + m.h/2.0);
                if (Math.sqrt(dx*dx + dy*dy) < 35) hitPlayer();
            }
        }
    }
    void startGame() {
        screenState = ScreenState.PLAYING;
        W = 800; H = 450; GROUND = H - 60; updateButtonRects();
        score = 0; lives = 3;
        player.x = 150; player.y = GROUND - player.h;
        player.vy = 0; player.vx = 0; player.invuln = 0; player.platform = null;
        player.shield = false; player.shieldFlash = 0; player.comboStreak = 0;
        player.walkFrame = 0; player.facing = 1;
        particles.clear(); fireballs.clear(); platforms.clear();
        minions.clear(); enemyProjs.clear(); playerBullets.clear(); bombs.clear();
        combo = 0;
        mario.deaths = 0; mario.fireMode = false; mario.raccoonMode = false;
        mario.speed = mario.baseSpeed; mario.vy = 0; mario.jumpCooldown = 50; mario.platform = null;
        mario.present = true;
        bowser.active = false; bowser.alive = false;
        nintendo.active = false; nintendo.alive = false;
        nintendo.hp = 20; nintendo.maxHp = 20; nintendo.phase = 1;
        bossCount = 0;
        bossBannerTimer = 0; shieldBannerTimer = 0;
        nintendoBannerTimer = 0; phase2BannerTimer = 0;
        nintendoLightCooldown = 0; victoryStartTime = 0;
        mousePressed = false; shootCooldown = 0;
        currentMoveSpeed = 5; currentJumpForce = -14;
        playerDamage = 1; playerFireCooldown = 120;
        playerMultiShot = 1; playerPiercing = 0; playerBulletSpeed = 14;
        playerMaxLives = 3; upgradeLevel = 0;
        upgradeCounts = new int[10]; currentUpgradeChoices.clear();
        resetMario();
        if (svobodaMode) mario.fireMode = true;
    }
    void checkHit() {
        if (nintendo.active && nintendo.alive && player.invuln == 0 && player.vy > 2) {
            double pB = player.y + player.h, pC = player.x + player.w / 2.0;
            if (pC > nintendo.x - 6 && pC < nintendo.x + nintendo.w + 6 &&
                pB < nintendo.y + nintendo.h * 0.5 && pB > nintendo.y - 15 && nintendo.invuln == 0) { player.vy = -14; damageNintendo(); }
        }
        if (bowser.active && bowser.alive && player.invuln == 0 && player.vy > 2) {
            double pB = player.y + player.h, pC = player.x + player.w / 2.0;
            if (pC > bowser.x - 6 && pC < bowser.x + bowser.w + 6 &&
                pB < bowser.y + bowser.h * 0.5 && pB > bowser.y - 12 && bowser.invuln == 0) { player.vy = -13; damageBowser(); }
        }
        if (!mario.present || !mario.alive || player.invuln > 0) return;
        double pB = player.y + player.h, pC = player.x + player.w / 2.0;
        boolean ox = pC > mario.x - 8 && pC < mario.x + mario.w + 8;
        boolean falling = player.vy > 2;
        boolean above = pB < mario.y + mario.h * 0.6 && pB > mario.y - 15;
        if (ox && falling && above) { player.vy = -12; killMario(); }
        else if (ox && pB > mario.y + 5 && player.y < mario.y + mario.h && !falling) {
            if (mario.hitTimer == 0) { hitPlayer(); mario.hitTimer = 60; }
        }
    }
    void triggerVictory() {
        nintendo.alive = false; nintendo.active = false;
        score += 10000; best = Math.max(best, score);
        addScoreToLeaderboard(currentMode, currentPlayerName, score);
        W = 800; H = 450; GROUND = H - 60; updateButtonRects();
        screenState = ScreenState.VICTORY;
        victoryStartTime = System.currentTimeMillis();
        mario.present = false;
        fireballs.clear(); minions.clear(); enemyProjs.clear();
        playerBullets.clear(); bombs.clear(); particles.clear();
    }
    List<Upgrade> rollUpgrades() {
        List<Upgrade> pool = new ArrayList<>();
        if (playerFireCooldown > 25) { int r = 20 + upgradeCounts[0] * 5; pool.add(new Upgrade(0, "Скорострельность", "-" + r + " кд", new Color(255, 180, 60))); }
        int dmgA = 1 + upgradeCounts[1];
        pool.add(new Upgrade(1, "Урон +" + dmgA, "Пули бьют сильнее", new Color(255, 80, 80)));
        double spdA = 0.8 + upgradeCounts[2] * 0.3;
        pool.add(new Upgrade(2, "Скорость +" + String.format("%.1f", spdA), "Быстрее", new Color(80, 200, 255)));
        double jpA = 2.5 + upgradeCounts[3] * 1.2;
        pool.add(new Upgrade(3, "Прыжок +" + String.format("%.1f", jpA), "Выше", new Color(160, 100, 255)));
        pool.add(new Upgrade(4, "+1 жизнь", "Больше HP", new Color(255, 100, 150)));
        if (playerMultiShot < 4) pool.add(new Upgrade(5, "Мультивыстрел", "+1 пуля", new Color(255, 220, 60)));
        if (playerPiercing < 3) pool.add(new Upgrade(6, "Пробивание", "Пробивает", new Color(180, 220, 100)));
        if (!player.shield) pool.add(new Upgrade(7, "Щит", "1 удар", new Color(100, 220, 220)));
        double bsA = 2 + upgradeCounts[8];
        pool.add(new Upgrade(8, "Скорость пуль +" + String.format("%.0f", bsA), "Быстрее", new Color(255, 150, 220)));
        Collections.shuffle(pool);
        return new ArrayList<>(pool.subList(0, Math.min(3, pool.size())));
    }
    void applyUpgrade(Upgrade up) {
        switch (up.id) {
            case 0: playerFireCooldown = Math.max(25, playerFireCooldown - (20 + upgradeCounts[0] * 5)); upgradeCounts[0]++; break;
            case 1: playerDamage += 1 + upgradeCounts[1]; upgradeCounts[1]++; break;
            case 2: currentMoveSpeed += 0.8 + upgradeCounts[2] * 0.3; upgradeCounts[2]++; break;
            case 3: currentJumpForce -= (2.5 + upgradeCounts[3] * 1.2); upgradeCounts[3]++; break;
            case 4: playerMaxLives++; lives++; upgradeCounts[4]++; break;
            case 5: playerMultiShot++; upgradeCounts[5]++; break;
            case 6: playerPiercing++; upgradeCounts[6]++; break;
            case 7: player.shield = true; player.shieldFlash = 30; upgradeCounts[7]++; break;
            case 8: playerBulletSpeed += 2 + upgradeCounts[8]; upgradeCounts[8]++; break;
        }
        upgradeLevel++; cameraShake = 8;
    }
    void selectUpgrade(int idx) {
        if (idx < 0 || idx >= currentUpgradeChoices.size()) return;
        applyUpgrade(currentUpgradeChoices.get(idx));
        currentUpgradeChoices.clear();
        screenState = ScreenState.PLAYING;
        if (!mario.alive) resetMario();
    }

    // ==================== UPDATE BUTTONS ====================
    void updateButtonRects() {
        mishaToggleRect.setBounds(W/2 - 170, 148, 340, 32);
        svobodaToggleRect.setBounds(W/2 - 170, 186, 340, 32);
        multiplayerBtn.setBounds(W/2 - 170, 224, 340, 36);
        leaderboardBtn.setBounds(W - 190, 10, 180, 30);
        titleNameField.setBounds(W/2 - 170, 108, 340, 32);
        settingsBtn.setBounds(W/2 - 170, 268, 340, 32);
        restartBtnRect.setBounds(W/2 - 180, 185, 360, 50);
        menuBtnRect.setBounds(W/2 - 180, 245, 360, 50);
        buyBtnRect.setBounds(W/2 - 180, 305, 360, 50);
        leaderboardBackBtn.setBounds(30, H - 55, 140, 40);
        for (int i = 0; i < 4; i++) leaderboardTabRects[i].setBounds(60 + i * 180, 60, 160, 40);
        settingsBackBtn.setBounds(30, H - 55, 140, 40);
        settingsResetBtn.setBounds(W - 190, H - 55, 160, 40);
        for (int i = 0; i < 3; i++) settingsTabRects[i].setBounds(60 + i * 220, 60, 200, 40);
        pvpP1NameRect.setBounds(60, 160, 280, 45);
        pvpP2NameRect.setBounds(W - 60 - 280, 160, 280, 45);
        for (int i = 0; i < 5; i++) {
            pvpP1ColorRects[i].setBounds(80 + i * 50, 220, 40, 40);
            pvpP2ColorRects[i].setBounds(W - 60 - 280 + 20 + i * 50, 220, 40, 40);
        }
        pvpStartBtnRect.setBounds(W/2 - 150, 330, 300, 50);
        lanIpField.setBounds(W/2 - 200, 220, 400, 50);
        lanIpOkBtn.setBounds(W/2 - 150, 290, 300, 50);
        lanStartBtn.setBounds(W/2 - 150, H - 90, 300, 50);
        lanCancelBtn.setBounds(30, H - 55, 140, 40);
        mpLocalBtn.setBounds(W/2 - 220, 150, 440, 50);
        mpLanHostBtn.setBounds(W/2 - 220, 210, 440, 50);
        mpLanJoinBtn.setBounds(W/2 - 220, 270, 440, 50);
        mpLbHostBtn.setBounds(W/2 - 220, 330, 440, 44);
        mpLbSyncBtn.setBounds(W/2 - 220, 384, 440, 44);
        mpBackBtn.setBounds(30, H - 55, 140, 40);
        String[] actions = SETTINGS_TABS[settingsTab];
        for (int i = 0; i < actions.length; i++) settingsKeyBtns[i].setBounds(W/2 + 20, 160 + i * 50, 200, 40);
    }
    void returnToTitle() {
        if (lanHost != null) { lanHost.stop(); lanHost = null; }
        if (lanClient != null) { lanClient.stop(); lanClient = null; }
        lanPlayers.clear(); lanBullets.clear();
        pvpPaused = false; pvpHoldExitTimer = 0;
        titleNameFocus = false; waitingForKey = null;
        keys.clear(); mousePressed = false;
        screenState = ScreenState.TITLE;
        titleTime = 0;
        W = 800; H = 450; GROUND = H - 60;
        updateButtonRects();
    }

    @Override public void actionPerformed(ActionEvent e) { update(); repaint(); }

    void update() {
        time++;
        if (lanStatusTimer > 0) lanStatusTimer--;
        if (screenState == ScreenState.PVP_NAME_INPUT) return;
        if (screenState == ScreenState.PVP_PLAYING) { updatePvp(); return; }
        if (screenState == ScreenState.LAN_PVP_PLAYING) {
            if (lanHost != null) updateLanHost();
            else if (lanClient != null) updateLanClient();
            return;
        }
        if (screenState == ScreenState.PVP_RESULT) {
            for (Particle p : particles) { p.x += p.vx; p.y += p.vy; p.vy += 0.2; p.life--; }
            particles.removeIf(p -> p.life <= 0); return;
        }
        if (screenState == ScreenState.SETTINGS || screenState == ScreenState.LEADERBOARD ||
            screenState == ScreenState.LAN_IP_INPUT || screenState == ScreenState.LAN_HOST_LOBBY ||
            screenState == ScreenState.MULTIPLAYER_MENU) return;
        if (screenState == ScreenState.VICTORY) {
            if (System.currentTimeMillis() - victoryStartTime >= 7000) System.exit(0);
            if (Math.random() < 0.5) particles.add(new Particle(Math.random() * W, -20, (Math.random() - 0.5) * 2,
                2 + Math.random() * 3, 200, VICTORY_COLORS[(int)(Math.random() * VICTORY_COLORS.length)], 3 + Math.random() * 4));
            for (Particle p : particles) { p.x += p.vx; p.y += p.vy; p.vy += 0.1; p.life--; }
            particles.removeIf(p -> p.life <= 0); return;
        }
        if (screenState == ScreenState.TITLE) {
            titleTime++;
            if (titleTime % 8 == 0) particles.add(new Particle(Math.random() * W, H + 20, (Math.random() - 0.5) * 0.5,
                -1 - Math.random() * 1.5, 120, VICTORY_COLORS[(int)(Math.random() * VICTORY_COLORS.length)], 2 + Math.random() * 3));
            for (Particle p : particles) { p.x += p.vx; p.y += p.vy; p.life--; }
            particles.removeIf(p -> p.life <= 0); return;
        }
        if (screenState == ScreenState.PAUSED) return;
        if (screenState == ScreenState.UPGRADE_SELECT) return;
        if (screenState == ScreenState.GAME_OVER) {
            for (Particle p : particles) { p.x += p.vx; p.y += p.vy; p.vy += 0.2; p.life--; }
            particles.removeIf(p -> p.life <= 0); return;
        }
        if (bossBannerTimer > 0) bossBannerTimer--;
        if (shieldBannerTimer > 0) shieldBannerTimer--;
        if (nintendoBannerTimer > 0) nintendoBannerTimer--;
        if (phase2BannerTimer > 0) phase2BannerTimer--;

        boolean pLeft = isPressed("player.left") || keys.contains(KeyEvent.VK_A);
        boolean pRight = isPressed("player.right") || keys.contains(KeyEvent.VK_D);
        if (pLeft) { player.vx = -currentMoveSpeed; player.facing = -1; }
        else if (pRight) { player.vx = currentMoveSpeed; player.facing = 1; }
        else player.vx *= 0.8;
        if (Math.abs(player.vx) > 0.5) player.walkFrame += 0.22;

        boolean pJump = isPressed("player.jump") || keys.contains(KeyEvent.VK_UP) || keys.contains(KeyEvent.VK_W);
        if (pJump && player.jumps < 2) {
            player.vy = currentJumpForce; player.onGround = false; player.jumps++; player.platform = null;
            for (Map.Entry<String, Integer> e : keyBindings.entrySet())
                if (e.getKey().startsWith("player.")) keys.remove(e.getValue());
            keys.remove(KeyEvent.VK_UP); keys.remove(KeyEvent.VK_W); keys.remove(KeyEvent.VK_SPACE);
        }
        if (player.jumps == 1 && !player.onGround && pJump) {
            player.vy = currentJumpForce * 0.9; player.jumps = 2; player.platform = null;
            for (Map.Entry<String, Integer> e : keyBindings.entrySet())
                if (e.getKey().startsWith("player.")) keys.remove(e.getValue());
            keys.remove(KeyEvent.VK_UP); keys.remove(KeyEvent.VK_W); keys.remove(KeyEvent.VK_SPACE);
        }

        double prevY = player.y;
        player.x += player.vx; player.vy += GRAVITY; player.y += player.vy;
        if (player.invuln > 0) player.invuln--;
        if (player.shieldFlash > 0) player.shieldFlash--;
        if (player.x < 0) player.x = 0;
        if (player.x + player.w > W) player.x = W - player.w;
        Platform lp = null;
        if (player.vy > 0) lp = checkPlatformLanding(prevY, player.y, player.x, player.w, player.h, player.vy);
        if (player.y + player.h >= GROUND) {
            player.y = GROUND - player.h; player.vy = 0; player.onGround = true; player.jumps = 0; player.platform = null;
        } else if (lp != null) {
            player.y = lp.y - player.h; player.vy = 0; player.onGround = true; player.jumps = 0; player.platform = lp;
        } else {
            if (player.platform != null && !isStandingOnPlatform(player.platform, player.x, player.w, player.y, player.h)) {
                player.platform = null; player.onGround = false;
            } else if (player.platform == null) player.onGround = false;
            else player.onGround = true;
        }
        if (player.platform != null && player.platform.lit && player.invuln == 0 && !mishaMode) hitPlayer();
        if (player.squash > 0) player.squash--;

        if (svobodaMode) {
            shootCooldown--;
            if (mousePressed && shootCooldown <= 0) { spawnPlayerBullets(); shootCooldown = playerFireCooldown; }
        }

        if (mario.present && mario.alive) {
            if (!mishaMode) {
                mario.x += mario.speed * mario.dir;
                if (mario.x <= 0) { mario.x = 0; mario.dir = 1; }
                if (mario.x + mario.w >= W) { mario.x = W - mario.w; mario.dir = -1; }
                mario.walkFrame += 0.15;
                mario.speedTimer--;
                if (mario.speedTimer <= 0) {
                    double bs = 1.5 + Math.min(mario.deaths * 0.012, 1.4) + Math.min(upgradeLevel * 0.1, 1.5);
                    mario.speed = Math.max(1.0, bs + (Math.random() * 2 - 1) * mario.speedVariance);
                    mario.speedTimer = 90 + (int)(Math.random() * 150);
                }
                int jStart = svobodaMode ? 3 : 7;
                if (mario.deaths >= jStart && mario.onGround) {
                    if (mario.jumpCooldown > 0) mario.jumpCooldown--;
                    else {
                        double jp = 10 + Math.random() * 4 + Math.min((mario.deaths - jStart) * 0.1, 2);
                        if (svobodaMode) jp *= 1.5;
                        mario.vy = -jp; mario.onGround = false; mario.platform = null; mario.jumpAnim = 8;
                        int baseCd = Math.max(12, 40 - (mario.deaths - jStart) * 3);
                        if (svobodaMode) baseCd = (int)(baseCd * 0.5);
                        mario.jumpCooldown = baseCd + (int)(Math.random() * 12);
                    }
                }
                if (mario.fireMode) {
                    if (mario.fireCooldown > 0) mario.fireCooldown--;
                    else { marioShoot(); mario.fireCooldown = Math.max(30, 100 - Math.min(mario.deaths * 4, 50) - upgradeLevel * 3); }
                }
                if (mario.raccoonMode && svobodaMode) {
                    mario.bombCooldown--;
                    if (mario.bombCooldown <= 0) { spawnBomb(); mario.bombCooldown = 90; }
                }
            }
            if (!mario.onGround) {
                double pmy = mario.y;
                mario.vy += GRAVITY * 0.85;
                if (mario.raccoonMode && mario.vy > 3) mario.vy = 3;
                mario.y += mario.vy;
                Platform mp = null;
                if (mario.vy > 0) mp = checkPlatformLanding(pmy, mario.y, mario.x, mario.w, mario.h, mario.vy);
                if (mp != null) { mario.y = mp.y - mario.h; mario.vy = 0; mario.onGround = true; mario.platform = mp; }
                else if (mario.y + mario.h >= GROUND) { mario.y = GROUND - mario.h; mario.vy = 0; mario.onGround = true; mario.platform = null; if (mario.jumpCooldown < 10) mario.jumpCooldown = 10; }
            } else if (mario.platform != null) {
                if (!isStandingOnPlatform(mario.platform, mario.x, mario.w, mario.y, mario.h)) { mario.platform = null; mario.onGround = false; }
            }
            if (mario.jumpAnim > 0) mario.jumpAnim--;
        } else if (mario.present && !mario.alive) {
            mario.hitTimer--;
            mario.y += 8;
            if (mario.y > H) { mario.alive = true; mario.y = GROUND - mario.h; }
        }
        if (mario.hitTimer > 0) mario.hitTimer--;

        updateBowser(); updateNintendo(); updateNintendoPlatforms();
        updateMinions(); updateFireballs(); updatePlayerBullets(); updateBombs(); updateEnemyProjs();
        checkHit();
        if (comboTimer > 0) comboTimer--;
        else combo = 0;
        for (Particle p : particles) { p.x += p.vx; p.y += p.vy; p.vy += 0.3; p.vx *= 0.98; p.life--; }
        particles.removeIf(p -> p.life <= 0);
        if (cameraShake > 0) cameraShake *= 0.85;
    }

    int toLogicalX(int px) { return viewScale > 0 ? (int)((px - viewOffsetX) / viewScale) : px; }
    int toLogicalY(int py) { return viewScale > 0 ? (int)((py - viewOffsetY) / viewScale) : py; }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g;
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        int screenW = getWidth(), screenH = getHeight();
        if (screenW <= 0 || screenH <= 0) return;
        g2.setColor(Color.BLACK); g2.fillRect(0, 0, screenW, screenH);
        double sx = (double) screenW / W, sy = (double) screenH / H;
        viewScale = Math.min(sx, sy);
        viewOffsetX = (screenW - W * viewScale) / 2.0;
        viewOffsetY = (screenH - H * viewScale) / 2.0;
        AffineTransform old = g2.getTransform();
        g2.translate(viewOffsetX, viewOffsetY);
        g2.scale(viewScale, viewScale);
        g2.clipRect(0, 0, W, H);

        if (screenState == ScreenState.TITLE) drawTitleScreen(g2);
        else if (screenState == ScreenState.MULTIPLAYER_MENU) drawMultiplayerMenu(g2);
        else if (screenState == ScreenState.SETTINGS) drawSettings(g2);
        else if (screenState == ScreenState.LEADERBOARD) drawLeaderboard(g2);
        else if (screenState == ScreenState.VICTORY) drawVictoryScreen(g2);
        else if (screenState == ScreenState.PVP_NAME_INPUT) drawPvpNameInput(g2);
        else if (screenState == ScreenState.PVP_PLAYING) { drawPvpWorld(g2); drawPvpHud(g2); }
        else if (screenState == ScreenState.PVP_RESULT) drawPvpResult(g2);
        else if (screenState == ScreenState.LAN_IP_INPUT) drawLanIpInput(g2);
        else if (screenState == ScreenState.LAN_HOST_LOBBY) drawLanHostLobby(g2);
        else if (screenState == ScreenState.LAN_PVP_PLAYING) { drawLanPvpWorld(g2); drawLanPvpHud(g2); }
        else if (screenState == ScreenState.GAME_OVER) { drawGameScene(g2); drawGameOverScreen(g2); }
        else if (screenState == ScreenState.PAUSED) { drawGameScene(g2); drawPauseScreen(g2); }
        else if (screenState == ScreenState.UPGRADE_SELECT) { drawGameScene(g2); drawUpgradeSelection(g2); }
        else { drawGameScene(g2); drawHUD(g2); }
        g2.setTransform(old);
    }

    // ==================== DRAWING ====================
    void drawGameScene(Graphics2D g) {
        Graphics2D g2 = (Graphics2D) g.create();
        if (cameraShake > 0.5) g2.translate((Math.random() - 0.5) * cameraShake, (Math.random() - 0.5) * cameraShake);
        drawBackground(g2);
        drawPlatforms(g2);
        if (nintendo.active && nintendo.alive) { if (svobodaMode) drawCommissariat(g2); else drawNintendo(g2); }
        if (bowser.active && bowser.alive) drawBowser(g2);
        for (Minion m : minions) drawMinion(g2, m);
        for (EnemyProjectile p : enemyProjs) drawEnemyProj(g2, p);
        for (Bomb b : bombs) drawBomb(g2, b);
        if (mario.present && (mario.alive || mario.y < H)) drawMario(g2, mario);
        drawFireballs(g2);
        for (PlayerBullet b : playerBullets) drawPlayerBullet(g2, b);
        drawShieldEffect(g2);
        drawMushroom(g2);
        if (svobodaMode && (screenState == ScreenState.PLAYING || screenState == ScreenState.PAUSED)) drawRifle(g2);
        for (Particle p : particles) {
            float a = (float) p.life / p.maxLife;
            g2.setColor(rgba(p.color.getRed(), p.color.getGreen(), p.color.getBlue(), a));
            g2.fillRect((int)(p.x - p.size/2), (int)(p.y - p.size/2), (int)p.size, (int)p.size);
        }
        if (combo > 1 && comboTimer > 0) {
            g2.setColor(rgba(255, 215, 0, Math.min(1, comboTimer / 30.0)));
            g2.setFont(new Font("SansSerif", Font.BOLD, 18));
            drawCentered(g2, "COMBO x" + combo + "!", W/2, 60);
        }
        if (svobodaMode && screenState == ScreenState.PLAYING) drawCrosshair(g2);
        g2.dispose();
    }
    void drawCrosshair(Graphics2D g) {
        boolean ready = shootCooldown <= 0;
        g.setColor(ready ? new Color(255, 255, 255, 220) : new Color(160, 160, 160, 180));
        g.setStroke(new BasicStroke(2));
        g.drawOval(mouseX - 15, mouseY - 15, 30, 30);
        g.drawLine(mouseX - 22, mouseY, mouseX - 8, mouseY);
        g.drawLine(mouseX + 8, mouseY, mouseX + 22, mouseY);
        g.drawLine(mouseX, mouseY - 22, mouseX, mouseY - 8);
        g.drawLine(mouseX, mouseY + 8, mouseX, mouseY + 22);
        if (!ready) {
            double prog = 1.0 - (shootCooldown / (double) playerFireCooldown);
            g.setColor(new Color(255, 200, 100, 220)); g.setStroke(new BasicStroke(3));
            g.drawArc(mouseX - 20, mouseY - 20, 40, 40, 90, -(int)(prog * 360));
        }
        g.setStroke(STROKE_THIN);
    }
    void drawRifle(Graphics2D g) {
        double px = player.x + player.w/2.0, py = player.y + player.h/2.0;
        double ang = Math.atan2(mouseY - py, mouseX - px);
        Graphics2D g2 = (Graphics2D) g.create();
        g2.translate(px, py); g2.rotate(ang);
        g2.setColor(new Color(60, 40, 25)); g2.fillRect(0, -4, 34, 8);
        g2.setColor(new Color(30, 25, 20)); g2.fillRect(30, -5, 6, 10);
        g2.dispose();
    }
    void drawBackground(Graphics2D g) {
        GradientPaint grad = new GradientPaint(0, 0, new Color(135, 206, 235), 0, GROUND, new Color(152, 217, 130));
        g.setPaint(grad); g.fillRect(0, 0, W, H);
        int sunX = (int)(W * 0.85), sunY = (int)(H * 0.18);
        g.setColor(rgba(255, 230, 120, 40));
        for (int i = 0; i < 12; i++) {
            double a = i * Math.PI / 6 + time / 200.0;
            g.setStroke(new BasicStroke(6));
            g.drawLine(sunX, sunY, (int)(sunX + Math.cos(a) * 120), (int)(sunY + Math.sin(a) * 120));
        }
        g.setStroke(STROKE_THIN);
        g.setColor(new Color(255, 224, 102));
        g.fillOval(sunX - 45, sunY - 45, 90, 90);
        g.setColor(rgba(255, 240, 140, 100));
        g.fillOval(sunX - 55, sunY - 55, 110, 110);
        g.setColor(rgba(255, 255, 255, 0.9));
        drawCloud(g, (int)(W * 0.15), (int)(H * 0.2), 1);
        drawCloud(g, (int)(W * 0.5), (int)(H * 0.13), 0.8);
        drawCloud(g, (int)(W * 0.72), (int)(H * 0.3), 0.6);
        g.setColor(new Color(90, 143, 61)); g.fillRect(0, GROUND, W, H - GROUND);
        g.setColor(new Color(61, 107, 40));
        for (int x = 0; x < W; x += 40) { g.fillRect(x, GROUND + 15, 20, 8); g.fillRect(x + 20, GROUND + 35, 20, 8); }
        g.setColor(new Color(124, 179, 66)); g.fillRect(0, GROUND, W, 6);
    }
    void drawCloud(Graphics2D g, int x, int y, double s) {
        g.fill(new Arc2D.Double(x - 25*s, y - 25*s, 50*s, 50*s, 0, 360, Arc2D.PIE));
        g.fill(new Arc2D.Double(x, y - 10*s - 30*s, 60*s, 60*s, 0, 360, Arc2D.PIE));
        g.fill(new Arc2D.Double(x + 60*s - 25*s, y - 25*s, 50*s, 50*s, 0, 360, Arc2D.PIE));
        g.fill(new Arc2D.Double(x + 30*s - 22*s, y + 10*s - 22*s, 44*s, 44*s, 0, 360, Arc2D.PIE));
    }
    void drawPlatforms(Graphics2D g) {
        for (Platform p : platforms) {
            if (!p.active) continue;
            double bob = Math.sin(time / 40.0 + p.phase) * 3;
            int px = (int)p.x, py = (int)(p.y + bob);
            GradientPaint grad = new GradientPaint(0, py, new Color(77, 208, 225), 0, py + p.h, new Color(0, 121, 107));
            g.setPaint(grad); g.fillRect(px, py, p.w, p.h);
            g.setColor(new Color(0, 77, 64)); g.setStroke(STROKE_THIN); g.drawRect(px, py, p.w, p.h);
            if (p.lit) {
                double pulse = 0.5 + Math.sin(time / 3.0) * 0.5;
                g.setColor(new Color(255, 60, 0, (int)(pulse * 180)));
                g.fillRect(px, py, p.w, p.h);
                g.setColor(new Color(255, 100, 0)); g.setStroke(new BasicStroke(3));
                g.drawRect(px, py, p.w, p.h); g.setStroke(STROKE_THIN);
            }
        }
    }
    void drawMushroom(Graphics2D g) {
        double x = player.x, y = player.y;
        int w = player.w, h = player.h;
        Graphics2D g2 = (Graphics2D) g.create();
        if (player.invuln > 0 && (player.invuln / 4) % 2 == 0)
            g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.4f));
        double sq = player.squash > 0 ? 1 + player.squash * 0.03 : 1;
        double sh = h / sq, sy = y + (h - sh);
        if (player.platform == null) {
            g2.setColor(rgba(0, 0, 0, 0.25));
            g2.fillOval((int)(x + w/2.0 - w * 0.5), GROUND + 4 - 6, w, 12);
        }
        boolean moving = Math.abs(player.vx) > 0.5 && player.onGround;
        double legSwing = moving ? Math.sin(player.walkFrame) * 5 : 0;
        int footW = 9, footH = 10;
        int baseFootY = (int)(y + h - 4);
        g2.setStroke(new BasicStroke(1));
        g2.setColor(new Color(240, 225, 205));
        g2.fillRoundRect((int)(x + w * 0.22 - footW/2), baseFootY + (int)legSwing, footW, footH, 5, 5);
        g2.setColor(new Color(200, 175, 155));
        g2.drawRoundRect((int)(x + w * 0.22 - footW/2), baseFootY + (int)legSwing, footW, footH, 5, 5);
        g2.setColor(new Color(240, 225, 205));
        g2.fillRoundRect((int)(x + w * 0.78 - footW/2), baseFootY - (int)legSwing, footW, footH, 5, 5);
        g2.setColor(new Color(200, 175, 155));
        g2.drawRoundRect((int)(x + w * 0.78 - footW/2), baseFootY - (int)legSwing, footW, footH, 5, 5);
        GradientPaint stemGrad = new GradientPaint(
            (int)(x + w * 0.28), (int)(sy + sh * 0.45), new Color(255, 252, 245),
            (int)(x + w * 0.28), (int)(sy + sh), new Color(235, 218, 200));
        g2.setPaint(stemGrad);
        g2.fillRoundRect((int)(x + w * 0.28), (int)(sy + sh * 0.45), (int)(w * 0.44), (int)(sh * 0.55), 5, 5);
        g2.setColor(new Color(30, 30, 30));
        g2.fillOval((int)(x + w * 0.36 - 3), (int)(sy + sh * 0.63 - 3), 6, 6);
        g2.fillOval((int)(x + w * 0.64 - 3), (int)(sy + sh * 0.63 - 3), 6, 6);
        g2.setColor(Color.WHITE);
        g2.fillOval((int)(x + w * 0.36 - 1), (int)(sy + sh * 0.63 - 2), 2, 2);
        g2.fillOval((int)(x + w * 0.64 - 1), (int)(sy + sh * 0.63 - 2), 2, 2);
        g2.setColor(new Color(80, 60, 60));
        g2.setStroke(new BasicStroke(1.5f));
        g2.drawArc((int)(x + w/2.0 - 5), (int)(sy + sh * 0.7), 10, 6, 180 + 15, 180 - 30);
        g2.setColor(new Color(255, 200, 200, 180));
        g2.fillOval((int)(x + w * 0.31 - 3), (int)(sy + sh * 0.7), 6, 3);
        g2.fillOval((int)(x + w * 0.69 - 3), (int)(sy + sh * 0.7), 6, 3);
        GradientPaint capGrad = new GradientPaint(
            0, (int)(sy - sh * 0.1), new Color(255, 110, 140),
            0, (int)(sy + sh * 0.45), new Color(200, 45, 80));
        g2.setPaint(capGrad);
        g2.fill(new Arc2D.Double(x + w/2.0 - w * 0.58, sy + sh * 0.45 - sh * 0.5, w * 1.16, sh * 0.95, 0, 180, Arc2D.PIE));
        g2.setColor(new Color(170, 35, 65));
        g2.fillRect((int)(x + w * 0.05), (int)(sy + sh * 0.42), (int)(w * 0.9), (int)(sh * 0.08));
        g2.setColor(rgba(255, 255, 255, 100));
        g2.fillOval((int)(x + w * 0.35), (int)(sy + sh * 0.06), (int)(w * 0.28), (int)(sh * 0.1));
        g2.setColor(new Color(255, 255, 250));
        g2.fillOval((int)(x + w * 0.26 - 5), (int)(sy + sh * 0.25 - 5), 10, 10);
        g2.fillOval((int)(x + w * 0.52 - 4), (int)(sy + sh * 0.14 - 4), 9, 9);
        g2.fillOval((int)(x + w * 0.73 - 4), (int)(sy + sh * 0.3 - 4), 8, 8);
        g2.setColor(rgba(220, 220, 220, 200));
        g2.fillOval((int)(x + w * 0.26 - 3), (int)(sy + sh * 0.25 - 3), 6, 6);
        g2.dispose();
    }
    void drawMario(Graphics2D g, Mario m) {
        Graphics2D g2 = (Graphics2D) g.create();
        double x = m.x, y = m.y, w = m.w, h = m.h;
        if (!m.alive) {
            float a = Math.max(0, m.hitTimer / 30f);
            g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, a));
            g2.translate(x + w/2, y + h/2); g2.rotate(Math.PI / 2); g2.translate(-(x + w/2), -(y + h/2));
        }
        if (m.raccoonMode) {
            g2.setColor(new Color(120, 70, 40));
            g2.fillOval((int)(x - 14 + (m.dir > 0 ? 0 : w - 6)), (int)(y + h * 0.42), 22, 16);
            g2.setColor(new Color(180, 130, 90));
            g2.fillOval((int)(x - 10 + (m.dir > 0 ? 0 : w - 10)), (int)(y + h * 0.45), 16, 10);
        }
        if (m.fireMode && m.alive) {
            double pulse = 0.5 + Math.sin(time / 6.0) * 0.2;
            g2.setColor(rgba(255, 100, 0, pulse * 0.3));
            g2.fillOval((int)(x + w/2 - 45), (int)(y + h/2 - 45), 90, 90);
        }
        if (m.platform == null) {
            g2.setColor(rgba(0, 0, 0, 0.2));
            g2.fillOval((int)(x + w/2 - w/2.0 * 0.8), GROUND + 4 - 5, (int)(w * 0.8), 10);
        }
        boolean isJump = !m.onGround;
        double sqY = isJump ? 1.05 : (m.jumpAnim > 0 ? 0.92 : 1);
        double drawY = y, drawH = h * sqY;
        double legSwing = m.onGround ? Math.sin(m.walkFrame) * 4 : 0;
        double bodyBob = m.onGround ? Math.abs(Math.sin(m.walkFrame * 2)) * 1.5 : 0;
        drawY -= bodyBob;
        g2.setColor(new Color(26, 35, 126));
        g2.fillRoundRect((int)(x + 4), (int)(drawY + drawH - 12 + legSwing), 12, 12, 3, 3);
        g2.fillRoundRect((int)(x + w - 16), (int)(drawY + drawH - 12 - legSwing), 12, 12, 3, 3);
        g2.setColor(new Color(70, 45, 30));
        g2.fillRoundRect((int)(x + 1), (int)(drawY + drawH - 4 + legSwing), 18, 6, 3, 3);
        g2.fillRoundRect((int)(x + w - 19), (int)(drawY + drawH - 4 - legSwing), 18, 6, 3, 3);
        g2.setColor(new Color(110, 80, 55));
        g2.fillRoundRect((int)(x + 3), (int)(drawY + drawH - 4 + legSwing), 8, 2, 1, 1);
        g2.fillRoundRect((int)(x + w - 17), (int)(drawY + drawH - 4 - legSwing), 8, 2, 1, 1);
        GradientPaint grad = new GradientPaint(0, (int)(drawY + drawH * 0.4),
            m.fireMode ? new Color(230, 60, 60) : new Color(40, 130, 220),
            0, (int)(drawY + drawH * 0.9),
            m.fireMode ? new Color(180, 30, 30) : new Color(20, 80, 160));
        g2.setPaint(grad);
        g2.fillRoundRect((int)(x + 3), (int)(drawY + drawH * 0.4), (int)(w - 6), (int)(drawH * 0.55), 4, 4);
        g2.setColor(m.fireMode ? Color.WHITE : new Color(229, 57, 53));
        g2.fillRect((int)(x + 5), (int)(drawY + drawH * 0.38), 4, (int)(drawH * 0.22));
        g2.fillRect((int)(x + w - 9), (int)(drawY + drawH * 0.38), 4, (int)(drawH * 0.22));
        double armSwing = m.onGround ? Math.sin(m.walkFrame + Math.PI) * 5 : 0;
        g2.setColor(m.fireMode ? Color.WHITE : new Color(253, 216, 53));
        if (isJump) {
            g2.fillRoundRect((int)(x + 1), (int)(drawY + drawH * 0.35), 8, 14, 3, 3);
            g2.fillRoundRect((int)(x + w - 9), (int)(drawY + drawH * 0.35), 8, 14, 3, 3);
        } else {
            g2.fillRoundRect((int)(x + 1), (int)(drawY + drawH * 0.45 + armSwing), 8, 15, 3, 3);
            g2.fillRoundRect((int)(x + w - 9), (int)(drawY + drawH * 0.45 - armSwing), 8, 15, 3, 3);
        }
        g2.setColor(new Color(255, 245, 230));
        g2.fillOval((int)(x + 1), (int)(drawY + drawH * 0.55 + (isJump ? 0 : armSwing)), 8, 8);
        g2.fillOval((int)(x + w - 9), (int)(drawY + drawH * 0.55 - (isJump ? 0 : armSwing)), 8, 8);
        g2.setColor(m.fireMode ? new Color(255, 220, 60) : new Color(255, 214, 0));
        g2.fillOval((int)(x + w/2 - 2), (int)(drawY + drawH * 0.55), 4, 4);
        g2.fillOval((int)(x + w/2 - 2), (int)(drawY + drawH * 0.65), 4, 4);
        g2.setColor(m.fireMode ? Color.WHITE : new Color(229, 57, 53));
        g2.fillRect((int)(x + 3), (int)(drawY + drawH * 0.32), (int)(w - 6), (int)(drawH * 0.15));
        g2.setColor(new Color(253, 216, 53));
        g2.fillRoundRect((int)(x + 5), (int)(drawY + drawH * 0.08), (int)(w - 10), (int)(drawH * 0.3), 4, 4);
        GradientPaint capGrad = new GradientPaint(0, (int)(drawY + drawH * 0.05),
            m.fireMode ? new Color(255, 140, 30) : new Color(240, 70, 70),
            0, (int)(drawY + drawH * 0.22),
            m.fireMode ? new Color(200, 80, 0) : new Color(190, 40, 40));
        g2.setPaint(capGrad);
        g2.fill(new Arc2D.Double(x + w/2.0 - w * 0.45, drawY + drawH * 0.05, w * 0.9, drawH * 0.22, 0, 180, Arc2D.PIE));
        g2.setColor(m.fireMode ? new Color(200, 80, 0) : new Color(190, 40, 40));
        g2.fillRoundRect(m.dir > 0 ? (int)(x + w * 0.45) : (int)(x + w * 0.1), (int)(drawY + drawH * 0.13), (int)(w * 0.5), 5, 2, 2);
        g2.setColor(m.fireMode ? new Color(255, 220, 60) : Color.WHITE);
        g2.fillOval((int)(x + w/2 - 4), (int)(drawY + drawH * 0.1), 8, 8);
        g2.setColor(m.fireMode ? new Color(255, 100, 0) : new Color(220, 40, 40));
        g2.setFont(new Font("SansSerif", Font.BOLD, 6));
        FontMetrics fm = g2.getFontMetrics();
        String letter = m.fireMode ? "F" : "M";
        g2.drawString(letter, (int)(x + w/2 - fm.stringWidth(letter)/2), (int)(drawY + drawH * 0.15));
        g2.setColor(Color.WHITE);
        int eyeX = (int)(m.dir > 0 ? x + w * 0.55 : x + w * 0.3);
        g2.fillOval(eyeX, (int)(drawY + drawH * 0.19), 7, 7);
        g2.setColor(new Color(30, 30, 60));
        g2.fillOval(eyeX + (m.dir > 0 ? 3 : 2), (int)(drawY + drawH * 0.21), 3, 3);
        g2.setColor(new Color(70, 45, 30));
        g2.fillRoundRect(m.dir > 0 ? (int)(x + w * 0.5) : (int)(x + w * 0.15), (int)(drawY + drawH * 0.28), (int)(w * 0.35), 4, 2, 2);
        g2.setColor(new Color(249, 168, 37));
        int noseX = (int)(m.dir > 0 ? x + w * 0.72 : x + w * 0.28);
        g2.fillOval(noseX - 4, (int)(drawY + drawH * 0.24 - 3), 8, 6);
        if (m.raccoonMode) {
            g2.setColor(new Color(130, 80, 50));
            g2.fillOval((int)(x + w * 0.2), (int)(drawY - 6), 10, 14);
            g2.fillOval((int)(x + w * 0.65), (int)(drawY - 6), 10, 14);
            g2.setColor(new Color(200, 150, 110));
            g2.fillOval((int)(x + w * 0.22), (int)(drawY - 2), 6, 8);
            g2.fillOval((int)(x + w * 0.67), (int)(drawY - 2), 6, 8);
        }
        g2.dispose();
    }
    void drawBowser(Graphics2D g) {
        Bowser b = bowser;
        Graphics2D g2 = (Graphics2D) g.create();
        double x = b.x, y = b.y; int w = b.w, h = b.h;
        if (b.invuln > 0 && (b.invuln / 4) % 2 == 0)
            g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.55f));
        double pulse = 0.5 + Math.sin(time / 8.0) * 0.3;
        g2.setColor(rgba(255, 87, 34, pulse * 0.25));
        g2.fillOval((int)(x + w/2 - w * 0.85), (int)(y + h/2 - w * 0.85), (int)(w * 1.7), (int)(w * 1.7));
        g2.setColor(rgba(0, 0, 0, 0.25));
        g2.fillOval((int)(x + w/2 - w/2.0 * 0.9), GROUND + 4 - 6, (int)(w * 0.9), 12);
        double bodySway = b.alive ? Math.sin(b.walkFrame * 2) * 2 : 0;
        double drawY = y + bodySway;
        g2.setColor(new Color(46, 125, 50));
        double tailWag = Math.sin(b.walkFrame * 2) * 6;
        Path2D tail = new Path2D.Double();
        tail.moveTo(b.dir > 0 ? x : x + w, (int)(drawY + h * 0.6));
        tail.quadTo(b.dir > 0 ? x - 18 : x + w + 18, (int)(drawY + h * 0.7 + tailWag),
                    b.dir > 0 ? x - 10 : x + w + 10, (int)(drawY + h * 0.88));
        tail.lineTo(b.dir > 0 ? x + w * 0.15 : x + w * 0.85, (int)(drawY + h * 0.65));
        tail.closePath();
        g2.fill(tail);
        GradientPaint shellGrad = new GradientPaint(0, (int)(drawY + h * 0.45),
            new Color(70, 160, 70), 0, (int)(drawY + h * 0.95), new Color(30, 80, 30));
        g2.setPaint(shellGrad);
        g2.fillRoundRect((int)(x + w * 0.1), (int)(drawY + h * 0.45), (int)(w * 0.8), (int)(h * 0.5), 8, 8);
        g2.setColor(new Color(240, 240, 230));
        for (double sp : new double[]{0.25, 0.5, 0.7}) {
            Path2D p = new Path2D.Double();
            p.moveTo(x + w * (sp - 0.05), drawY + h * 0.45);
            p.lineTo(x + w * sp, drawY + h * 0.33);
            p.lineTo(x + w * (sp + 0.05), drawY + h * 0.45);
            p.closePath();
            g2.fill(p);
        }
        double legLift = Math.sin(b.walkFrame * 4) * 4;
        g2.setColor(new Color(46, 125, 50));
        g2.fillRoundRect((int)(x + w * 0.15), (int)(drawY + h * 0.85), (int)(w * 0.22), (int)(h * 0.15 + legLift), 4, 4);
        g2.fillRoundRect((int)(x + w * 0.63), (int)(drawY + h * 0.85), (int)(w * 0.22), (int)(h * 0.15 - legLift), 4, 4);
        g2.setColor(Color.WHITE);
        g2.fillRoundRect((int)(x + w * 0.15), (int)(drawY + h * 0.97 + legLift), (int)(w * 0.22), 4, 2, 2);
        g2.fillRoundRect((int)(x + w * 0.63), (int)(drawY + h * 0.97 - legLift), (int)(w * 0.22), 4, 2, 2);
        GradientPaint bellyGrad = new GradientPaint(0, (int)(drawY + h * 0.4),
            new Color(255, 230, 120), 0, (int)(drawY + h * 0.9), new Color(230, 170, 40));
        g2.setPaint(bellyGrad);
        g2.fillRoundRect((int)(x + w * 0.3), (int)(drawY + h * 0.4), (int)(w * 0.4), (int)(h * 0.5), 8, 8);
        g2.setColor(new Color(200, 140, 20));
        for (int i = 0; i < 3; i++)
            g2.fillRect((int)(x + w * 0.32), (int)(drawY + h * (0.5 + i * 0.1)), (int)(w * 0.36), 2);
        GradientPaint headGrad = new GradientPaint(0, (int)(drawY + h * 0.05),
            new Color(70, 160, 70), 0, (int)(drawY + h * 0.47), new Color(40, 100, 40));
        g2.setPaint(headGrad);
        g2.fillRoundRect((int)(x + w * 0.15), (int)(drawY + h * 0.05), (int)(w * 0.7), (int)(h * 0.42), 8, 8);
        g2.setColor(new Color(20, 60, 20));
        g2.fillRoundRect((int)(x + w * 0.2), (int)(drawY + h * 0.32), (int)(w * 0.6), (int)(h * 0.12), 3, 3);
        g2.setColor(Color.WHITE);
        for (int i = 0; i < 5; i++) {
            g2.fillRect((int)(x + w * 0.22 + i * w * 0.12), (int)(drawY + h * 0.32), (int)(w * 0.06), (int)(h * 0.06));
            g2.fillRect((int)(x + w * 0.22 + i * w * 0.12), (int)(drawY + h * 0.38), (int)(w * 0.06), (int)(h * 0.06));
        }
        g2.setColor(Color.WHITE);
        g2.fillRoundRect((int)(x + w * 0.3), (int)(drawY + h * 0.1), (int)(w * 0.15), (int)(h * 0.12), 3, 3);
        g2.fillRoundRect((int)(x + w * 0.55), (int)(drawY + h * 0.1), (int)(w * 0.15), (int)(h * 0.12), 3, 3);
        int lookDir = player.x > x ? 1 : -1;
        g2.setColor(new Color(211, 47, 47));
        g2.fillOval((int)(x + w * 0.34 + lookDir * 2), (int)(drawY + h * 0.13), (int)(w * 0.06), (int)(h * 0.08));
        g2.fillOval((int)(x + w * 0.59 + lookDir * 2), (int)(drawY + h * 0.13), (int)(w * 0.06), (int)(h * 0.08));
        g2.setColor(new Color(20, 60, 20));
        g2.fillRect((int)(x + w * 0.28), (int)(drawY + h * 0.07), (int)(w * 0.2), (int)(h * 0.04));
        g2.fillRect((int)(x + w * 0.52), (int)(drawY + h * 0.07), (int)(w * 0.2), (int)(h * 0.04));
        g2.setColor(new Color(255, 248, 225));
        Path2D hornL = new Path2D.Double();
        hornL.moveTo(x + w * 0.15, drawY + h * 0.1);
        hornL.lineTo(x + w * 0.08, drawY - 10);
        hornL.lineTo(x + w * 0.22, drawY + h * 0.03);
        hornL.closePath();
        g2.fill(hornL);
        Path2D hornR = new Path2D.Double();
        hornR.moveTo(x + w * 0.85, drawY + h * 0.1);
        hornR.lineTo(x + w * 0.92, drawY - 10);
        hornR.lineTo(x + w * 0.78, drawY + h * 0.03);
        hornR.closePath();
        g2.fill(hornR);
        g2.setColor(new Color(211, 47, 47));
        Path2D crest = new Path2D.Double();
        crest.moveTo(x + w * 0.4, drawY + h * 0.05);
        crest.lineTo(x + w * 0.45, drawY - 12);
        crest.lineTo(x + w * 0.5, drawY + h * 0.03);
        crest.lineTo(x + w * 0.55, drawY - 12);
        crest.lineTo(x + w * 0.6, drawY + h * 0.05);
        crest.closePath();
        g2.fill(crest);
        if (b.hitTimer > 0) {
            g2.setColor(rgba(255, 255, 255, b.hitTimer / 15.0));
            g2.fillRect((int)x, (int)y, w, h);
        }
        g2.dispose();
        int hpX = (int)x, hpY = (int)y - 20;
        g.setColor(rgba(0, 0, 0, 0.6)); g.fillRect(hpX - 2, hpY - 2, w + 4, 12);
        g.setColor(new Color(51, 51, 51)); g.fillRect(hpX, hpY, w, 8);
        double segW = (double)w / b.maxHp;
        for (int i = 0; i < b.hp; i++) {
            double r = (double)b.hp / b.maxHp;
            g.setColor(r > 0.6 ? new Color(76, 175, 80) : r > 0.3 ? new Color(255, 152, 0) : new Color(211, 47, 47));
            g.fillRect((int)(hpX + i * segW + 1), hpY + 1, (int)(segW - 2), 6);
        }
    }
    void drawNintendo(Graphics2D g) {
        Nintendo n = nintendo; Graphics2D g2 = (Graphics2D) g.create();
        double x = n.x, y = n.y; int w = n.w, h = n.h;
        if (n.invuln > 0 && (n.invuln / 3) % 2 == 0) g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.6f));
        g2.setColor(new Color(220, 30, 40)); g2.fillRoundRect((int)x, (int)y, w, h, 35, 35);
        g2.setColor(new Color(15, 15, 20));
        g2.fillRoundRect((int)(x + w * 0.22), (int)(y + h * 0.28), (int)(w * 0.56), (int)(h * 0.44), 20, 20);
        g2.setColor(new Color(230, 30, 40)); g2.setFont(new Font("SansSerif", Font.BOLD, 32));
        FontMetrics fm = g2.getFontMetrics();
        String txt = n.phase == 2 ? "NINTENDO!" : "NINTENDO";
        g2.drawString(txt, (int)(x + w/2 - fm.stringWidth(txt) / 2.0), (int)(y + h * 0.55));
        g2.dispose();
    }
    void drawCommissariat(Graphics2D g) {
        Nintendo n = nintendo; Graphics2D g2 = (Graphics2D) g.create();
        double x = n.x, y = n.y; int w = n.w, h = n.h;
        if (n.invuln > 0 && (n.invuln / 3) % 2 == 0) g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.6f));
        g2.setColor(new Color(80, 100, 50)); g2.fillRoundRect((int)x, (int)y, w, h, 20, 20);
        g2.setColor(new Color(50, 65, 35)); g2.fillRect((int)(x + w * 0.35), (int)(y + h), (int)(w * 0.3), 60);
        g2.setColor(new Color(150, 170, 100));
        g2.fillRoundRect((int)(x + 10), (int)(y + 15), w - 20, h - 50, 15, 15);
        g2.setColor(new Color(50, 65, 35)); g2.setStroke(new BasicStroke(4));
        g2.drawRoundRect((int)(x + 10), (int)(y + 15), w - 20, h - 50, 15, 15);
        g2.setColor(new Color(40, 50, 30)); g2.setFont(new Font("SansSerif", Font.BOLD, 26));
        FontMetrics fm = g2.getFontMetrics();
        String txt = "ВОЕНКОМАТ";
        g2.drawString(txt, (int)(x + w/2 - fm.stringWidth(txt) / 2.0), (int)(y + h * 0.5));
        g2.setColor(new Color(220, 40, 40));
        drawStar(g2, (int)(x + w/2), (int)(y + h * 0.28), 14, 6);
        g2.dispose();
    }
    void drawStar(Graphics2D g, int cx, int cy, int o, int i) {
        Path2D s = new Path2D.Double();
        for (int k = 0; k < 10; k++) {
            double a = -Math.PI / 2 + k * Math.PI / 5;
            double r = k % 2 == 0 ? o : i;
            double px = cx + Math.cos(a) * r, py = cy + Math.sin(a) * r;
            if (k == 0) s.moveTo(px, py); else s.lineTo(px, py);
        }
        s.closePath(); g.fill(s);
    }
    void drawMinion(Graphics2D g, Minion m) {
        if (!m.alive) return;
        Graphics2D g2 = (Graphics2D) g.create();
        double x = m.x, y = m.y; int w = m.w, h = m.h;
        g2.setColor(m.camo ? new Color(110, 130, 70) : new Color(102, 187, 106));
        g2.fillOval((int)(x + w/2 - w * 0.38), (int)(y + h * 0.35 - w * 0.38), (int)(w * 0.76), (int)(w * 0.76));
        g2.setColor(Color.WHITE);
        g2.fillOval((int)(x + w * 0.38 - w * 0.1), (int)(y + h * 0.33 - w * 0.1), (int)(w * 0.2), (int)(w * 0.2));
        g2.fillOval((int)(x + w * 0.62 - w * 0.1), (int)(y + h * 0.33 - w * 0.1), (int)(w * 0.2), (int)(w * 0.2));
        g2.dispose();
    }
    void drawFireballs(Graphics2D g) {
        for (Fireball f : fireballs) {
            g.setColor(new Color(255, 152, 0)); g.fillOval((int)(f.x - f.r * 1.3), (int)(f.y - f.r * 1.3), (int)(f.r * 2.6), (int)(f.r * 2.6));
            g.setColor(new Color(255, 235, 59)); g.fillOval((int)(f.x - f.r * 0.55), (int)(f.y - f.r * 0.55), (int)(f.r * 1.1), (int)(f.r * 1.1));
        }
    }
    void drawPlayerBullet(Graphics2D g, PlayerBullet b) {
        g.setColor(new Color(255, 240, 150, 180)); g.fillOval((int)(b.x - 5), (int)(b.y - 5), 10, 10);
        g.setColor(Color.WHITE); g.fillOval((int)(b.x - 2), (int)(b.y - 2), 4, 4);
    }
    void drawBomb(Graphics2D g, Bomb b) {
        g.setColor(new Color(30, 30, 30)); g.fillOval((int)(b.x - 10), (int)(b.y - 10), 20, 20);
    }
    void drawEnemyProj(Graphics2D g, EnemyProjectile p) {
        if (p.type == 0) {
            AffineTransform old = g.getTransform();
            g.translate(p.x + p.w / 2.0, p.y + p.h / 2.0); g.rotate(p.rotation);
            g.translate(-p.w / 2.0, -p.h / 2.0);
            g.setColor(p.color); g.fillRect(0, 0, p.w, p.h);
            g.setColor(p.borderColor); g.setStroke(new BasicStroke(2)); g.drawRect(1, 1, p.w - 2, p.h - 2);
            g.setFont(LAW_FONT); FontMetrics fm = g.getFontMetrics();
            g.drawString(p.label, (p.w - fm.stringWidth(p.label)) / 2, 20);
            g.setTransform(old); g.setStroke(STROKE_THIN);
        } else {
            g.setColor(p.color); g.fillOval((int)(p.x - p.r), (int)(p.y - p.r), p.r * 2, p.r * 2);
        }
    }
    void drawShieldEffect(Graphics2D g) {
        if (!player.shield) return;
        double cx = player.x + player.w / 2.0, cy = player.y + player.h / 2.0;
        double radius = player.w * 0.95;
        double p = 0.5 + Math.sin(time / 10.0) * 0.3;
        int r = (int)radius;
        g.setColor(new Color(77, 208, 225, (int)(p * 0.2 * 255)));
        g.fillOval((int)(cx - r), (int)(cy - r), r * 2, r * 2);
        g.setColor(new Color(224, 247, 250, (int)(p * 0.9 * 255)));
        g.setStroke(SHIELD_DASH);
        g.drawOval((int)(cx - radius), (int)(cy - radius), (int)(radius * 2), (int)(radius * 2));
        g.setStroke(STROKE_THIN);
    }
    void drawHUD(Graphics2D g) {
        if (nintendo.active && nintendo.alive) {
            int barW = (int)(W * 0.6), barH = (int)(H * 0.03);
            int barX = (W - barW) / 2, barY = (int)(H * 0.03);
            int fs = (int)(H * 0.035);
            g.setColor(rgba(0, 0, 0, 0.75)); g.fillRect(barX - 8, barY - 8, barW + 16, barH + 16);
            g.setColor(new Color(40, 40, 40)); g.fillRect(barX, barY, barW, barH);
            double segW = (double)barW / nintendo.maxHp;
            for (int i = 0; i < nintendo.hp; i++) {
                g.setColor(nintendo.phase == 2 ? new Color(255, 40, 40) : new Color(220, 30, 30));
                g.fillRect((int)(barX + i * segW + 1), barY + 1, (int)(segW - 2), barH - 2);
            }
            g.setColor(Color.WHITE); g.setFont(new Font("SansSerif", Font.BOLD, fs));
            String label = svobodaMode ? "ВОЕНКОМАТ" : "NINTENDO";
            if (nintendo.phase == 2) label += " — ФАЗА 2";
            label += " — " + nintendo.hp + "/" + nintendo.maxHp;
            drawCentered(g, label, W/2, barY + barH + fs + 8);
            int ls = (int)(H * 0.028);
            g.setColor(rgba(0, 0, 0, 0.6)); g.fillRect((int)(W * 0.02), H - (int)(H * 0.08), (int)(W * 0.2), (int)(H * 0.06));
            g.setColor(new Color(255, 107, 107)); g.setFont(new Font("SansSerif", Font.BOLD, ls));
            g.drawString("ЖИЗНИ: " + lives, (int)(W * 0.03), H - (int)(H * 0.04));
            if (nintendoBannerTimer > 0) {
                double a = Math.min(1, nintendoBannerTimer / 40.0);
                g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float)a));
                g.setColor(rgba(0, 0, 0, 0.85)); g.fillRect(0, H/2 - (int)(H * 0.18), W, (int)(H * 0.36));
                g.setColor(svobodaMode ? new Color(120, 140, 70) : new Color(220, 30, 40));
                g.setFont(new Font("SansSerif", Font.BOLD, (int)(H * 0.08)));
                double shake = Math.sin(nintendoBannerTimer / 3.0) * 6;
                String title = svobodaMode ? "🏛️ ВОЕНКОМАТ ПОЯВИЛСЯ!" : "🎮 NINTENDO ПОЯВИЛСЯ!";
                drawCentered(g, title, (int)(W/2 + shake), H/2 - (int)(H * 0.04));
                g.setColor(Color.WHITE); g.setFont(new Font("SansSerif", Font.BOLD, (int)(H * 0.04)));
                drawCentered(g, "ФИНАЛЬНЫЙ БОСС — " + nintendo.maxHp + " HP", W/2, H/2 + (int)(H * 0.05));
                g.setColor(new Color(255, 220, 100)); g.setFont(new Font("SansSerif", Font.BOLD, (int)(H * 0.03)));
                drawCentered(g, svobodaMode ? "Контракты и патроны (фаза 2)" : "Иски и купы (фаза 2)", W/2, H/2 + (int)(H * 0.1));
                g.setComposite(AC_CLEAR); return;
            }
            if (phase2BannerTimer > 0) {
                double a = Math.min(1, phase2BannerTimer / 40.0);
                g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float)a));
                g.setColor(rgba(0, 0, 0, 0.88)); g.fillRect(0, H/2 - (int)(H * 0.22), W, (int)(H * 0.44));
                g.setColor(new Color(255, 30, 30)); g.setFont(new Font("SansSerif", Font.BOLD, (int)(H * 0.11)));
                double shake = Math.sin(phase2BannerTimer / 2.5) * 8;
                String bossName = svobodaMode ? "ВОЕНКОМАТ" : "NINTENDO";
                drawCentered(g, "🔥 " + bossName + " В ЯРОСТИ! 🔥", (int)(W/2 + shake), H/2 - (int)(H * 0.06));
                g.setColor(new Color(255, 220, 50)); g.setFont(new Font("SansSerif", Font.BOLD, (int)(H * 0.05)));
                drawCentered(g, "ФАЗА 2 — " + nintendo.maxHp + " HP", W/2, H/2 + (int)(H * 0.03));
                g.setColor(Color.WHITE); g.setFont(new Font("SansSerif", Font.BOLD, (int)(H * 0.035)));
                drawCentered(g, svobodaMode ? "+ Патроны-рикошет" : "+ Иски и купы", W/2, H/2 + (int)(H * 0.1));
                g.setComposite(AC_CLEAR); return;
            }
            return;
        }
        g.setColor(rgba(0, 0, 0, 0.4)); g.fillRect(10, 10, 220, 40);
        g.setColor(Color.WHITE); g.setFont(HUD_FONT_BIG);
        g.drawString("СЧЁТ: " + score, 22, 36);
        g.setColor(rgba(0, 0, 0, 0.4)); g.fillRect(W - 190, 10, 180, 40);
        g.setColor(new Color(255, 107, 107));
        g.drawString("ЖИЗНИ: " + lives, W - 178, 36);
        if (player.shield) {
            g.setColor(rgba(0, 188, 212, 0.85)); g.fillRect(10, 56, 220, 30);
            g.setColor(Color.WHITE); g.setFont(HUD_FONT_MED);
            g.drawString("ЩИТ АКТИВЕН", 22, 76);
        }
        if (svobodaMode) {
            g.setColor(rgba(255, 200, 60, 0.8)); g.fillRect(10, 92, 220, 28);
            g.setColor(new Color(30, 20, 10)); g.setFont(HUD_FONT_SMALL);
            g.drawString("УЛУЧШЕНИЯ: " + upgradeLevel, 22, 110);
        }
        if (bossBannerTimer > 0 && bowser.active) {
            double alpha = Math.min(1, bossBannerTimer / 30.0);
            g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) alpha));
            g.setColor(rgba(0, 0, 0, 0.8));
            g.fillRect(0, H/2 - 80, W, 160);
            g.setColor(new Color(211, 47, 47));
            g.setFont(new Font("SansSerif", Font.BOLD, 44));
            double shake = Math.sin(bossBannerTimer / 3.0) * 3;
            drawCentered(g, "🐢 БОУЗЕР #" + bossCount + " ПОЯВИЛСЯ!", (int)(W/2 + shake), H/2 - 20);
            g.setColor(new Color(255, 235, 59));
            g.setFont(new Font("SansSerif", Font.BOLD, 18));
            drawCentered(g, "Прыгни " + bowser.maxHp + " раз!", W/2, H/2 + 30);
            g.setComposite(AC_CLEAR);
        }
    }
    void drawBrickWall(Graphics2D g) {
        g.setColor(new Color(80, 40, 30)); g.fillRect(0, 0, PVP_W, PVP_H);
        int bw = 140, bh = 60, gap = 6;
        Color[] bc = { new Color(170, 70, 50), new Color(155, 60, 45), new Color(185, 85, 60), new Color(160, 65, 50) };
        for (int row = 0; row * bh < PVP_H + bh; row++) {
            int y = row * bh;
            int offset = (row % 2 == 0) ? 0 : bw / 2;
            for (int col = -1; col * bw < PVP_W + bw; col++) {
                int x = col * bw - offset;
                g.setColor(bc[Math.abs(row * 7 + col * 13) % bc.length]);
                g.fillRect(x + gap, y + gap, bw - gap * 2, bh - gap * 2);
                g.setColor(new Color(220, 130, 100, 100));
                g.fillRect(x + gap, y + gap, bw - gap * 2, 4);
            }
        }
    }
    void drawPvpBackground(Graphics2D g) {
        drawBrickWall(g);
        g.setColor(new Color(90, 143, 61)); g.fillRect(0, PVP_GROUND, PVP_W, PVP_H - PVP_GROUND);
        g.setColor(new Color(124, 179, 66)); g.fillRect(0, PVP_GROUND, PVP_W, 8);
    }
    void drawPvpMushroom(Graphics2D g, PvpPlayer pp) {
        double x = pp.x, y = pp.y; int w = pp.w, h = pp.h;
        Color hat = PVP_HAT_PALETTE[pp.hatColorIndex];
        Graphics2D g2 = (Graphics2D) g.create();
        if (pp.invuln > 0 && (pp.invuln / 4) % 2 == 0)
            g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.4f));
        if (pp.platform == null) {
            g2.setColor(rgba(0, 0, 0, 0.25));
            g2.fillOval((int)(x + w/2.0 - w * 0.5), PVP_GROUND + 4 - 6, w, 12);
        }
        boolean moving = Math.abs(pp.vx) > 0.5 && pp.onGround;
        double legSwing = moving ? Math.sin(pp.walkFrame) * 5 : 0;
        int footW = 9, footH = 10, baseFootY = (int)(y + h - 4);
        g2.setStroke(new BasicStroke(1));
        g2.setColor(new Color(240, 225, 205));
        g2.fillRoundRect((int)(x + w * 0.22 - footW/2), baseFootY + (int)legSwing, footW, footH, 5, 5);
        g2.fillRoundRect((int)(x + w * 0.78 - footW/2), baseFootY - (int)legSwing, footW, footH, 5, 5);
        g2.setColor(new Color(200, 175, 155));
        g2.drawRoundRect((int)(x + w * 0.22 - footW/2), baseFootY + (int)legSwing, footW, footH, 5, 5);
        g2.drawRoundRect((int)(x + w * 0.78 - footW/2), baseFootY - (int)legSwing, footW, footH, 5, 5);
        GradientPaint stemGrad = new GradientPaint(0, (int)(y + h * 0.5), new Color(255, 252, 245),
                                                   0, (int)(y + h), new Color(235, 218, 200));
        g2.setPaint(stemGrad);
        g2.fillRoundRect((int)(x + w * 0.28), (int)(y + h * 0.65), (int)(w * 0.44), (int)(h * 0.35), 5, 5);
        g2.setColor(new Color(30, 30, 30));
        g2.fillOval((int)(x + w * 0.36 - 3), (int)(y + h * 0.75 - 3), 6, 6);
        g2.fillOval((int)(x + w * 0.64 - 3), (int)(y + h * 0.75 - 3), 6, 6);
        g2.setColor(Color.WHITE);
        g2.fillOval((int)(x + w * 0.36 - 1), (int)(y + h * 0.75 - 2), 2, 2);
        g2.fillOval((int)(x + w * 0.64 - 1), (int)(y + h * 0.75 - 2), 2, 2);
        Color hatDark = new Color(
            Math.max(0, (int)(hat.getRed() * 0.7)),
            Math.max(0, (int)(hat.getGreen() * 0.7)),
            Math.max(0, (int)(hat.getBlue() * 0.7)));
        GradientPaint capGrad = new GradientPaint(0, (int)(y + h * 0.05), hat, 0, (int)(y + h * 0.5), hatDark);
        g2.setPaint(capGrad);
        g2.fill(new Arc2D.Double(x + w/2.0 - w * 0.58, y + h * 0.45 - h * 0.5, w * 1.16, h * 0.95, 0, 180, Arc2D.PIE));
        g2.setColor(hatDark);
        g2.fillRect((int)(x + w * 0.05), (int)(y + h * 0.42), (int)(w * 0.9), (int)(h * 0.08));
        g2.setColor(rgba(255, 255, 255, 100));
        g2.fillOval((int)(x + w * 0.35), (int)(y + h * 0.06), (int)(w * 0.28), (int)(h * 0.1));
        g2.setColor(Color.WHITE);
        g2.fillOval((int)(x + w * 0.26 - 5), (int)(y + h * 0.25 - 5), 10, 10);
        g2.fillOval((int)(x + w * 0.52 - 4), (int)(y + h * 0.14 - 4), 9, 9);
        g2.fillOval((int)(x + w * 0.73 - 4), (int)(y + h * 0.3 - 4), 8, 8);
        if (pp.shield) {
            int r = (int)(w * 0.95), cx = (int)(x + w/2), cy = (int)(y + h/2);
            g2.setColor(new Color(77, 208, 225, 80)); g2.fillOval(cx - r, cy - r, r * 2, r * 2);
            g2.setColor(new Color(224, 247, 250, 220)); g2.setStroke(SHIELD_DASH);
            g2.drawOval(cx - r, cy - r, r * 2, r * 2); g2.setStroke(STROKE_THIN);
        }
        g2.setColor(Color.WHITE); g2.setFont(new Font("SansSerif", Font.BOLD, 20));
        drawCentered(g2, pp.name, (int)(x + w/2), (int)(y - 14));
        g2.dispose();
    }
    void drawPvpPowerup(Graphics2D g, PvpPowerup p) {
        double bob = Math.sin(time / 15.0) * 3;
        int x = (int)p.x, y = (int)(p.y + bob);
        Color[] colors = { new Color(100, 200, 255), new Color(100, 220, 220), new Color(255, 150, 50) };
        String[] symbols = { "RR", "SH", "SG" };
        g.setColor(colors[p.type]); g.fillRoundRect(x, y, p.w, p.h, 8, 8);
        g.setColor(Color.WHITE); g.setStroke(new BasicStroke(2)); g.drawRoundRect(x, y, p.w, p.h, 8, 8);
        g.setFont(new Font("SansSerif", Font.BOLD, 12));
        drawCentered(g, symbols[p.type], x + p.w/2, y + p.h/2 + 4);
        g.setStroke(STROKE_THIN);
    }
    void drawPvpBullet(Graphics2D g, PvpBullet b) {
        g.setColor(new Color(255, 240, 100, 200)); g.fillOval((int)(b.x - 6), (int)(b.y - 6), 12, 12);
        g.setColor(new Color(255, 255, 200)); g.fillOval((int)(b.x - 3), (int)(b.y - 3), 6, 6);
    }
    void drawPvpWorld(Graphics2D g) {
        drawPvpBackground(g);
        drawPlatforms(g);
        for (PvpPowerup p : pvpPowerups) drawPvpPowerup(g, p);
        for (PvpBullet b : pvpBullets) drawPvpBullet(g, b);
        drawPvpMushroom(g, pvpP1);
        drawPvpMushroom(g, pvpP2);
        for (Particle p : particles) {
            float a = (float)p.life / p.maxLife;
            g.setColor(rgba(p.color.getRed(), p.color.getGreen(), p.color.getBlue(), a));
            g.fillRect((int)(p.x - p.size/2), (int)(p.y - p.size/2), (int)p.size, (int)p.size);
        }
    }
    void drawPvpHud(Graphics2D g) {
        int secsLeft = pvpRoundTimer / 60;
        String timerStr = String.format("%d:%02d", secsLeft / 60, secsLeft % 60);
        g.setColor(rgba(0, 0, 0, 0.7)); g.fillRect(W/2 - 120, 20, 240, 90);
        g.setColor(pvpRoundTimer < 600 ? new Color(255, 100, 100) : Color.WHITE);
        g.setFont(new Font("SansSerif", Font.BOLD, 64));
        drawCentered(g, timerStr, W/2, 85);
        drawPvpHudPlayer(g, pvpP1, 20, 20, false);
        drawPvpHudPlayer(g, pvpP2, W - 420, 20, true);
        g.setColor(rgba(0, 0, 0, 0.5)); g.fillRect(20, H - 70, W - 40, 50);
        g.setColor(rgba(255, 255, 255, 0.75)); g.setFont(new Font("SansSerif", Font.BOLD, 22));
        drawCentered(g, "P1: WASD + S-выстрел    P2: стрелки + ↓-выстрел    ESC — пауза", W/2, H - 38);
        if (pvpPaused) {
            g.setColor(rgba(0, 0, 0, 0.78)); g.fillRect(0, 0, W, H);
            g.setColor(Color.WHITE); g.setFont(new Font("SansSerif", Font.BOLD, 120));
            drawCentered(g, "ПАУЗА", W/2, H/2 - 120);
            g.setFont(new Font("SansSerif", Font.BOLD, 32));
            drawCentered(g, "ESC — продолжить", W/2, H/2 - 20);
            g.setColor(new Color(220, 200, 150)); g.setFont(new Font("SansSerif", Font.BOLD, 28));
            drawCentered(g, "Оба игрока зажмите S и ↓ на 3 секунды — выйти", W/2, H/2 + 70);
            int bw = 600, bh = 34, bx = W/2 - bw/2, by = H/2 + 120;
            g.setColor(new Color(45, 45, 65)); g.fillRoundRect(bx, by, bw, bh, 10, 10);
            if (pvpHoldExitTimer > 0) {
                double prog = Math.min(1.0, pvpHoldExitTimer / 180.0);
                g.setColor(new Color(255, 180, 60)); g.fillRoundRect(bx, by, (int)(bw * prog), bh, 10, 10);
            }
            g.setColor(new Color(120, 120, 140)); g.setStroke(new BasicStroke(2));
            g.drawRoundRect(bx, by, bw, bh, 10, 10); g.setStroke(STROKE_THIN);
        }
    }
    void drawPvpHudPlayer(Graphics2D g, PvpPlayer pp, int x, int y, boolean alignRight) {
        Color hat = PVP_HAT_PALETTE[pp.hatColorIndex];
        g.setColor(rgba(0, 0, 0, 0.6)); g.fillRect(x, y, 400, 140);
        g.setColor(hat); g.fillOval(x + 10, y + 10, 60, 60);
        g.setColor(Color.WHITE); g.setFont(new Font("SansSerif", Font.BOLD, 28));
        if (alignRight) {
            FontMetrics fm = g.getFontMetrics();
            g.drawString(pp.name, x + 400 - 70 - fm.stringWidth(pp.name), y + 40);
            g.setFont(new Font("SansSerif", Font.BOLD, 48));
            fm = g.getFontMetrics();
            g.drawString("" + pp.score, x + 400 - 70 - fm.stringWidth("" + pp.score), y + 105);
        } else {
            g.drawString(pp.name, x + 90, y + 40);
            g.setFont(new Font("SansSerif", Font.BOLD, 48));
            g.drawString("" + pp.score, x + 90, y + 105);
        }
    }
    void drawPvpNameInput(Graphics2D g) {
        drawBackground(g); g.setColor(rgba(0, 0, 0, 0.7)); g.fillRect(0, 0, W, H);
        g.setColor(new Color(255, 215, 0)); g.setFont(new Font("SansSerif", Font.BOLD, 44));
        drawCentered(g, "2 ИГРОКА", W/2, 70);
        g.setColor(Color.WHITE); g.setFont(new Font("SansSerif", Font.BOLD, 16));
        drawCentered(g, "Введите имена и выберите цвета", W/2, 100);
        g.setColor(Color.WHITE); g.setFont(new Font("SansSerif", Font.BOLD, 20));
        g.drawString("Игрок 1 (WASD):", 60, 148);
        drawNameField(g, pvpP1NameRect, pvpP1Name, pvpFocusField == 1);
        g.setFont(new Font("SansSerif", Font.BOLD, 14)); g.setColor(new Color(200, 200, 200));
        g.drawString("Цвет:", 60, 214);
        for (int i = 0; i < 5; i++) drawColorSwatch(g, pvpP1ColorRects[i], PVP_HAT_PALETTE[i], pvpP1Hat == i);
        g.setColor(Color.WHITE); g.setFont(new Font("SansSerif", Font.BOLD, 20));
        g.drawString("Игрок 2 (Стрелки):", W - 60 - 280, 148);
        drawNameField(g, pvpP2NameRect, pvpP2Name, pvpFocusField == 2);
        g.setFont(new Font("SansSerif", Font.BOLD, 14)); g.setColor(new Color(200, 200, 200));
        g.drawString("Цвет:", W - 60 - 280, 214);
        for (int i = 0; i < 5; i++) drawColorSwatch(g, pvpP2ColorRects[i], PVP_HAT_PALETTE[i], pvpP2Hat == i);
        drawButton(g, pvpStartBtnRect, "Начать раунд", new Color(56, 142, 60), new Color(76, 175, 80), new Color(129, 199, 132));
        g.setColor(rgba(255, 255, 255, 0.65)); g.setFont(new Font("SansSerif", Font.BOLD, 12));
        drawCentered(g, "Tab — поле | Enter — старт | Esc — назад", W/2, 425);
    }
    void drawNameField(Graphics2D g, Rectangle r, String text, boolean focused) {
        g.setColor(focused ? new Color(70, 80, 120) : new Color(40, 45, 65));
        g.fillRoundRect(r.x, r.y, r.width, r.height, 8, 8);
        g.setColor(focused ? new Color(100, 200, 255) : new Color(120, 120, 120));
        g.setStroke(new BasicStroke(focused ? 2 : 1)); g.drawRoundRect(r.x, r.y, r.width, r.height, 8, 8);
        g.setColor(Color.WHITE); g.setFont(new Font("SansSerif", Font.BOLD, 18));
        g.drawString(text, r.x + 12, r.y + r.height / 2 + 6);
        if (focused && (System.currentTimeMillis() / 500) % 2 == 0) {
            FontMetrics fm = g.getFontMetrics();
            g.fillRect(r.x + 12 + fm.stringWidth(text) + 2, r.y + 10, 2, r.height - 20);
        }
        g.setStroke(STROKE_THIN);
    }
    void drawColorSwatch(Graphics2D g, Rectangle r, Color color, boolean selected) {
        g.setColor(color); g.fillRoundRect(r.x, r.y, r.width, r.height, 6, 6);
        g.setColor(selected ? Color.WHITE : new Color(80, 80, 80));
        g.setStroke(new BasicStroke(selected ? 3 : 1));
        g.drawRoundRect(r.x, r.y, r.width, r.height, 6, 6);
        g.setStroke(STROKE_THIN);
    }
    void drawPvpResult(Graphics2D g) {
        drawBrickWall(g); g.setColor(rgba(0, 0, 0, 0.82)); g.fillRect(0, 0, W, H);
        g.setColor(new Color(255, 215, 0)); g.setFont(new Font("SansSerif", Font.BOLD, 130));
        drawCentered(g, "КОНЕЦ РАУНДА", W/2, 260);
        String winner; Color wc;
        if (pvpP1.score > pvpP2.score) { winner = pvpP1.name; wc = PVP_HAT_PALETTE[pvpP1.hatColorIndex]; }
        else if (pvpP2.score > pvpP1.score) { winner = pvpP2.name; wc = PVP_HAT_PALETTE[pvpP2.hatColorIndex]; }
        else { winner = "НИЧЬЯ"; wc = new Color(220, 220, 220); }
        g.setColor(Color.WHITE); g.setFont(new Font("SansSerif", Font.BOLD, 50));
        drawCentered(g, "Победитель:", W/2, 440);
        g.setColor(wc); g.setFont(new Font("SansSerif", Font.BOLD, 130));
        drawCentered(g, winner, W/2, 590);
        g.setFont(new Font("SansSerif", Font.BOLD, 60));
        g.setColor(PVP_HAT_PALETTE[pvpP1.hatColorIndex]);
        drawCentered(g, pvpP1.name + ": " + pvpP1.score, W/4, 800);
        g.setColor(PVP_HAT_PALETTE[pvpP2.hatColorIndex]);
        drawCentered(g, pvpP2.name + ": " + pvpP2.score, 3 * W / 4, 800);
        g.setColor(rgba(255, 255, 255, 0.7)); g.setFont(new Font("SansSerif", Font.BOLD, 40));
        drawCentered(g, "ПРОБЕЛ — в меню", W/2, H - 90);
    }
    void drawLanPvpWorld(Graphics2D g) {
        drawPvpBackground(g);
        drawPlatforms(g);
        synchronized (lanBullets) { for (PvpBullet b : lanBullets) drawPvpBullet(g, b); }
        synchronized (lanPlayers) { for (LanPlayer p : lanPlayers) drawLanPlayer(g, p); }
    }
    void drawLanPlayer(Graphics2D g, LanPlayer p) {
        double x = p.x, y = p.y; int w = p.w, h = p.h;
        Color hat = PVP_HAT_PALETTE[p.colorIndex % PVP_HAT_PALETTE.length];
        Graphics2D g2 = (Graphics2D) g.create();
        if (p.invuln > 0 && (p.invuln / 4) % 2 == 0)
            g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.4f));
        if (p.platform == null) {
            g2.setColor(rgba(0, 0, 0, 0.25));
            g2.fillOval((int)(x + w/2.0 - w * 0.5), PVP_GROUND + 4 - 6, w, 12);
        }
        boolean moving = Math.abs(p.vx) > 0.5 && p.onGround;
        double legSwing = moving ? Math.sin(p.walkFrame) * 5 : 0;
        int footW = 9, footH = 10, baseFootY = (int)(y + h - 4);
        g2.setStroke(new BasicStroke(1));
        g2.setColor(new Color(240, 225, 205));
        g2.fillRoundRect((int)(x + w * 0.22 - footW/2), baseFootY + (int)legSwing, footW, footH, 5, 5);
        g2.fillRoundRect((int)(x + w * 0.78 - footW/2), baseFootY - (int)legSwing, footW, footH, 5, 5);
        g2.setColor(new Color(200, 175, 155));
        g2.drawRoundRect((int)(x + w * 0.22 - footW/2), baseFootY + (int)legSwing, footW, footH, 5, 5);
        g2.drawRoundRect((int)(x + w * 0.78 - footW/2), baseFootY - (int)legSwing, footW, footH, 5, 5);
        GradientPaint stemGrad = new GradientPaint(0, (int)(y + h * 0.5), new Color(255, 252, 245),
                                                   0, (int)(y + h), new Color(235, 218, 200));
        g2.setPaint(stemGrad);
        g2.fillRoundRect((int)(x + w * 0.28), (int)(y + h * 0.65), (int)(w * 0.44), (int)(h * 0.35), 5, 5);
        g2.setColor(new Color(30, 30, 30));
        g2.fillOval((int)(x + w * 0.36 - 3), (int)(y + h * 0.75 - 3), 6, 6);
        g2.fillOval((int)(x + w * 0.64 - 3), (int)(y + h * 0.75 - 3), 6, 6);
        g2.setColor(Color.WHITE);
        g2.fillOval((int)(x + w * 0.36 - 1), (int)(y + h * 0.75 - 2), 2, 2);
        g2.fillOval((int)(x + w * 0.64 - 1), (int)(y + h * 0.75 - 2), 2, 2);
        Color hatDark = new Color(
            Math.max(0, (int)(hat.getRed() * 0.7)),
            Math.max(0, (int)(hat.getGreen() * 0.7)),
            Math.max(0, (int)(hat.getBlue() * 0.7)));
        GradientPaint capGrad = new GradientPaint(0, (int)(y + h * 0.05), hat, 0, (int)(y + h * 0.5), hatDark);
        g2.setPaint(capGrad);
        g2.fill(new Arc2D.Double(x + w/2.0 - w * 0.58, y + h * 0.45 - h * 0.5, w * 1.16, h * 0.95, 0, 180, Arc2D.PIE));
        g2.setColor(hatDark);
        g2.fillRect((int)(x + w * 0.05), (int)(y + h * 0.42), (int)(w * 0.9), (int)(h * 0.08));
        g2.setColor(rgba(255, 255, 255, 100));
        g2.fillOval((int)(x + w * 0.35), (int)(y + h * 0.06), (int)(w * 0.28), (int)(h * 0.1));
        g2.setColor(Color.WHITE);
        g2.fillOval((int)(x + w * 0.26 - 5), (int)(y + h * 0.25 - 5), 10, 10);
        g2.fillOval((int)(x + w * 0.52 - 4), (int)(y + h * 0.14 - 4), 9, 9);
        g2.fillOval((int)(x + w * 0.73 - 4), (int)(y + h * 0.3 - 4), 8, 8);
        if (p.shield) {
            int r = (int)(w * 0.95), cx = (int)(x + w/2), cy = (int)(y + h/2);
            g2.setColor(new Color(77, 208, 225, 80)); g2.fillOval(cx - r, cy - r, r * 2, r * 2);
            g2.setColor(new Color(224, 247, 250, 220)); g2.setStroke(SHIELD_DASH);
            g2.drawOval(cx - r, cy - r, r * 2, r * 2); g2.setStroke(STROKE_THIN);
        }
        g2.setColor(Color.WHITE); g2.setFont(new Font("SansSerif", Font.BOLD, 20));
        drawCentered(g2, p.name, (int)(x + w/2), (int)(y - 14));
        if (p.id == lanMyPlayerId) {
            g2.setColor(new Color(255, 220, 100)); g2.setFont(new Font("SansSerif", Font.BOLD, 12));
            drawCentered(g2, "ВЫ", (int)(x + w/2), (int)(y - 30));
        }
        g2.dispose();
    }
    void drawLanPvpHud(Graphics2D g) {
        int secsLeft = lanRoundTimer / 60;
        String timerStr = String.format("%d:%02d", secsLeft / 60, secsLeft % 60);
        g.setColor(rgba(0, 0, 0, 0.7)); g.fillRect(W/2 - 120, 20, 240, 90);
        g.setColor(lanRoundTimer < 600 ? new Color(255, 100, 100) : Color.WHITE);
        g.setFont(new Font("SansSerif", Font.BOLD, 64));
        drawCentered(g, timerStr, W/2, 85);
        int panelW = 260;
        synchronized (lanPlayers) {
            List<LanPlayer> sorted = new ArrayList<>(lanPlayers);
            sorted.sort((a, b) -> Integer.compare(b.score, a.score));
            for (int i = 0; i < sorted.size() && i < 4; i++) {
                LanPlayer p = sorted.get(i);
                int x = i % 2 == 0 ? 20 : W - panelW - 20;
                int row = i / 2, yPos = 20 + row * 100;
                g.setColor(rgba(0, 0, 0, 0.6)); g.fillRect(x, yPos, panelW, 90);
                g.setColor(PVP_HAT_PALETTE[p.colorIndex % PVP_HAT_PALETTE.length]);
                g.fillOval(x + 10, yPos + 10, 50, 50);
                g.setColor(Color.WHITE); g.setFont(new Font("SansSerif", Font.BOLD, 18));
                g.drawString(p.name + (p.id == lanMyPlayerId ? " (Вы)" : ""), x + 70, yPos + 32);
                g.setColor(new Color(255, 200, 100)); g.setFont(new Font("SansSerif", Font.BOLD, 32));
                g.drawString("" + p.score, x + 70, yPos + 70);
            }
        }
        g.setColor(rgba(0, 0, 0, 0.5)); g.fillRect(20, H - 70, W - 40, 50);
        g.setColor(rgba(255, 255, 255, 0.75)); g.setFont(new Font("SansSerif", Font.BOLD, 20));
        drawCentered(g, "WASD — движение, S/SPACE — выстрел, ESC — выход", W/2, H - 38);
    }
    void drawLanIpInput(Graphics2D g) {
        drawBackground(g); g.setColor(rgba(0, 0, 0, 0.82)); g.fillRect(0, 0, W, H);
        g.setColor(new Color(255, 215, 0)); g.setFont(new Font("SansSerif", Font.BOLD, 40));
        String title = lanIpPurpose == 0 ? "SYNC ЛИДЕРБОРДА" : "ПОДКЛЮЧИТЬСЯ К LAN PVP";
        drawCentered(g, title, W/2, 100);
        g.setColor(Color.WHITE); g.setFont(new Font("SansSerif", Font.BOLD, 18));
        drawCentered(g, "IP-адрес сервера:", W/2, 160);
        g.drawString("Ваш IP: " + getLanIpAddress(), 30, H - 90);
        g.setColor(new Color(55, 65, 100));
        g.fillRoundRect(lanIpField.x, lanIpField.y, lanIpField.width, lanIpField.height, 8, 8);
        g.setColor(new Color(100, 180, 255)); g.setStroke(new BasicStroke(2));
        g.drawRoundRect(lanIpField.x, lanIpField.y, lanIpField.width, lanIpField.height, 8, 8);
        g.setColor(Color.WHITE); g.setFont(new Font("SansSerif", Font.BOLD, 24));
        g.drawString(lanIpInput, lanIpField.x + 15, lanIpField.y + 34);
        if ((System.currentTimeMillis() / 500) % 2 == 0) {
            FontMetrics fm = g.getFontMetrics();
            g.fillRect(lanIpField.x + 15 + fm.stringWidth(lanIpInput) + 2, lanIpField.y + 12, 2, 26);
        }
        g.setStroke(STROKE_THIN);
        drawButton(g, lanIpOkBtn, "Подключиться", new Color(56, 142, 60), new Color(76, 175, 80), new Color(129, 199, 132));
        drawButton(g, lanCancelBtn, "← Отмена", new Color(100, 100, 110), new Color(130, 130, 140), new Color(160, 160, 170));
        if (lanStatusTimer > 0 && !lanStatusMessage.isEmpty()) {
            g.setColor(new Color(255, 200, 100)); g.setFont(new Font("SansSerif", Font.BOLD, 14));
            drawCentered(g, lanStatusMessage, W/2, H - 20);
        }
    }
    void drawLanHostLobby(Graphics2D g) {
        drawBackground(g); g.setColor(rgba(0, 0, 0, 0.85)); g.fillRect(0, 0, W, H);
        g.setColor(new Color(100, 200, 255)); g.setFont(new Font("SansSerif", Font.BOLD, 44));
        drawCentered(g, "LAN PVP — ХОСТ", W/2, 60);
        g.setColor(Color.WHITE); g.setFont(new Font("SansSerif", Font.BOLD, 20));
        drawCentered(g, "Ваш IP: " + getLanIpAddress() + "  |  Порт: " + LAN_PVP_PORT, W/2, 105);
        g.setColor(new Color(200, 200, 200)); g.setFont(new Font("SansSerif", Font.BOLD, 16));
        drawCentered(g, "Подключиться: 2-4 игрока", W/2, 135);
        int y = 180;
        g.setColor(new Color(220, 220, 220)); g.setFont(new Font("SansSerif", Font.BOLD, 22));
        g.drawString("Игроки (" + lanPlayers.size() + "/" + LAN_MAX_PLAYERS + "):", 60, y);
        y += 40;
        synchronized (lanPlayers) {
            for (LanPlayer p : lanPlayers) {
                g.setColor(PVP_HAT_PALETTE[p.colorIndex % PVP_HAT_PALETTE.length]);
                g.fillOval(80, y - 22, 30, 30);
                g.setColor(Color.WHITE); g.setFont(new Font("SansSerif", Font.BOLD, 20));
                g.drawString(p.name + (p.id == 0 ? " (ВЫ)" : ""), 125, y);
                y += 40;
            }
        }
        if (lanPlayers.size() >= 2) {
            drawButton(g, lanStartBtn, "▶ Начать игру", new Color(56, 142, 60), new Color(76, 175, 80), new Color(129, 199, 132));
        } else {
            g.setColor(rgba(255, 255, 255, 0.5)); g.setFont(new Font("SansSerif", Font.BOLD, 18));
            drawCentered(g, "Ждём хотя бы одного игрока", W/2, H - 60);
        }
        drawButton(g, lanCancelBtn, "← Отмена", new Color(100, 100, 110), new Color(130, 130, 140), new Color(160, 160, 170));
    }
    void drawLeaderboardButton(Graphics2D g) {
        boolean hov = leaderboardBtn.contains(mouseX, mouseY);
        g.setColor(hov ? new Color(90, 80, 110) : new Color(55, 45, 65));
        g.fillRoundRect(leaderboardBtn.x, leaderboardBtn.y, leaderboardBtn.width, leaderboardBtn.height, 10, 10);
        g.setColor(new Color(220, 200, 100)); g.setStroke(new BasicStroke(2));
        g.drawRoundRect(leaderboardBtn.x, leaderboardBtn.y, leaderboardBtn.width, leaderboardBtn.height, 10, 10);
        g.setColor(new Color(240, 220, 150)); g.setFont(new Font("SansSerif", Font.BOLD, 13));
        g.drawString("★ Лидерборд", leaderboardBtn.x + 12, leaderboardBtn.y + leaderboardBtn.height / 2 + 5);
        g.setStroke(STROKE_THIN);
    }
    void drawMultiplayerButton(Graphics2D g) {
        boolean hov = multiplayerBtn.contains(mouseX, mouseY);
        g.setColor(hov ? new Color(100, 70, 130) : new Color(60, 45, 80));
        g.fillRoundRect(multiplayerBtn.x, multiplayerBtn.y, multiplayerBtn.width, multiplayerBtn.height, 8, 8);
        g.setColor(new Color(220, 150, 255)); g.setStroke(new BasicStroke(2));
        g.drawRoundRect(multiplayerBtn.x, multiplayerBtn.y, multiplayerBtn.width, multiplayerBtn.height, 8, 8);
        g.setColor(Color.WHITE); g.setFont(new Font("SansSerif", Font.BOLD, 16));
        g.drawString("👥 Мультиплеер", multiplayerBtn.x + 15, multiplayerBtn.y + multiplayerBtn.height / 2 + 6);
        g.setColor(new Color(220, 150, 255)); g.setFont(new Font("SansSerif", Font.BOLD, 18));
        g.drawString(">", multiplayerBtn.x + multiplayerBtn.width - 25, multiplayerBtn.y + multiplayerBtn.height / 2 + 6);
        g.setStroke(STROKE_THIN);
    }
    void drawTitleScreen(Graphics2D g) {
        if (W != 800 || H != 450) { W = 800; H = 450; GROUND = H - 60; updateButtonRects(); }
        drawBackground(g);
        g.setColor(rgba(0, 0, 0, 0.35)); g.fillRect(0, 0, W, H);
        for (Particle p : particles) {
            float a = (float)p.life / p.maxLife * 0.8f;
            g.setColor(rgba(p.color.getRed(), p.color.getGreen(), p.color.getBlue(), a));
            g.fillRect((int)(p.x - p.size/2), (int)(p.y - p.size/2), (int)p.size, (int)p.size);
        }
        Mario dm = new Mario(); dm.x = 640; dm.y = GROUND - 55 + Math.sin(titleTime / 25.0 + 1) * 8; dm.walkFrame = titleTime * 0.15;
        drawMario(g, dm);
        Player dp = new Player(); dp.x = 120; dp.y = GROUND - 50 + Math.sin(titleTime / 20.0) * 6; dp.walkFrame = titleTime * 0.15;
        Player sv = player; player = dp; drawMushroom(g); player = sv;
        g.setColor(rgba(0, 0, 0, 0.6)); g.setFont(new Font("SansSerif", Font.BOLD, 44));
        drawCentered(g, "ГРИБОК", W/2 + 4, 62);
        g.setFont(new Font("SansSerif", Font.BOLD, 32)); drawCentered(g, "против МАРИО", W/2 + 4, 100);
        g.setColor(new Color(233, 69, 96)); g.setFont(new Font("SansSerif", Font.BOLD, 44));
        drawCentered(g, "ГРИБОК", W/2, 58);
        g.setColor(new Color(255, 215, 0)); g.setFont(new Font("SansSerif", Font.BOLD, 32));
        drawCentered(g, "против МАРИО", W/2, 96);
        drawTitleNameField(g);
        drawToggle(g, mishaToggleRect, "Сложность: МИША", mishaMode, new Color(76, 175, 80));
        drawToggle(g, svobodaToggleRect, "Сложность: СВОбода", svobodaMode, new Color(200, 60, 40));
        drawMultiplayerButton(g);
        drawLeaderboardButton(g);
        drawSettingsButton(g);
    }
    void drawTitleNameField(Graphics2D g) {
        g.setColor(new Color(255, 220, 100)); g.setFont(new Font("SansSerif", Font.BOLD, 12));
        g.drawString("Ваше имя:", titleNameField.x, titleNameField.y - 4);
        g.setColor(titleNameFocus ? new Color(70, 85, 130) : new Color(40, 45, 65));
        g.fillRoundRect(titleNameField.x, titleNameField.y, titleNameField.width, titleNameField.height, 8, 8);
        g.setColor(titleNameFocus ? new Color(120, 200, 255) : new Color(100, 100, 120));
        g.setStroke(new BasicStroke(titleNameFocus ? 2 : 1));
        g.drawRoundRect(titleNameField.x, titleNameField.y, titleNameField.width, titleNameField.height, 8, 8);
        g.setColor(Color.WHITE); g.setFont(new Font("SansSerif", Font.BOLD, 18));
        String shown = nameInputText.isEmpty() ? lastUsedName : nameInputText;
        g.drawString(shown, titleNameField.x + 12, titleNameField.y + 23);
        if (titleNameFocus && (System.currentTimeMillis() / 500) % 2 == 0) {
            FontMetrics fm = g.getFontMetrics();
            g.fillRect(titleNameField.x + 12 + fm.stringWidth(shown) + 2, titleNameField.y + 6, 2, 22);
        }
        g.setStroke(STROKE_THIN);
    }
    void drawSettingsButton(Graphics2D g) {
        boolean hov = settingsBtn.contains(mouseX, mouseY);
        g.setColor(hov ? new Color(90, 100, 130) : new Color(55, 65, 85));
        g.fillRoundRect(settingsBtn.x, settingsBtn.y, settingsBtn.width, settingsBtn.height, 8, 8);
        g.setColor(new Color(150, 180, 220)); g.setStroke(new BasicStroke(1));
        g.drawRoundRect(settingsBtn.x, settingsBtn.y, settingsBtn.width, settingsBtn.height, 8, 8);
        g.setColor(Color.WHITE); g.setFont(new Font("SansSerif", Font.BOLD, 13));
        drawCentered(g, "⚙ Настройки управления", settingsBtn.x + settingsBtn.width / 2, settingsBtn.y + 20);
        g.setStroke(STROKE_THIN);
    }
    void drawToggle(Graphics2D g, Rectangle r, String label, boolean state, Color accent) {
        boolean hov = r.contains(mouseX, mouseY);
        g.setColor(hov ? rgba(55, 55, 80, 0.95) : rgba(30, 30, 50, 0.85));
        g.fillRoundRect(r.x, r.y, r.width, r.height, 8, 8);
        g.setColor(state ? accent : new Color(102, 102, 102));
        g.setStroke(new BasicStroke(2)); g.drawRoundRect(r.x, r.y, r.width, r.height, 8, 8);
        g.setColor(state ? Color.WHITE : new Color(200, 200, 200));
        g.setFont(new Font("SansSerif", Font.BOLD, 13));
        g.drawString(label, r.x + 12, r.y + r.height / 2 + 5);
        int swW = 44, swH = 20, swX = r.x + r.width - swW - 8, swY = r.y + (r.height - swH) / 2;
        g.setColor(state ? accent : new Color(85, 85, 85));
        g.fillRoundRect(swX, swY, swW, swH, swH, swH);
        int kx = state ? swX + swW - swH/2 - 2 : swX + swH/2 + 2;
        g.setColor(Color.WHITE);
        g.fillOval(kx - (swH/2 - 3), swY + swH/2 - (swH/2 - 3), swH - 6, swH - 6);
        g.setStroke(STROKE_THIN);
    }
    void drawMultiplayerMenu(Graphics2D g) {
        drawBackground(g);
        g.setColor(rgba(0, 0, 0, 0.85)); g.fillRect(0, 0, W, H);
        g.setColor(new Color(220, 150, 255));
        g.setFont(new Font("SansSerif", Font.BOLD, 44));
        drawCentered(g, "👥 МУЛЬТИПЛЕЕР", W/2, 65);
        g.setColor(Color.WHITE); g.setFont(new Font("SansSerif", Font.BOLD, 14));
        drawCentered(g, "Ваш IP: " + getLanIpAddress() + "  |  Порт PvP: " + LAN_PVP_PORT + "  |  Порт ЛБ: " + LAN_LB_PORT, W/2, 100);
        drawMpButton(g, mpLocalBtn, "🎮 PvP на одном ПК", "2 игрока, общая клавиатура", new Color(200, 120, 255));
        drawMpButton(g, mpLanHostBtn, "🌐 LAN PvP — Хост (2-4 игрока)", "Создать сервер на порту " + LAN_PVP_PORT, new Color(180, 140, 255));
        drawMpButton(g, mpLanJoinBtn, "🌐 LAN PvP — Присоединиться", "Введите IP хоста для подключения", new Color(160, 255, 140));
        boolean lbOn = lbServerRunning;
        drawMpButton(g, mpLbHostBtn,
            lbOn ? "🟢 Сервер лидерборда ВКЛ" : "🟢 LAN Лидерборд — Стать хостом",
            lbOn ? "Работает на " + getLanIpAddress() + ":" + LAN_LB_PORT : "Другие игроки смогут синхронизировать рекорды",
            lbOn ? new Color(100, 220, 100) : new Color(120, 180, 255));
        drawMpButton(g, mpLbSyncBtn, "🔄 LAN Лидерборд — Синхр. с IP", "Введите IP хоста, чтобы объединить рекорды", new Color(180, 200, 255));
        drawButton(g, mpBackBtn, "← Назад", new Color(60, 80, 140), new Color(80, 100, 170), new Color(100, 140, 200));
        if (lanStatusTimer > 0 && !lanStatusMessage.isEmpty()) {
            g.setColor(new Color(255, 220, 100)); g.setFont(new Font("SansSerif", Font.BOLD, 12));
            drawCentered(g, lanStatusMessage, W/2, H - 20);
        }
    }
    void drawMpButton(Graphics2D g, Rectangle r, String title, String subtitle, Color accent) {
        boolean hov = r.contains(mouseX, mouseY);
        g.setColor(hov ? new Color(75, 80, 105) : new Color(45, 50, 70));
        g.fillRoundRect(r.x, r.y, r.width, r.height, 10, 10);
        g.setColor(accent); g.setStroke(new BasicStroke(2));
        g.drawRoundRect(r.x, r.y, r.width, r.height, 10, 10);
        g.setColor(Color.WHITE); g.setFont(new Font("SansSerif", Font.BOLD, 16));
        g.drawString(title, r.x + 15, r.y + 24);
        g.setColor(new Color(200, 200, 210)); g.setFont(new Font("SansSerif", Font.PLAIN, 11));
        g.drawString(subtitle, r.x + 15, r.y + 40);
        g.setStroke(STROKE_THIN);
    }
    void drawLeaderboard(Graphics2D g) {
        drawBackground(g); g.setColor(rgba(0, 0, 0, 0.85)); g.fillRect(0, 0, W, H);
        g.setColor(new Color(255, 215, 0)); g.setFont(new Font("SansSerif", Font.BOLD, 40));
        drawCentered(g, "★ ЛИДЕРБОРД ★", W/2, 40);
        for (int i = 0; i < 4; i++) {
            boolean active = (leaderboardTab == i);
            Rectangle r = leaderboardTabRects[i];
            g.setColor(active ? new Color(200, 170, 60) : new Color(50, 45, 60));
            g.fillRoundRect(r.x, r.y, r.width, r.height, 8, 8);
            g.setColor(active ? Color.WHITE : new Color(180, 180, 180));
            g.setStroke(new BasicStroke(2)); g.drawRoundRect(r.x, r.y, r.width, r.height, 8, 8);
            g.setFont(new Font("SansSerif", Font.BOLD, 16));
            drawCentered(g, LB_MODES[i], r.x + r.width / 2, r.y + 26);
        }
        g.setStroke(STROKE_THIN);
        String mode = LB_MODES[leaderboardTab];
        List<LeaderboardEntry> list = leaderboards.getOrDefault(mode, new ArrayList<>());
        int y = 145;
        if (list.isEmpty()) {
            g.setColor(rgba(255, 255, 255, 0.5)); g.setFont(new Font("SansSerif", Font.BOLD, 20));
            drawCentered(g, "Пока нет записей!", W/2, y + 40);
        } else {
            for (int i = 0; i < list.size() && i < 8; i++) {
                LeaderboardEntry en = list.get(i);
                Color medal = i == 0 ? new Color(255, 215, 0) : i == 1 ? new Color(210, 210, 210) : i == 2 ? new Color(205, 127, 50) : new Color(150, 150, 150);
                g.setColor(medal); g.setFont(new Font("SansSerif", Font.BOLD, 24));
                g.drawString("#" + (i + 1), 90, y);
                g.setColor(Color.WHITE); g.setFont(new Font("SansSerif", Font.BOLD, 22));
                g.drawString(en.name, 190, y);
                g.setColor(new Color(255, 200, 100));
                g.drawString("" + en.score, W - 170, y);
                y += 34;
            }
        }
        drawButton(g, leaderboardBackBtn, "← Назад", new Color(60, 80, 140), new Color(80, 100, 170), new Color(100, 140, 200));
        g.setColor(rgba(255, 255, 255, 0.5)); g.setFont(new Font("SansSerif", Font.BOLD, 12));
        drawCentered(g, "← → вкладка | Esc — назад", W/2, H - 20);
    }
    void drawSettings(Graphics2D g) {
        drawBackground(g);
        g.setColor(rgba(0, 0, 0, 0.88)); g.fillRect(0, 0, W, H);
        g.setColor(new Color(255, 215, 0)); g.setFont(new Font("SansSerif", Font.BOLD, 34));
        drawCentered(g, "⚙ НАСТРОЙКИ УПРАВЛЕНИЯ", W/2, 38);
        for (int i = 0; i < 3; i++) {
            boolean active = settingsTab == i;
            Rectangle r = settingsTabRects[i];
            g.setColor(active ? new Color(200, 170, 60) : new Color(50, 45, 60));
            g.fillRoundRect(r.x, r.y, r.width, r.height, 8, 8);
            g.setColor(active ? Color.WHITE : new Color(180, 180, 180));
            g.setStroke(new BasicStroke(2)); g.drawRoundRect(r.x, r.y, r.width, r.height, 8, 8);
            g.setFont(new Font("SansSerif", Font.BOLD, 15));
            drawCentered(g, SETTINGS_TAB_NAMES[i], r.x + r.width / 2, r.y + 26);
        }
        g.setStroke(STROKE_THIN);
        String[] actions = SETTINGS_TABS[settingsTab];
        int startActionIndex = 0;
        if (settingsTab == 1) startActionIndex = 3;
        if (settingsTab == 2) startActionIndex = 7;
        for (int i = 0; i < actions.length; i++) {
            Rectangle r = settingsKeyBtns[i];
            int y = 160 + i * 50;
            g.setColor(Color.WHITE); g.setFont(new Font("SansSerif", Font.BOLD, 20));
            g.drawString(SETTINGS_ACTION_LABELS[startActionIndex + i], W/2 - 200, y + 27);
            boolean waiting = actions[i].equals(waitingForKey);
            boolean hov = r.contains(mouseX, mouseY);
            g.setColor(waiting ? new Color(200, 100, 50) : (hov ? new Color(70, 90, 130) : new Color(45, 55, 85)));
            g.fillRoundRect(r.x, r.y, r.width, r.height, 8, 8);
            g.setColor(waiting ? new Color(255, 200, 100) : new Color(120, 160, 220));
            g.setStroke(new BasicStroke(2)); g.drawRoundRect(r.x, r.y, r.width, r.height, 8, 8);
            g.setColor(Color.WHITE); g.setFont(new Font("SansSerif", Font.BOLD, 16));
            String keyText;
            if (waiting) keyText = "Нажми клавишу…";
            else {
                Integer code = keyBindings.get(actions[i]);
                keyText = code == null ? "?" : getKeyName(code);
            }
            FontMetrics fm = g.getFontMetrics();
            g.drawString(keyText, r.x + (r.width - fm.stringWidth(keyText)) / 2, r.y + 26);
        }
        drawButton(g, settingsBackBtn, "← Назад", new Color(60, 80, 140), new Color(80, 100, 170), new Color(100, 140, 200));
        drawButton(g, settingsResetBtn, "Сбросить все", new Color(150, 60, 50), new Color(180, 80, 70), new Color(200, 100, 90));
        g.setColor(rgba(255, 255, 255, 0.5)); g.setFont(new Font("SansSerif", Font.BOLD, 12));
        if (waitingForKey != null) {
            g.setColor(new Color(255, 200, 100)); g.setFont(new Font("SansSerif", Font.BOLD, 14));
            drawCentered(g, "Нажми любую клавишу, ESC — отмена", W/2, H - 20);
        } else {
            drawCentered(g, "← → вкладка | Клик по клавише → нажми новую | Esc — назад", W/2, H - 20);
        }
    }
    void drawPauseScreen(Graphics2D g) {
        g.setColor(rgba(0, 0, 0, 0.75)); g.fillRect(0, 0, W, H);
        g.setColor(Color.WHITE); g.setFont(new Font("SansSerif", Font.BOLD, 60));
        drawCentered(g, "ПАУЗА", W/2, H/2 - 140);
        drawButton(g, getResumeBtnRect(), "Продолжить", new Color(56, 142, 60), new Color(76, 175, 80), new Color(129, 199, 132));
        drawButton(g, getPauseRestartBtnRect(), "Начать с начала", new Color(25, 118, 210), new Color(33, 150, 243), new Color(100, 181, 246));
        drawButton(g, getPauseMenuBtnRect(), "Выйти в главное меню", new Color(230, 81, 0), new Color(255, 152, 0), new Color(255, 183, 77));
    }
    void drawGameOverScreen(Graphics2D g) {
        g.setColor(rgba(0, 0, 0, 0.85)); g.fillRect(0, 0, W, H);
        g.setColor(rgba(0, 0, 0, 0.6)); g.setFont(new Font("SansSerif", Font.BOLD, 54));
        drawCentered(g, "GAME OVER", W/2 + 4, 99);
        g.setColor(new Color(233, 69, 96)); drawCentered(g, "GAME OVER", W/2, 95);
        g.setColor(Color.WHITE); g.setFont(new Font("SansSerif", Font.BOLD, 26));
        drawCentered(g, "Твой счёт: " + score, W/2, 145);
        drawButton(g, restartBtnRect, "Начать сначала", new Color(56, 142, 60), new Color(76, 175, 80), new Color(129, 199, 132));
        drawButton(g, menuBtnRect, "Выйти на начальный экран", new Color(25, 118, 210), new Color(33, 150, 243), new Color(100, 181, 246));
        drawButton(g, buyBtnRect, "Купить жизни", new Color(230, 81, 0), new Color(255, 152, 0), new Color(255, 183, 77));
    }
    void drawButton(Graphics2D g, Rectangle r, String text, Color n, Color h, Color b) {
        boolean hov = r.contains(mouseX, mouseY);
        g.setColor(hov ? h : n); g.fillRoundRect(r.x, r.y, r.width, r.height, 10, 10);
        g.setColor(b); g.setStroke(new BasicStroke(2)); g.drawRoundRect(r.x, r.y, r.width, r.height, 10, 10);
        g.setColor(Color.WHITE); g.setFont(new Font("SansSerif", Font.BOLD, 18));
        FontMetrics fm = g.getFontMetrics();
        g.drawString(text, r.x + (r.width - fm.stringWidth(text)) / 2, r.y + (r.height + fm.getAscent() - fm.getDescent()) / 2);
        g.setStroke(STROKE_THIN);
    }
    void drawCentered(Graphics2D g, String text, int cx, int cy) {
        FontMetrics fm = g.getFontMetrics();
        g.drawString(text, cx - fm.stringWidth(text) / 2, cy);
    }
    void drawVictoryScreen(Graphics2D g) {
        GradientPaint grad = new GradientPaint(0, 0, new Color(50, 10, 10), 0, H, new Color(180, 120, 30));
        g.setPaint(grad); g.fillRect(0, 0, W, H);
        g.setColor(new Color(255, 215, 0)); g.setFont(new Font("SansSerif", Font.BOLD, 72));
        drawCentered(g, "ПОБЕДА!", W/2, 100);
        g.setColor(Color.WHITE); g.setFont(new Font("SansSerif", Font.BOLD, 26));
        drawCentered(g, svobodaMode ? "Грибок разнёс военкомат!" : "Грибок победил Нинтендо!", W/2, 145);
        long el = System.currentTimeMillis() - victoryStartTime;
        int s = Math.max(0, 7 - (int)(el / 1000));
        g.setColor(rgba(255, 255, 255, 0.8)); g.setFont(new Font("SansSerif", Font.BOLD, 20));
        drawCentered(g, "Игра закроется через " + s + " сек...", W/2, H - 30);
    }
    void drawUpgradeSelection(Graphics2D g) {
        g.setColor(rgba(0, 0, 0, 0.88)); g.fillRect(0, 0, W, H);
        g.setColor(new Color(255, 215, 0)); g.setFont(new Font("SansSerif", Font.BOLD, 44));
        drawCentered(g, "УЛУЧШЕНИЕ!", W/2, 60);
        int cw = 220, ch = 200, gap = 30;
        int startX = (W - (cw * 3 + gap * 2)) / 2;
        int cy = 150;
        for (int i = 0; i < currentUpgradeChoices.size(); i++) {
            int cx = startX + i * (cw + gap);
            drawUpgradeCard(g, cx, cy, cw, ch, currentUpgradeChoices.get(i), i);
        }
    }
    void drawUpgradeCard(Graphics2D g, int x, int y, int w, int h, Upgrade u, int idx) {
        boolean hov = mouseX > x && mouseX < x + w && mouseY > y && mouseY < y + h;
        g.setColor(hov ? new Color(60, 65, 90) : new Color(30, 35, 55));
        g.fillRoundRect(x, y, w, h, 15, 15);
        g.setColor(u.color); g.setStroke(new BasicStroke(hov ? 4 : 2));
        g.drawRoundRect(x, y, w, h, 15, 15);
        g.setColor(u.color); g.fillOval(x + w/2 - 30, y + 25, 60, 60);
        g.setColor(Color.WHITE); g.setFont(new Font("SansSerif", Font.BOLD, 17));
        FontMetrics fm = g.getFontMetrics();
        g.drawString(u.name, x + w/2 - fm.stringWidth(u.name)/2, y + 122);
        g.setColor(new Color(200, 200, 200)); g.setFont(new Font("SansSerif", Font.PLAIN, 13));
        fm = g.getFontMetrics();
        g.drawString(u.desc, x + w/2 - fm.stringWidth(u.desc)/2, y + 152);
        g.setColor(u.color); g.setFont(new Font("SansSerif", Font.BOLD, 14));
        g.drawString("[" + (idx + 1) + "]", x + 12, y + h - 12);
        g.setStroke(STROKE_THIN);
    }

    // ==================== INPUT ====================
    @Override public void keyPressed(KeyEvent e) {
        if (e.getKeyCode() == KeyEvent.VK_F11) { toggleFullscreen(); return; }
        if (screenState == ScreenState.MULTIPLAYER_MENU) {
            if (e.getKeyCode() == KeyEvent.VK_ESCAPE) { screenState = ScreenState.TITLE; titleTime = 0; return; }
            return;
        }
        if (screenState == ScreenState.SETTINGS) {
            if (waitingForKey != null) {
                if (e.getKeyCode() == KeyEvent.VK_ESCAPE) { waitingForKey = null; return; }
                keyBindings.put(waitingForKey, e.getKeyCode());
                saveSettings();
                waitingForKey = null;
                return;
            }
            if (e.getKeyCode() == KeyEvent.VK_ESCAPE) { returnToTitle(); return; }
            if (e.getKeyCode() == KeyEvent.VK_LEFT) { settingsTab = (settingsTab + 2) % 3; updateButtonRects(); }
            if (e.getKeyCode() == KeyEvent.VK_RIGHT) { settingsTab = (settingsTab + 1) % 3; updateButtonRects(); }
            return;
        }
        if (screenState == ScreenState.LAN_IP_INPUT) {
            if (e.getKeyCode() == KeyEvent.VK_ESCAPE) { returnToTitle(); return; }
            if (e.getKeyCode() == KeyEvent.VK_ENTER) {
                if (lanIpPurpose == 0) { syncLeaderboardFromLan(lanIpInput); returnToTitle(); }
                else if (lanIpPurpose == 1) { joinLanPvp(lanIpInput); }
                return;
            }
            return;
        }
        if (screenState == ScreenState.LAN_HOST_LOBBY) {
            if (e.getKeyCode() == KeyEvent.VK_ESCAPE) { returnToTitle(); return; }
            if (e.getKeyCode() == KeyEvent.VK_ENTER && lanPlayers.size() >= 2) {
                W = PVP_W; H = PVP_H; GROUND = PVP_H - 60;
                screenState = ScreenState.LAN_PVP_PLAYING;
                keys.clear();
                return;
            }
            keys.add(e.getKeyCode());
            return;
        }
        if (screenState == ScreenState.LAN_PVP_PLAYING) {
            if (e.getKeyCode() == KeyEvent.VK_ESCAPE) { returnToTitle(); return; }
            keys.add(e.getKeyCode());
            return;
        }
        if (screenState == ScreenState.LEADERBOARD) {
            if (e.getKeyCode() == KeyEvent.VK_ESCAPE) { returnToTitle(); return; }
            if (e.getKeyCode() == KeyEvent.VK_LEFT) leaderboardTab = (leaderboardTab + 3) % 4;
            if (e.getKeyCode() == KeyEvent.VK_RIGHT) leaderboardTab = (leaderboardTab + 1) % 4;
            return;
        }
        if (screenState == ScreenState.PVP_NAME_INPUT) {
            if (e.getKeyCode() == KeyEvent.VK_ESCAPE) { returnToTitle(); return; }
            if (e.getKeyCode() == KeyEvent.VK_TAB) { pvpFocusField = pvpFocusField == 1 ? 2 : 1; return; }
            if (e.getKeyCode() == KeyEvent.VK_ENTER) { startPvpRound(); return; }
            return;
        }
        if (screenState == ScreenState.PVP_PLAYING) {
            if (e.getKeyCode() == KeyEvent.VK_ESCAPE) { pvpPaused = !pvpPaused; pvpHoldExitTimer = 0; return; }
            keys.add(e.getKeyCode());
            return;
        }
        if (screenState == ScreenState.PVP_RESULT) {
            if (e.getKeyCode() == KeyEvent.VK_SPACE || e.getKeyCode() == KeyEvent.VK_ENTER) returnToTitle();
            return;
        }
        if (e.getKeyCode() == KeyEvent.VK_ESCAPE) {
            if (screenState == ScreenState.PLAYING) { screenState = ScreenState.PAUSED; mousePressed = false; return; }
            if (screenState == ScreenState.PAUSED) { screenState = ScreenState.PLAYING; return; }
            if (screenState == ScreenState.GAME_OVER) { returnToTitle(); return; }
        }
        if (screenState == ScreenState.UPGRADE_SELECT) {
            if (e.getKeyCode() == KeyEvent.VK_1) selectUpgrade(0);
            if (e.getKeyCode() == KeyEvent.VK_2) selectUpgrade(1);
            if (e.getKeyCode() == KeyEvent.VK_3) selectUpgrade(2);
            return;
        }
        keys.add(e.getKeyCode());
        if (screenState == ScreenState.TITLE) {
            if (titleNameFocus) return;
            if (e.getKeyCode() == KeyEvent.VK_SPACE || e.getKeyCode() == KeyEvent.VK_ENTER) {
                startSinglePlayerWithName();
                return;
            }
            return;
        }
        if (screenState == ScreenState.GAME_OVER) {
            if (e.getKeyCode() == KeyEvent.VK_SPACE || e.getKeyCode() == KeyEvent.VK_ENTER) startGame();
        }
    }
    @Override public void keyReleased(KeyEvent e) { keys.remove(e.getKeyCode()); }
    @Override public void keyTyped(KeyEvent e) {
        if (screenState == ScreenState.LAN_IP_INPUT) {
            char c = e.getKeyChar();
            if (c == '\b') { if (lanIpInput.length() > 0) lanIpInput = lanIpInput.substring(0, lanIpInput.length() - 1); }
            else if ((c >= '0' && c <= '9') || c == '.') { if (lanIpInput.length() < 15) lanIpInput += c; }
            return;
        }
        if (screenState == ScreenState.TITLE && titleNameFocus) {
            char c = e.getKeyChar();
            if (c == '\b') {
                if (nameInputText.length() > 0) nameInputText = nameInputText.substring(0, nameInputText.length() - 1);
            } else if (c >= 32 && c != 127 && !e.isControlDown()) {
                if (nameInputText.length() < 16) nameInputText += c;
            }
            return;
        }
        if (screenState == ScreenState.PVP_NAME_INPUT && pvpFocusField > 0) {
            char c = e.getKeyChar();
            if (c == '\b') {
                if (pvpFocusField == 1 && pvpP1Name.length() > 0) pvpP1Name = pvpP1Name.substring(0, pvpP1Name.length() - 1);
                else if (pvpFocusField == 2 && pvpP2Name.length() > 0) pvpP2Name = pvpP2Name.substring(0, pvpP2Name.length() - 1);
            } else if (c >= 32 && c != 127 && !e.isControlDown()) {
                if (pvpFocusField == 1 && pvpP1Name.length() < 12) pvpP1Name += c;
                else if (pvpFocusField == 2 && pvpP2Name.length() < 12) pvpP2Name += c;
            }
        }
    }
    @Override public void mouseClicked(MouseEvent e) {
        int mx = toLogicalX(e.getX()), my = toLogicalY(e.getY());
        if (screenState == ScreenState.MULTIPLAYER_MENU) {
            if (mpLocalBtn.contains(mx, my)) {
                screenState = ScreenState.PVP_NAME_INPUT;
                pvpFocusField = 0; pvpP1Name = "Игрок 1"; pvpP2Name = "Игрок 2";
                return;
            }
            if (mpLanHostBtn.contains(mx, my)) { startLanPvpHost(); return; }
            if (mpLanJoinBtn.contains(mx, my)) { lanIpPurpose = 1; lanIpInput = ""; screenState = ScreenState.LAN_IP_INPUT; return; }
            if (mpLbHostBtn.contains(mx, my)) { startLeaderboardServer(); return; }
            if (mpLbSyncBtn.contains(mx, my)) { lanIpPurpose = 0; lanIpInput = ""; screenState = ScreenState.LAN_IP_INPUT; return; }
            if (mpBackBtn.contains(mx, my)) { screenState = ScreenState.TITLE; titleTime = 0; return; }
            return;
        }
        if (screenState == ScreenState.SETTINGS) {
            if (waitingForKey != null) { waitingForKey = null; return; }
            for (int i = 0; i < 3; i++) {
                if (settingsTabRects[i].contains(mx, my)) { settingsTab = i; updateButtonRects(); return; }
            }
            String[] actions = SETTINGS_TABS[settingsTab];
            for (int i = 0; i < actions.length; i++) {
                if (settingsKeyBtns[i].contains(mx, my)) { waitingForKey = actions[i]; return; }
            }
            if (settingsBackBtn.contains(mx, my)) { returnToTitle(); return; }
            if (settingsResetBtn.contains(mx, my)) { resetSettingsToDefaults(); return; }
            return;
        }
        if (screenState == ScreenState.LAN_IP_INPUT) {
            if (lanIpOkBtn.contains(mx, my)) {
                if (lanIpPurpose == 0) { syncLeaderboardFromLan(lanIpInput); returnToTitle(); }
                else if (lanIpPurpose == 1) { joinLanPvp(lanIpInput); }
            } else if (lanCancelBtn.contains(mx, my)) { returnToTitle(); }
            return;
        }
        if (screenState == ScreenState.LAN_HOST_LOBBY) {
            if (lanCancelBtn.contains(mx, my)) { returnToTitle(); return; }
            if (lanStartBtn.contains(mx, my) && lanPlayers.size() >= 2) {
                W = PVP_W; H = PVP_H; GROUND = PVP_H - 60;
                screenState = ScreenState.LAN_PVP_PLAYING;
                keys.clear();
                return;
            }
            return;
        }
        if (screenState == ScreenState.LAN_PVP_PLAYING) return;
        if (screenState == ScreenState.LEADERBOARD) {
            for (int i = 0; i < 4; i++) if (leaderboardTabRects[i].contains(mx, my)) { leaderboardTab = i; return; }
            if (leaderboardBackBtn.contains(mx, my)) { returnToTitle(); return; }
            return;
        }
        if (screenState == ScreenState.PVP_NAME_INPUT) {
            if (pvpP1NameRect.contains(mx, my)) { pvpFocusField = 1; return; }
            if (pvpP2NameRect.contains(mx, my)) { pvpFocusField = 2; return; }
            for (int i = 0; i < 5; i++) {
                if (pvpP1ColorRects[i].contains(mx, my)) { pvpP1Hat = i; return; }
                if (pvpP2ColorRects[i].contains(mx, my)) { pvpP2Hat = i; return; }
            }
            if (pvpStartBtnRect.contains(mx, my)) startPvpRound();
            return;
        }
        if (screenState == ScreenState.PVP_RESULT) { returnToTitle(); return; }
        if (screenState == ScreenState.UPGRADE_SELECT) {
            int cw = 220, ch = 200, gap = 30;
            int startX = (W - (cw * 3 + gap * 2)) / 2;
            int cy = 150;
            for (int i = 0; i < currentUpgradeChoices.size(); i++) {
                int cx = startX + i * (cw + gap);
                if (mx >= cx && mx <= cx + cw && my >= cy && my <= cy + ch) { selectUpgrade(i); return; }
            }
            return;
        }
        if (screenState == ScreenState.TITLE) {
            if (settingsBtn.contains(mx, my)) {
                screenState = ScreenState.SETTINGS; settingsTab = 0; waitingForKey = null; titleNameFocus = false;
                updateButtonRects(); return;
            }
            if (titleNameField.contains(mx, my)) { titleNameFocus = true; requestFocusInWindow(); return; }
            titleNameFocus = false;
            if (leaderboardBtn.contains(mx, my)) { screenState = ScreenState.LEADERBOARD; leaderboardTab = 0; return; }
            if (multiplayerBtn.contains(mx, my)) { screenState = ScreenState.MULTIPLAYER_MENU; return; }
            if (mishaToggleRect.contains(mx, my)) { mishaMode = !mishaMode; if (mishaMode) svobodaMode = false; }
            if (svobodaToggleRect.contains(mx, my)) { svobodaMode = !svobodaMode; if (svobodaMode) mishaMode = false; }
        }
        if (screenState == ScreenState.PAUSED) {
            if (getResumeBtnRect().contains(mx, my)) screenState = ScreenState.PLAYING;
            else if (getPauseRestartBtnRect().contains(mx, my)) startGame();
            else if (getPauseMenuBtnRect().contains(mx, my)) { returnToTitle(); }
        }
        if (screenState == ScreenState.GAME_OVER) {
            if (restartBtnRect.contains(mx, my)) startGame();
            else if (menuBtnRect.contains(mx, my)) { returnToTitle(); }
            else if (buyBtnRect.contains(mx, my)) {
                try { Desktop.getDesktop().browse(new URI(WIKI_LUDOMANIA)); }
                catch (Exception ex) { JOptionPane.showMessageDialog(this, "Ссылка: " + WIKI_LUDOMANIA); }
            }
        }
    }
    @Override public void mousePressed(MouseEvent e) {
        if (e.getButton() == MouseEvent.BUTTON1 && screenState == ScreenState.PLAYING && svobodaMode) mousePressed = true;
    }
    @Override public void mouseReleased(MouseEvent e) {
        if (e.getButton() == MouseEvent.BUTTON1) mousePressed = false;
    }
    @Override public void mouseMoved(MouseEvent e) {
        mouseX = toLogicalX(e.getX());
        mouseY = toLogicalY(e.getY());
        boolean clickable = false;
        if (screenState == ScreenState.TITLE && (mishaToggleRect.contains(mouseX, mouseY) || svobodaToggleRect.contains(mouseX, mouseY) ||
            multiplayerBtn.contains(mouseX, mouseY) || leaderboardBtn.contains(mouseX, mouseY) ||
            settingsBtn.contains(mouseX, mouseY))) clickable = true;
        if (screenState == ScreenState.MULTIPLAYER_MENU && (mpLocalBtn.contains(mouseX, mouseY) ||
            mpLanHostBtn.contains(mouseX, mouseY) || mpLanJoinBtn.contains(mouseX, mouseY) ||
            mpLbHostBtn.contains(mouseX, mouseY) || mpLbSyncBtn.contains(mouseX, mouseY) ||
            mpBackBtn.contains(mouseX, mouseY))) clickable = true;
        if (screenState == ScreenState.TITLE && titleNameField.contains(mouseX, mouseY)) {
            setCursor(Cursor.getPredefinedCursor(Cursor.TEXT_CURSOR)); return;
        }
        if (screenState == ScreenState.LEADERBOARD && (leaderboardBackBtn.contains(mouseX, mouseY) || isOnLeaderboardTab(mouseX, mouseY))) clickable = true;
        if (screenState == ScreenState.PAUSED && (getResumeBtnRect().contains(mouseX, mouseY) || getPauseRestartBtnRect().contains(mouseX, mouseY) || getPauseMenuBtnRect().contains(mouseX, mouseY))) clickable = true;
        if (screenState == ScreenState.GAME_OVER && (restartBtnRect.contains(mouseX, mouseY) || menuBtnRect.contains(mouseX, mouseY) || buyBtnRect.contains(mouseX, mouseY))) clickable = true;
        if (screenState == ScreenState.LAN_IP_INPUT && (lanIpOkBtn.contains(mouseX, mouseY) || lanCancelBtn.contains(mouseX, mouseY))) clickable = true;
        if (screenState == ScreenState.LAN_HOST_LOBBY && (lanCancelBtn.contains(mouseX, mouseY) || (lanPlayers.size() >= 2 && lanStartBtn.contains(mouseX, mouseY)))) clickable = true;
        if (screenState == ScreenState.SETTINGS) {
            boolean cl = settingsBackBtn.contains(mouseX, mouseY) || settingsResetBtn.contains(mouseX, mouseY);
            for (int i = 0; i < 3; i++) if (settingsTabRects[i].contains(mouseX, mouseY)) cl = true;
            String[] actions = SETTINGS_TABS[settingsTab];
            for (int i = 0; i < actions.length; i++) if (settingsKeyBtns[i].contains(mouseX, mouseY)) cl = true;
            setCursor(Cursor.getPredefinedCursor(cl ? Cursor.HAND_CURSOR : Cursor.DEFAULT_CURSOR));
            return;
        }
        if (screenState == ScreenState.UPGRADE_SELECT) { setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)); return; }
        if (screenState == ScreenState.PVP_NAME_INPUT) {
            boolean cl = pvpP1NameRect.contains(mouseX, mouseY) || pvpP2NameRect.contains(mouseX, mouseY) || pvpStartBtnRect.contains(mouseX, mouseY);
            for (int i = 0; i < 5; i++) if (pvpP1ColorRects[i].contains(mouseX, mouseY) || pvpP2ColorRects[i].contains(mouseX, mouseY)) cl = true;
            setCursor(Cursor.getPredefinedCursor(cl ? Cursor.HAND_CURSOR : Cursor.TEXT_CURSOR));
            return;
        }
        if (screenState == ScreenState.PLAYING && svobodaMode) { setCursor(Cursor.getPredefinedCursor(Cursor.CROSSHAIR_CURSOR)); return; }
        setCursor(Cursor.getPredefinedCursor(clickable ? Cursor.HAND_CURSOR : Cursor.DEFAULT_CURSOR));
    }
    @Override public void mouseEntered(MouseEvent e) {}
    @Override public void mouseExited(MouseEvent e) {}
    @Override public void mouseDragged(MouseEvent e) {}
}
