package com.projectoverseer;

import com.badlogic.gdx.*;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.ScreenUtils;
import com.badlogic.gdx.utils.Timer;
import com.badlogic.gdx.utils.viewport.FitViewport;
import com.esotericsoftware.kryonet.Client;
import com.esotericsoftware.kryonet.Connection;
import com.esotericsoftware.kryonet.Listener;
import com.projectoverseer.config.ClientConfig;
import com.projectoverseer.entities.Player;
import com.projectoverseer.environment.DayNightRenderer;
import com.projectoverseer.environment.WeatherRenderer;
import com.projectoverseer.gameplay.InventoryController;
import com.projectoverseer.gameplay.ItemStack;
import com.projectoverseer.shared.Network;
import com.projectoverseer.shared.Network.*;
import com.projectoverseer.shared.chat.ChatMessage;
import com.projectoverseer.shared.player.JoinRejected;
import com.projectoverseer.shared.player.JoinRequest;
import com.projectoverseer.shared.player.PlayerName;
import com.projectoverseer.shared.world.*;
import com.projectoverseer.shared.world.generation.WorldGenerator;
import com.projectoverseer.ui.*;
import com.projectoverseer.world.MobRenderer;
import com.projectoverseer.world.TileRenderer;
import com.projectoverseer.world.WorldObjectRenderer;
import com.projectoverseer.ui.InventoryMenu;
import com.projectoverseer.gameplay.PlacementSyncController;
import com.projectoverseer.shared.placement.PlacementMap;
import com.projectoverseer.shared.placement.PlacementProtocol.PlacedObjectSync;
import com.projectoverseer.shared.placement.PlacementProtocol.PlacedObjectRemoved;
import com.projectoverseer.shared.placement.PlacementProtocol.PlacementRejected;
import com.projectoverseer.gameplay.PlacementPreviewController;
import com.projectoverseer.gameplay.PlacementPreviewController.Preview;
import com.projectoverseer.shared.placement.PlacementActors;
import com.projectoverseer.shared.placement.PlacementKey.Bounds;
import com.projectoverseer.shared.placement.PlacementRules;
import com.projectoverseer.shared.placement.PlacementProtocol.PlaceObjectRequest;
import com.projectoverseer.shared.items.ItemType;
import com.projectoverseer.shared.placement.PlacedObject;
import com.projectoverseer.shared.placement.PlacementProtocol.InteractObjectRequest;
import com.projectoverseer.shared.placement.PlacementAnchor;
import com.projectoverseer.shared.placement.PlacementKey;
import com.projectoverseer.shared.placement.PlacementProtocol.HitObjectRequest;
import com.projectoverseer.shared.placement.PlacementProtocol.PlacedObjectHit;
import com.projectoverseer.shared.placement.PlacementProtocol.LightCampfireRequest;

import java.io.IOException;
import java.util.*;


/**
 * {@link com.badlogic.gdx.ApplicationListener} implementation shared by all platforms.
 */
public class Main extends ApplicationAdapter {
    private enum GameState {
        MENU,
        CONNECTING,
        PLAYING,
        DEAD,
        VICTORY
    }

    private Client client;
    private SpriteBatch batch;
    private MainMenu menu;
    private GameState gameState = GameState.MENU;
    private RespawnScreen respawnScreen;

    private volatile int currentDay = 1;
    private volatile boolean isNight = false;
    private DayNightRenderer dayNightRenderer;

    private OrthographicCamera camera;
    private FitViewport viewport;

    private Player player;
    private final Map<Integer, Player> otherPlayers = new HashMap<>();
    private final Map<Integer, Long> movementRevisions = new HashMap<>();
    private final Map<String, MobSnapshot> mobs = new HashMap<>();
    private final PlacementMap placements = new PlacementMap();
    private final PlacementSyncController placementSync =
        new PlacementSyncController(placements);
    private final PlacementPreviewController placementPreview =
        new PlacementPreviewController(
            new PlacementRules(placements, this::loadedChunkAt),
            this::placementActors
        );

    private final Vector2 hudPoint = new Vector2();
    private final Vector3 worldPoint = new Vector3();
    private volatile long connectionGeneration;
    private TileRenderer tileRenderer;
    private WorldObjectRenderer worldObjectRenderer;
    private MobRenderer mobRenderer;

    private ChunkManager chunkManager;
    private static final int CHUNK_LOAD_RADIUS = ClientConfig.getInt("world.chunk.load.radius", 2);
    private static final int CHUNK_UNLOAD_RADIUS = ClientConfig.getInt("world.chunk.unload.radius", 3);
    private int lastChunkX = Integer.MIN_VALUE;
    private int lastChunkY = Integer.MIN_VALUE;
    private List<Chunk> chunks;

    private ItemIconRegistry itemIcons;
    private GameHUD hud;
    private CraftingMenu craftingMenu;
    private InventoryController inventoryController;
    private InventoryMenu inventoryMenu;
    private ChatUI chatUI;
    private InputMultiplexer gameplayInput;

    private volatile boolean isConnected;
    private volatile int playerId = -1;
    private float positionUpdateTimer;
    private float damageShakeTime;
    private float damageShakeDuration;
    private float damageShakeStrength;
    private Timer.Task welcomeTimeout;
    private String connectionError;

    private final Set<Long> destroyedResources = new HashSet<>();
    private final Set<Long> depletedBerryBushes = new HashSet<>();
    private final Set<Long> extinguishedCampfires = new HashSet<>();

    private volatile WeatherType currentWeather = WeatherType.CLEAR;
    private WeatherRenderer weatherRenderer;

    @Override
    public void create() {
        batch = new SpriteBatch();
        camera = new OrthographicCamera();
        int camWidth = ClientConfig.getInt("camera.viewport.width", 640);
        int camHeight = ClientConfig.getInt("camera.viewport.height", 360);
        viewport = new FitViewport(camWidth, camHeight, camera);
        tileRenderer = new TileRenderer();
        itemIcons = new ItemIconRegistry();
        worldObjectRenderer = new WorldObjectRenderer(itemIcons);
        mobRenderer = new MobRenderer();
        chunks = List.of();
        dayNightRenderer = new DayNightRenderer();
        weatherRenderer = new WeatherRenderer();

        itemIcons = new ItemIconRegistry();

        createClient();

        hud = new GameHUD(
            player.getStats(),
            player.getInventory(),
            itemIcons
        );

        inventoryMenu = new InventoryMenu(
            hud,
            player.getInventory(),
            inventoryController,
            itemIcons
        );

        craftingMenu = new CraftingMenu(
            hud.getStage(),
            player.getInventory(),
            itemIcons,
            itemId -> {
                if (isConnected
                    && gameState == GameState.PLAYING
                    && player.getStats().getHealth() > 0) {

                    client.sendTCP(new CraftRequest(itemId));
                }
            }
        );
        chatUI = new ChatUI(
            hud.getStage(),
            text -> {
                if (isConnected && gameState == GameState.PLAYING) {
                    client.sendTCP(new ChatMessage(text));
                }
            }
        );

        gameplayInput = new InputMultiplexer(
            new InputAdapter() {
                @Override
                public boolean keyTyped(char character) {
                    if (character == '/'
                        && gameState == GameState.PLAYING
                        && !craftingMenu.isOpen()
                        && !inventoryMenu.isOpen()
                        && !chatUI.isTyping()) {

                        chatUI.open();
                        return true;
                    }

                    return false;
                }
            },
            hud.getStage()
        );


        menu = new MainMenu(this::connectToServer);
        menu.show("Choose Play to connect to the server.");

        respawnScreen = new RespawnScreen(() -> {
            Gdx.app.log("Combat", "Respawn requested.");
            client.sendTCP(new RespawnRequest());
        });
    }

    private static long resourceKey(int tileX, int tileY) {
        return ((long) tileX << 32)
            | (tileY & 0xFFFFFFFFL);
    }

    private void createClient() {
        client = new Client();
        client.start();
        Network.register(client);

        player = new Player(true, itemIcons, placements);
        inventoryController = new InventoryController(
            player.getInventory(),
            this::sendInventoryMove
        );

        client.addListener(new Listener() {
            @Override
            public void received(Connection connection, Object object) {
                if (object instanceof Ping) {
                    Ping ping = (Ping) object;
                    System.out.println("CLIENT: Received from server -> " + ping.message);
                } else if (object instanceof Welcome) {
                    Welcome welcome = (Welcome) object;
                    // Keep GL-facing state and the generated map on the render thread.
                    Gdx.app.postRunnable(() -> acceptWelcome(connection, welcome));
                } else if (object instanceof PlayerPosition) {
                    PlayerPosition position = (PlayerPosition) object;
                    Gdx.app.postRunnable(() -> {
                        long known = movementRevisions.getOrDefault(position.playerId, 0L);
                        if (position.movementRevision < known) return;
                        movementRevisions.put(position.playerId, position.movementRevision);
                        if (position.playerId == playerId) {
                            if (position.correction) {
                                player.setRemoteState(position.x, position.y, position.direction, false);
                            }
                        } else {
                            Player remote = otherPlayers.computeIfAbsent(
                                position.playerId,
                                id -> new Player(false, itemIcons, placements)
                            );
                            if (position.correction) {
                                remote.setRemoteState(position.x, position.y, position.direction, position.moving);
                            } else {
                                remote.interpolateRemoteState(position.x, position.y, position.direction, position.moving);
                            }
                            remote.setHeldItem(position.heldItemId);
                        }
                    });
                } else if (object instanceof PlayerLeft) {
                    int leftId = ((PlayerLeft) object).playerId;
                    Gdx.app.postRunnable(() -> {
                        Player removed = otherPlayers.remove(leftId);
                        movementRevisions.remove(leftId);
                        if (removed != null) removed.dispose();
                    });
                } else if (object instanceof MobSync sync) {
                    if (sync.mobs != null) {
                        Gdx.app.postRunnable(() -> applyMobSync(sync));
                    }
                } else if (object instanceof TimeSync) {
                    TimeSync sync = (TimeSync) object;
                    currentDay = sync.currentDay;
                    isNight = sync.isNight;
                } else if (object instanceof GameEnd) {
                    GameEnd end = (GameEnd) object;
                    if (end.isVictory) {
                        Gdx.app.postRunnable(() -> {
                            if (gameState == GameState.DEAD) {
                                respawnScreen.hide();
                            }

                            inventoryMenu.hide();
                            gameState = GameState.VICTORY;
                        });
                    }
                } else if (object instanceof TreeRemoved removed) {
                    int tileX = removed.tileX;
                    int tileY = removed.tileY;
                    Gdx.app.postRunnable(() -> {
                        removeTreeFromWorld(tileX, tileY);
                    });
                } else if (object instanceof TreeHit hit) {

                    Gdx.app.postRunnable(() -> {
                        worldObjectRenderer.triggerResourceShake(
                            hit.tileX,
                            hit.tileY
                        );
                        worldObjectRenderer.triggerImpact(hit.tileX, hit.tileY, true);
                    });
                } else if (object instanceof RockHit hit) {

                    Gdx.app.postRunnable(() -> {
                        worldObjectRenderer.triggerResourceShake(
                            hit.tileX,
                            hit.tileY
                        );
                        worldObjectRenderer.triggerImpact(hit.tileX, hit.tileY, false);
                    });

                } else if (object instanceof RockRemoved removed) {

                    Gdx.app.postRunnable(() -> {
                        removeRockFromWorld(
                            removed.tileX,
                            removed.tileY
                        );
                    });

                } else if (object instanceof BerryBushUpdated updated) {
                    Gdx.app.postRunnable(() -> {
                        if (updated.count == 0) {
                            depletedBerryBushes.add(
                                resourceKey(updated.tileX, updated.tileY)
                            );
                        }

                        updateBerryBushInWorld(
                            updated.tileX,
                            updated.tileY,
                            updated.count
                        );
                    });
                } else if (object instanceof CampfireHit hit) {
                    Gdx.app.postRunnable(() -> {
                        worldObjectRenderer.triggerResourceShake(
                            hit.tileX,
                            hit.tileY
                        );
                    });
                } else if (object instanceof CampfireRemoved removed) {
                    postSessionUpdate(connection, () -> {
                        removeCampfireFromWorld(
                            removed.tileX,
                            removed.tileY
                        );
                    });
                } else if (object instanceof PlayerHealth health) {
                    Gdx.app.postRunnable(() -> {
                        if (health.playerId != playerId || !isConnected) return;
                        int previousHealth = player.getStats().getHealth();
                        player.getStats().setHealth((int) Math.ceil(health.health));
                        if (player.getStats().getHealth() < previousHealth) {
                            damageShakeTime = 0.22f;
                            damageShakeDuration = damageShakeTime;
                            damageShakeStrength = 5f;
                        }
                        Gdx.app.log("Combat", "Health: " + health.health);

                        if (health.health <= 0 && gameState != GameState.DEAD) {
                            Gdx.app.log("Combat", "Death detected. Current state: " + gameState);
                            player.setRemoteState(health.x, health.y, player.getDirection(), false);
                            gameState = GameState.DEAD;
                            inventoryMenu.hide();
                            craftingMenu.hide();
                            chatUI.close();
                            respawnScreen.show();
                            Gdx.app.log("Combat", "Player died. Waiting for respawn.");
                        } else if (health.health > 0 && gameState == GameState.DEAD) {
                            player.setRemoteState(health.x, health.y, player.getDirection(), false);
                            gameState = GameState.PLAYING;
                            respawnScreen.hide();
                            Gdx.input.setInputProcessor(gameplayInput);
                            Gdx.app.log("Combat", "Player respawned.");
                        }
                    });
                } else if (object instanceof PlayerHunger hunger) {
                    Gdx.app.postRunnable(() -> {
                        if (hunger.playerId != playerId || !isConnected) return;

                        player.getStats().setHunger(Math.round(hunger.hunger));

                        Gdx.app.log("Survival", "Hunger depleted: " + hunger.hunger);
                    });
                } else if (object instanceof AttackAccepted attack) {
                    Gdx.app.postRunnable(() -> {
                        Player attacker;
                        if (attack.playerId == playerId) {
                            attacker = player;
                            Gdx.app.log("Combat", "Attack accepted: "
                                + (attack.itemId.isEmpty() ? "unarmed" : attack.itemId));
                        } else {
                            attacker = otherPlayers.computeIfAbsent(
                                attack.playerId,
                                id -> new Player(false, itemIcons, placements)
                            );
                        }
                        attacker.triggerAttack(attack.itemId);
                    });
                } else if (object instanceof InventorySync sync) {
                    postSessionUpdate(connection, () -> {
                        if (inventoryController.apply(sync)) {
                            craftingMenu.refresh();
                            inventoryMenu.refresh();
                        }
                    });
                } else if (object instanceof PlacedObjectSync sync) {
                    postSessionUpdate(
                        connection,
                        () -> placementSync.apply(sync)
                    );

                } else if (object instanceof PlacedObjectHit hit) {
                    postSessionUpdate(connection, () -> {
                        PlacedObject target = placements.get(hit.key());

                        if (target != null && target.id() == hit.objectId()) {
                            worldObjectRenderer.triggerStructureImpact(target);
                        }
                    });

                } else if (object instanceof PlacedObjectRemoved removed) {
                    postSessionUpdate(
                        connection,
                        () -> placementSync.apply(removed)
                    );
                } else if (object instanceof PlacementRejected rejected) {
                    postSessionUpdate(connection, () -> Gdx.app.log(
                        "Placement",
                        "Rejected " + rejected.key() + " (" + rejected.reason() + ")"
                    ));
                } else if (object instanceof CraftResult result) {
                    if (result.success) {
                        System.out.println(
                            "CLIENT: Crafted " + result.itemId
                        );
                    } else {
                        System.out.println(
                            "CLIENT: Craft failed for " + result.itemId
                        );
                    }
                } else if (object instanceof ChatMessage message) {
                    String senderName = message.playerName;
                    String text = message.text;

                    Gdx.app.postRunnable(() -> {
                        if (!connection.isConnected() || !isConnected) {
                            return;
                        }

                        chatUI.addMessage(senderName, text);
                    });
                } else if (object instanceof JoinRejected rejected) {
                    String reason = rejected.reason;

                    Gdx.app.postRunnable(() -> {
                        if (gameState != GameState.CONNECTING) {
                            return;
                        }

                        connectionError = reason == null || reason.isBlank()
                            ? "Player name was rejected."
                            : reason;

                        client.close();
                        showMenu(connectionError);
                    });
                } else if (object instanceof WeatherSync sync) {
                    postSessionUpdate(connection, () -> {
                        currentWeather = sync.weatherType;
                    });
                } else if (object instanceof CampfireUpdated updated) {
                    postSessionUpdate(connection, () -> {
                        long key = resourceKey(updated.tileX, updated.tileY);
                        if (updated.count == 0) {
                            extinguishedCampfires.add(key);
                        } else {
                            extinguishedCampfires.remove(key);
                        }
                        updateCampfireInWorld(
                            updated.tileX,
                            updated.tileY,
                            updated.count
                        );
                    });
                }
            }

            @Override
            public void disconnected(Connection connection) {
                System.out.println("CLIENT: Lost connection to server!");
                isConnected = false;
                playerId = -1;

                Gdx.app.postRunnable(() -> {
                    disposeOtherPlayers();

                    if (gameState == GameState.VICTORY) {
                        float victoryDisplaySec = ClientConfig.getFloat("ui.victory.display.seconds", 10f);
                        Timer.schedule(new Timer.Task() {
                            @Override
                            public void run() {
                                showMenu("Victory! Ready for another round?");
                            }
                        }, victoryDisplaySec);
                    } else {
                        showMenu(connectionError != null ? connectionError
                            : "Connection lost. Choose Play to reconnect.");
                    }
                });
            }
        });
    }

    private void postSessionUpdate(Connection connection, Runnable update) {
        long generation = connectionGeneration;
        int recipientId = connection.getID();

        Gdx.app.postRunnable(() -> {
            if (generation != connectionGeneration
                || !isConnected
                || !connection.isConnected()
                || playerId != recipientId) {
                return;
            }

            update.run();
        });
    }

    private void sendInventoryMove(MoveItemRequest request) {
        if (isConnected
            && gameState == GameState.PLAYING
            && player.getStats().getHealth() > 0) {

            client.sendTCP(request);
        }
    }
    private void connectToServer() {
        if (gameState == GameState.CONNECTING || isConnected) {
            return;
        }
        String selectedName = menu.getPlayerName();

        if (!PlayerName.isValid(selectedName)) {
            menu.show("Please enter a valid player name.");
            return;
        }
        connectionGeneration++;
        placementSync.reset();
        placementPreview.reset();

        destroyedResources.clear();
        depletedBerryBushes.clear();
        extinguishedCampfires.clear();
        currentWeather = WeatherType.CLEAR;
        mobs.clear();
        if (mobRenderer != null) {
            mobRenderer.clearTracked();
        }
        gameState = GameState.CONNECTING;
        inventoryController.reset();
        connectionError = null;
        chunks = List.of();

        String host = ClientConfig.getString("server.host", "localhost");
        int tcpPort = ClientConfig.getInt("server.tcp.port", Network.TCP_PORT);
        int udpPort = ClientConfig.getInt("server.udp.port", Network.UDP_PORT);
        menu.show("Connecting to " + host + "...");

        // Keep connection status visible until Welcome has supplied the world seed.
        float welcomeTimeoutSec = ClientConfig.getFloat("network.welcome.timeout.seconds", 10f);
        welcomeTimeout = Timer.schedule(new Timer.Task() {
            @Override
            public void run() {
                if (gameState == GameState.CONNECTING) {
                    connectionError = "Timed out waiting for world data. Please reconnect.";
                    client.close();
                    showMenu(connectionError);
                }
            }
        }, welcomeTimeoutSec);

        int connectTimeoutMs = ClientConfig.getInt("network.connect.timeout.ms", 5000);
        new Thread(() -> {
            try {
                client.connect(connectTimeoutMs, host, tcpPort, udpPort);
                client.sendTCP(new JoinRequest(selectedName));
                Ping myPing = new Ping();
                myPing.message = "Hello Server, I am a new client!";
                client.sendTCP(myPing);

                // PLAYING begins only when acceptWelcome has generated the map.
            } catch (IOException e) {
                System.err.println("CLIENT: Could not connect to server!");
                e.printStackTrace();
                Gdx.app.postRunnable(() -> showMenu("Could not connect. Is the server running?"));
            }
        }, "kryonet-connect").start();
    }

    private void showMenu(String status) {
        if (welcomeTimeout != null) {
            welcomeTimeout.cancel();
        }

        if (inventoryMenu != null) {
            inventoryMenu.hide();
        }

        if (craftingMenu != null) {
            craftingMenu.hide();
        }

        if (chatUI != null) {
            chatUI.close();
            chatUI.clearHistory();
        }
        placementSync.reset();
        placementPreview.reset();
        mobs.clear();
        if (mobRenderer != null) {
            mobRenderer.clearTracked();
        }

        isConnected = false;
        gameState = GameState.MENU;
        menu.show(status);
    }

    private void acceptWelcome(Connection connection, Welcome welcome) {
        if (gameState != GameState.CONNECTING || !connection.isConnected()) return;
        try {
            WorldGenerator generator = WorldGenerator.fromServer(
                welcome.worldSeed,
                welcome.generatorVersion
            );

            // Creat ChunkManager using world seed and gen vers + force initial chunk update
            chunkManager = new ChunkManager(generator);
            lastChunkX = Integer.MIN_VALUE;
            lastChunkY = Integer.MIN_VALUE;

            updateLoadedChunks();
        } catch (IllegalArgumentException e) {
            connectionError = "World generator version mismatch. Update client and server.";
            client.close();
            showMenu(connectionError);
            return;
        }
        if (welcomeTimeout != null) welcomeTimeout.cancel();
        playerId = welcome.playerId;
        isConnected = true;
        positionUpdateTimer = 0f;
        menu.hide();
        gameState = GameState.PLAYING;
        Gdx.input.setInputProcessor(gameplayInput);
        System.out.println("CLIENT: World seed " + welcome.worldSeed + ", generator version "
            + welcome.generatorVersion + ", chunks " + chunks.size());
    }

    private boolean updateGameplayInput() {
        if (!isConnected
            || gameState != GameState.PLAYING
            || chatUI.isTyping()) {

            return false;
        }

        if (inventoryMenu.isOpen()) {
            if (Gdx.input.isKeyJustPressed(Input.Keys.E)
                || Gdx.input.isKeyJustPressed(Input.Keys.ESCAPE)) {

                inventoryMenu.hide();
            }

            return false;
        }

        if (!craftingMenu.isOpen()
            && Gdx.input.isKeyJustPressed(Input.Keys.E)) {

            inventoryMenu.show();
            return false;
        }

        if (Gdx.input.isKeyJustPressed(Input.Keys.C)) {
            craftingMenu.toggle();
            return false;
        }

        return !craftingMenu.isOpen();
    }

    private Chunk loadedChunkAt(int tileX, int tileY) {
        if (chunkManager == null) {
            return null;
        }

        return chunkManager.getChunk(
            Chunk.chunkCoordinate(tileX),
            Chunk.chunkCoordinate(tileY)
        );
    }

    private PlacementActors placementActors() {
        Iterable<Bounds> others = () ->
            otherPlayers.entrySet().stream()
                .filter(entry ->
                    movementRevisions.containsKey(entry.getKey())
                )
                .map(Map.Entry::getValue)
                .filter(other -> other.getStats().getHealth() > 0)
                .map(other ->
                    PlacementActors.playerFeet(
                        other.getX(),
                        other.getY()
                    )
                )
                .iterator();

        Iterable<Bounds> livingMobs = () ->
            mobs.values().stream()
                .filter(mob -> mob.health > 0f)
                .map(mob ->
                    PlacementActors.mobBounds(
                        mob.x,
                        mob.y
                    )
                )
                .iterator();

        return new PlacementActors(
            player.getX(),
            player.getY(),
            others,
            livingMobs
        );
    }

    private Vector3 worldCursor() {
        int screenX = Gdx.input.getX();
        int screenY = Gdx.input.getY();

        int bottomY = Gdx.graphics.getHeight() - 1 - screenY;

        if (screenX < viewport.getScreenX()
            || screenX >= viewport.getScreenX() + viewport.getScreenWidth()
            || bottomY < viewport.getScreenY()
            || bottomY >= viewport.getScreenY() + viewport.getScreenHeight()) {
            return null;
        }

        hud.getStage().screenToStageCoordinates(
            hudPoint.set(screenX, screenY)
        );

        if (hudPoint.y >= 0f && hudPoint.y < 85f) {
            return null;
        }

        return viewport.unproject(
            worldPoint.set(screenX, screenY, 0f)
        );
    }

    private Preview updateWorldActions() {
        if (player.getStats().getHealth() <= 0) {
            return null;
        }

        Vector3 mouseWorld = worldCursor();
        if (mouseWorld == null) {
            return null;
        }

        Preview preview = placementPreview.update(
            player.getInventory(),
            mouseWorld.x,
            mouseWorld.y,
            Gdx.input.isKeyJustPressed(Input.Keys.R)
        );

        if (Gdx.input.isButtonJustPressed(Input.Buttons.RIGHT)) {
            handleSecondaryAction(mouseWorld, preview);
        } else if (preview == null) {
            handlePrimaryAction(mouseWorld);
        } else if (preview.canPlace()
            && Gdx.input.isButtonJustPressed(Input.Buttons.LEFT)) {

            client.sendTCP(new PlaceObjectRequest(
                preview.selectedSlot(),
                preview.type(),
                preview.key()
            ));
        }

        return preview;
    }

    private void handlePrimaryAction(Vector3 mouseWorld) {
        if (!Gdx.input.isButtonJustPressed(Input.Buttons.LEFT)) {
            return;
        }

        if (tryHitStructure(mouseWorld)) {
            return;
        }

        WorldResource resource =
            worldObjectRenderer.findResourceAt(
                chunks,
                mouseWorld.x,
                mouseWorld.y
            );

        if (resource == null) {
            client.sendTCP(new AttackRequest(
                player.getInventory().getSelectedSlot(),
                mouseWorld.x,
                mouseWorld.y
            ));
            return;
        }

        float playerX = player.getX() + 16f;
        float playerY = player.getY() + 16f;

        float tileSize = ResourceGatheringRules.TILE_SIZE;
        float punchRange = ResourceGatheringRules.PUNCH_RANGE;

        float resourceX = (resource.tileX() + 0.5f) * tileSize;
        float resourceY = (resource.tileY() + 0.5f) * tileSize;

        float dx = playerX - resourceX;
        float dy = playerY - resourceY;

        if (dx * dx + dy * dy > punchRange * punchRange) {
            client.sendTCP(new AttackRequest(
                player.getInventory().getSelectedSlot(),
                mouseWorld.x,
                mouseWorld.y
            ));
            return;
        }

        // dont change this to a switch, game breaks the postioning system
        if (resource.type() == ResourceType.TREE) {
            client.sendTCP(new PunchTree(
                resource.tileX(),
                resource.tileY(),
                player.getInventory().getSelectedSlot()
            ));
        } else if (resource.type() == ResourceType.ROCK) {
            client.sendTCP(new PunchRock(
                resource.tileX(),
                resource.tileY(),
                player.getInventory().getSelectedSlot()
            ));
        } else if (resource.type() == ResourceType.BERRY_BUSH) {
            client.sendTCP(new CollectBerryBush(
                resource.tileX(),
                resource.tileY()
            ));
        } else if (resource.type() == ResourceType.CAMPFIRE) {
            client.sendTCP(new PunchCampfire(
                resource.tileX(),
                resource.tileY(),
                player.getInventory().getSelectedSlot()
            ));
        }
    }

    private boolean tryHitStructure(Vector3 mouseWorld) {
        PlacementActors actors = placementActors();

        PlacementKey tile = PlacementKey.snap(
            mouseWorld.x,
            mouseWorld.y,
            PlacementAnchor.TILE
        );

        PlacedObject target = worldObjectRenderer.findStructureAt(
            placements,
            mouseWorld.x,
            mouseWorld.y,
            object -> (object.type() != ItemType.CAMPFIRE
                || object.key().equals(tile))
                && actors.withinReach(
                object.key().bounds(),
                ResourceGatheringRules.PUNCH_RANGE
            )
        );

        if (target == null) {
            return false;
        }

        client.sendTCP(new HitObjectRequest(
            target.id(),
            target.key(),
            player.getInventory().getSelectedSlot()
        ));

        return true;
    }

    private void handleSecondaryAction(
        Vector3 mouseWorld,
        Preview preview
    ) {
        PlacedObject target = worldObjectRenderer.findStructureAt(
            placements,
            mouseWorld.x,
            mouseWorld.y,
            object -> object.type() == ItemType.FENCE_GATE
        );

        if (target != null) {
            client.sendTCP(new InteractObjectRequest(
                target.id(),
                target.key(),
                target.state()
            ));

            return;
        }

        if (preview != null) {
            return;
        }

        int slot = player.getInventory().getSelectedSlot();

        ItemStack held = player.getInventory().getSlot(slot);

        if (held != null
            && ItemType.LIGHTER.itemId().equals(held.itemId())) {

            useLighter(mouseWorld, slot);
            return;
        }

        client.sendTCP(new ConsumeItemRequest(slot));
    }

    private void useLighter(
        Vector3 mouseWorld,
        int slot
    ) {
        PlacementKey key = PlacementKey.snap(
            mouseWorld.x,
            mouseWorld.y,
            PlacementAnchor.TILE
        );

        PlacedObject placed = placements.get(key);

        if (placed != null) {
            if (placed.type() == ItemType.CAMPFIRE
                && placed.state() == PlacedObject.State.EXTINGUISHED) {

                client.sendTCP(new LightCampfireRequest(
                    placed.id(),
                    key,
                    slot
                ));
            }

            return;
        }

        Chunk chunk = loadedChunkAt(
            key.tileX(),
            key.tileY()
        );

        if (chunk == null) {
            return;
        }

        WorldResource fire = chunk.getResource(
            Chunk.localCoordinate(key.tileX()),
            Chunk.localCoordinate(key.tileY())
        );

        if (fire != null
            && fire.type() == ResourceType.CAMPFIRE
            && fire.count() == 0) {

            client.sendTCP(new LightCampfireRequest(
                LightCampfireRequest.GENERATED,
                key,
                slot
            ));
        }
    }

    @Override
    public void render() {
        if (gameState == GameState.MENU || gameState == GameState.CONNECTING) {
            menu.render(Gdx.graphics.getDeltaTime());
            return;
        }

        if (gameState == GameState.VICTORY) {
            ScreenUtils.clear(0.1f, 0.4f, 0.1f, 1f);
            dayNightRenderer.renderVictoryScreen(camera, batch, currentDay);
            return;
        }

        if (gameState == GameState.DEAD) {
            respawnScreen.render(Gdx.graphics.getDeltaTime());
            return;
        }
        boolean allowGameplayInput = updateGameplayInput();
        hud.updateHotbarInput(allowGameplayInput);
        player.update(chunks, allowGameplayInput);
        updateLoadedChunks();

        if (isConnected) {
            positionUpdateTimer += Gdx.graphics.getDeltaTime() * 1000f;
            if (positionUpdateTimer >= Network.POSITION_UPDATE_INTERVAL_MS) {
                positionUpdateTimer = 0f;
                PositionUpdate position = new PositionUpdate(
                    player.getX(), player.getY(), player.getDirection(), player.isMoving());
                position.movementRevision = movementRevisions.getOrDefault(playerId, 0L);
                position.selectedSlot = player.getInventory().getSelectedSlot();
                client.sendUDP(position);
            }
        }

        for (Player other : otherPlayers.values()) other.update(chunks);

        float deadzoneWidth = ClientConfig.getFloat("camera.deadzone.width", 100f);
        float deadzoneHeight = ClientConfig.getFloat("camera.deadzone.height", 80f);

        float leftBoundary = camera.position.x - deadzoneWidth;
        float rightBoundary = camera.position.x + deadzoneWidth;
        float bottomBoundary = camera.position.y - deadzoneHeight;
        float topBoundary = camera.position.y + deadzoneHeight;

        float playerX = player.getX() + 20;
        float playerY = player.getY() + 20;

        if (playerX < leftBoundary) {
            camera.position.x = playerX + deadzoneWidth;
        } else if (playerX > rightBoundary) {
            camera.position.x = playerX - deadzoneWidth;
        }

        if (playerY < bottomBoundary) {
            camera.position.y = playerY + deadzoneHeight;
        } else if (playerY > topBoundary) {
            camera.position.y = playerY - deadzoneHeight;
        }

        float shakeX = 0f;
        float shakeY = 0f;
        if (damageShakeTime > 0f) {
            float delta = Gdx.graphics.getDeltaTime();
            damageShakeTime = Math.max(0f, damageShakeTime - delta);
            float strength = damageShakeStrength * damageShakeTime / damageShakeDuration;
            shakeX = (float) (Math.random() * 2f - 1f) * strength;
            shakeY = (float) (Math.random() * 2f - 1f) * strength;
        }
        camera.position.x = Math.round(camera.position.x) + shakeX;
        camera.position.y = Math.round(camera.position.y) + shakeY;

        camera.update();
        Preview preview = allowGameplayInput
            ? updateWorldActions()
            : null;

        // Making the entire screen black for black screen borders
        Gdx.gl.glClearColor(0, 0, 0, 1);
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);

        viewport.apply();

        // Scissor test for game background
        Gdx.gl.glEnable(GL20.GL_SCISSOR_TEST);
        Gdx.gl.glScissor(viewport.getScreenX(), viewport.getScreenY(), viewport.getScreenWidth(), viewport.getScreenHeight());

        // Grey background color
        Gdx.gl.glClearColor(0.08f, 0.10f, 0.12f, 1f);
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);

        // Disable Scissor test for subsequent rendering
        Gdx.gl.glDisable(GL20.GL_SCISSOR_TEST);

        batch.setProjectionMatrix(camera.combined);
        batch.begin();
        tileRenderer.render(batch, chunks, camera);
        worldObjectRenderer.render(
            batch,
            chunks,
            placements,
            camera,
            player,
            otherPlayers.values(),
            mobs.values(),
            mobRenderer
        );
        worldObjectRenderer.renderImpacts(batch, Gdx.graphics.getDeltaTime());
        worldObjectRenderer.renderPlacementPreview(
            batch,
            preview,
            currentWeather,
            placements
        );
        batch.end();

        // Weather
        weatherRenderer.update(currentWeather, Gdx.graphics.getDeltaTime());
        weatherRenderer.render(camera, batch, isNight);

        hud.draw(Gdx.graphics.getDeltaTime());

        dayNightRenderer.render(camera, batch, currentDay, isNight);
    }

    @Override
    public void resize(int width, int height) {
        if (menu != null) {
            menu.resize(width, height);
        }

        viewport.update(width, height, false);

        if (hud != null) {
            hud.resize(width, height);
        }

        if (respawnScreen != null) {
            respawnScreen.resize(width, height);
        }
    }

    private void removeTreeFromWorld(int tileX, int tileY) {
        destroyedResources.add(resourceKey(tileX, tileY));
        int chunkX = Chunk.chunkCoordinate(tileX);
        int chunkY = Chunk.chunkCoordinate(tileY);
        for (Chunk chunk : chunks) {
            if (chunk.getChunkX() != chunkX
                || chunk.getChunkY() != chunkY) {
                continue;
            }
            int localX = Chunk.localCoordinate(tileX);
            int localY = Chunk.localCoordinate(tileY);
            WorldResource resource =
                chunk.getResource(localX, localY);
            if (resource != null
                && resource.type() == ResourceType.TREE) {
                chunk.removeResource(localX, localY);
            }
            return;
        }
    }

    private void removeRockFromWorld(int tileX, int tileY) {
        destroyedResources.add(resourceKey(tileX, tileY));
        int chunkX = Chunk.chunkCoordinate(tileX);
        int chunkY = Chunk.chunkCoordinate(tileY);

        for (Chunk chunk : chunks) {

            if (chunk.getChunkX() != chunkX
                || chunk.getChunkY() != chunkY) {
                continue;
            }

            int localX = Chunk.localCoordinate(tileX);
            int localY = Chunk.localCoordinate(tileY);

            WorldResource resource =
                chunk.getResource(localX, localY);

            if (resource != null
                && resource.type() == ResourceType.ROCK) {

                chunk.removeResource(localX, localY);
            }
            return;
        }
    }

    private void updateBerryBushInWorld(int tileX, int tileY, int count) {
        int chunkX = Chunk.chunkCoordinate(tileX);
        int chunkY = Chunk.chunkCoordinate(tileY);

        for (Chunk chunk : chunks) {
            if (chunk.getChunkX() != chunkX || chunk.getChunkY() != chunkY) {
                continue;
            }

            int localX = Chunk.localCoordinate(tileX);
            int localY = Chunk.localCoordinate(tileY);

            chunk.setResource(localX, localY, ResourceType.BERRY_BUSH, count);
            return;
        }
    }

    private void removeCampfireFromWorld(int tileX, int tileY) {
        long key = resourceKey(tileX, tileY);
        destroyedResources.add(key);
        extinguishedCampfires.remove(key);

        int chunkX = Chunk.chunkCoordinate(tileX);
        int chunkY = Chunk.chunkCoordinate(tileY);

        for (Chunk chunk : chunks) {
            if (chunk.getChunkX() != chunkX
                || chunk.getChunkY() != chunkY) {
                continue;
            }

            int localX = Chunk.localCoordinate(tileX);
            int localY = Chunk.localCoordinate(tileY);

            WorldResource resource = chunk.getResource(localX, localY);

            if (resource != null
                && resource.type() == ResourceType.CAMPFIRE) {
                chunk.removeResource(localX, localY);
            }
            return;
        }
    }

    private void updateCampfireInWorld(int tileX, int tileY, int count) {
        int chunkX = Chunk.chunkCoordinate(tileX);
        int chunkY = Chunk.chunkCoordinate(tileY);

        for (Chunk chunk : chunks) {
            if (chunk.getChunkX() != chunkX || chunk.getChunkY() != chunkY) {
                continue;
            }

            int localX = Chunk.localCoordinate(tileX);
            int localY = Chunk.localCoordinate(tileY);

            chunk.setResource(localX, localY, ResourceType.CAMPFIRE, count);
            return;
        }
    }

    @Override
    public void dispose() {
        if (welcomeTimeout != null) welcomeTimeout.cancel();
        if (client != null) {
            client.stop();
        }
        if (menu != null) menu.dispose();
        if (batch != null) batch.dispose();
        if (player != null) player.dispose();
        disposeOtherPlayers();
        if (tileRenderer != null) tileRenderer.dispose();
        if (worldObjectRenderer != null) worldObjectRenderer.dispose();
        if (mobRenderer != null) mobRenderer.dispose();
        if (dayNightRenderer != null) dayNightRenderer.dispose();
        if (inventoryMenu != null) inventoryMenu.dispose();
        if (craftingMenu != null) craftingMenu.dispose();
        if (chatUI != null) chatUI.dispose();
        if (hud != null) hud.dispose();
        if (itemIcons != null) itemIcons.dispose();
        if (respawnScreen != null) respawnScreen.dispose();
        if (weatherRenderer != null) weatherRenderer.dispose();
    }

    private void disposeOtherPlayers() {
        for (Player other : otherPlayers.values()) other.dispose();
        otherPlayers.clear();
        movementRevisions.clear();
    }

    private void applyMobSync(MobSync sync) {
        Set<String> activeIds = new HashSet<>();
        for (MobSnapshot mob : sync.mobs) {
            if (mob == null || mob.id == null || mob.id.isBlank() || mob.type == null
                || !Float.isFinite(mob.x) || !Float.isFinite(mob.y)) {
                continue;
            }
            activeIds.add(mob.id);
            mobs.put(mob.id, mob);
        }
        mobs.keySet().removeIf(id -> !activeIds.contains(id));
        if (mobRenderer != null) {
            mobRenderer.retainIds(activeIds);
        }
    }

    /**
     * Updates the loaded chunks based on the player's current position.
     * Loads nearby chunks and unloads chunks that are too far away.
     */
    private void updateLoadedChunks() {
        if (chunkManager == null) return;

        // Convert the player's world position into tile coordinates,
        // then determine which chunk contains the player.
        int tileX = (int) Math.floor(player.getX() / TileRenderer.TILE_SIZE);
        int tileY = (int) Math.floor(player.getY() / TileRenderer.TILE_SIZE);

        int chunkX = Chunk.chunkCoordinate(tileX);
        int chunkY = Chunk.chunkCoordinate(tileY);

        // Only update chunk loading when the player enters a different chunk.
        if (chunkX == lastChunkX && chunkY == lastChunkY) return;

        chunkManager.loadAround(chunkX, chunkY, CHUNK_LOAD_RADIUS);

        chunkManager.unloadOutside(chunkX, chunkY, CHUNK_UNLOAD_RADIUS);
        System.out.println("CLIENT: Unloaded chunks outside radius " + CHUNK_UNLOAD_RADIUS + " from (" + chunkX + ", " + chunkY + ")");

        chunks = List.copyOf(chunkManager.getLoadedChunks());

        for (Chunk chunk : chunks) {
            for (WorldResource resource : List.copyOf(chunk.getResources())) {
                long key = resourceKey(resource.tileX(), resource.tileY());

                int localX = Chunk.localCoordinate(resource.tileX());
                int localY = Chunk.localCoordinate(resource.tileY());

                if (destroyedResources.contains(key)) {
                    chunk.removeResource(localX, localY);
                } else if (resource.type() == ResourceType.BERRY_BUSH
                    && depletedBerryBushes.contains(key)) {
                    chunk.setResource(
                        localX,
                        localY,
                        ResourceType.BERRY_BUSH,
                        0
                    );
                } else if (resource.type() == ResourceType.CAMPFIRE
                    && extinguishedCampfires.contains(key)) {
                    chunk.setResource(localX, localY, ResourceType.CAMPFIRE, 0);
                }
            }
        }

        lastChunkX = chunkX;
        lastChunkY = chunkY;

        System.out.println("CLIENT: Loaded " + chunks.size()
            + " chunks around (" + chunkX + ", " + chunkY + ")");
    }
}
