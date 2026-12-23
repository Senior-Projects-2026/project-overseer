package com.projectoverseer.server;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.function.Consumer;

import com.esotericsoftware.kryonet.Connection;
import com.esotericsoftware.kryonet.Listener;
import com.esotericsoftware.kryonet.Server;

import com.projectoverseer.gameplay.Inventory;
import com.projectoverseer.gameplay.ItemStack;
import com.projectoverseer.server.ai.AggressiveAiEntity;
import com.projectoverseer.server.ai.AggressiveMobType;
import com.projectoverseer.server.ai.AiEntity;
import com.projectoverseer.server.ai.AiSystem;
import com.projectoverseer.server.ai.ServerPlayerTarget;
import com.projectoverseer.server.combat.AttackValidator;
import com.projectoverseer.server.combat.CombatPlayer;
import com.projectoverseer.server.combat.CombatSystem;
import com.projectoverseer.server.combat.CombatTarget;
import com.projectoverseer.server.combat.Knockback;
import com.projectoverseer.server.config.ServerConfig;
import com.projectoverseer.server.survival.SurvivalPlayer;
import com.projectoverseer.server.survival.SurvivalRules;
import com.projectoverseer.server.survival.SurvivalSystem;
import com.projectoverseer.server.telemetry.OverseerDecision;
import com.projectoverseer.server.telemetry.TelemetryCollector;
import com.projectoverseer.shared.Network;
import com.projectoverseer.shared.Network.AttackAccepted;
import com.projectoverseer.shared.Network.AttackRequest;
import com.projectoverseer.shared.Network.BerryBushUpdated;
import com.projectoverseer.shared.Network.CampfireHit;
import com.projectoverseer.shared.Network.CampfireRemoved;
import com.projectoverseer.shared.Network.CampfireUpdated;
import com.projectoverseer.shared.Network.CollectBerryBush;
import com.projectoverseer.shared.Network.ConsumeItemRequest;
import com.projectoverseer.shared.Network.CraftRequest;
import com.projectoverseer.shared.Network.CraftResult;
import com.projectoverseer.shared.Network.GameEnd;
import com.projectoverseer.shared.Network.InventorySync;
import com.projectoverseer.shared.Network.MobSnapshot;
import com.projectoverseer.shared.Network.MobSync;
import com.projectoverseer.shared.Network.Ping;
import com.projectoverseer.shared.Network.PlayerHealth;
import com.projectoverseer.shared.Network.PlayerHunger;
import com.projectoverseer.shared.Network.PlayerLeft;
import com.projectoverseer.shared.Network.PlayerPosition;
import com.projectoverseer.shared.Network.PositionUpdate;
import com.projectoverseer.shared.Network.PunchCampfire;
import com.projectoverseer.shared.Network.PunchRock;
import com.projectoverseer.shared.Network.PunchTree;
import com.projectoverseer.shared.Network.RespawnRequest;
import com.projectoverseer.shared.Network.RockHit;
import com.projectoverseer.shared.Network.RockRemoved;
import com.projectoverseer.shared.Network.TimeSync;
import com.projectoverseer.shared.Network.TreeHit;
import com.projectoverseer.shared.Network.TreeRemoved;
import com.projectoverseer.shared.Network.WeatherSync;
import com.projectoverseer.shared.Network.Welcome;
import com.projectoverseer.shared.combat.CombatConfig;
import com.projectoverseer.shared.combat.CombatRules;
import com.projectoverseer.shared.crafting.CraftingRecipe;
import com.projectoverseer.shared.items.FoodItem;
import com.projectoverseer.shared.pathfinding.AStarPathfinder;
import com.projectoverseer.shared.world.Chunk;
import com.projectoverseer.shared.world.ResourceGatheringRules;
import com.projectoverseer.shared.world.ResourceType;
import com.projectoverseer.shared.world.WorldResource;
import com.projectoverseer.shared.world.generation.WorldGenerator;
import com.projectoverseer.server.chat.ChatService;
import com.projectoverseer.shared.chat.ChatMessage;
import com.projectoverseer.shared.player.JoinRequest;
import com.projectoverseer.shared.player.JoinRejected;
import com.projectoverseer.server.player.PlayerAdmission;
import com.projectoverseer.server.weather.WeatherSystem;
import com.projectoverseer.shared.Network.MoveItemRequest;
import com.projectoverseer.server.gathering.RockDrops;
import com.projectoverseer.shared.placement.PlacementProtocol.HitObjectRequest;
import com.projectoverseer.shared.placement.PlacementProtocol.LightCampfireRequest;

import com.projectoverseer.server.placement.PlacementHandler;
import com.projectoverseer.server.placement.PlacementService;
import com.projectoverseer.shared.placement.PlacementMap;
import com.projectoverseer.shared.placement.PlacementProtocol.PlaceObjectRequest;
import com.projectoverseer.server.movement.WorldCollision;
import com.projectoverseer.shared.placement.PlacementProtocol.InteractObjectRequest;


/** Launches the server application. */
public class ServerLauncher {
    private static final Queue<Runnable> gameTasks = new ConcurrentLinkedQueue<>();

    private static List<Chunk> worldChunks;
    private static WorldGenerator worldGenerator;
    private static TelemetryCollector overseerTelemetry;
    private static AiSystem aiSystem;

    private static Map<Integer, PlayerPosition> players = new HashMap<>();
    private static Map<Integer, Inventory> playerInventories = new HashMap<>();
    private static Map<Integer, CombatPlayer> combatPlayers = new HashMap<>();
    private static CombatSystem combatSystem;
    private static Map<Integer, ServerPlayerTarget> aiPlayers = new HashMap<>();

    private static SurvivalSystem survival;
    private static Map<Integer, SurvivalPlayer> survivalPlayers = new HashMap<>();

    // Server configuration
    private static final int SERVER_SLEEP_TIME = ServerConfig.getInt("server.tick.sleep.ms", 50);
    private static final float SERVER_SYNC_INTERVAL = ServerConfig.getFloat("server.sync.interval", 1f);

    // Day-Night logic
    private static int day = 1;
    private static float timeTimer = 0;
    private static final float DAY_LENGTH_SECONDS = ServerConfig.getFloat("gameplay.day.length.seconds", 100f);
    private static final float NIGHT_THRESHOLD = ServerConfig.getFloat("gameplay.night.threshold", 0.7f);
    private static final int WIN_THRESHOLD = ServerConfig.getInt("gameplay.win.days", 30);
    private static boolean gameStarted = false;

    // Internal timers
    private static float syncTimer = 0f;
    private static float mobSyncTimer = 0f;
    private static long lastTime;

    // Resource gathering constants (unified from shared)
    private static final int TREE_HITS_REQUIRED = ResourceGatheringRules.damageRequired(ResourceType.TREE);
    private static final int ROCK_HITS_REQUIRED = ResourceGatheringRules.damageRequired(ResourceType.ROCK);
    private static final int CAMPFIRE_HITS_REQUIRED = ResourceGatheringRules.damageRequired(ResourceType.CAMPFIRE);
    private static final float TILE_SIZE = ResourceGatheringRules.TILE_SIZE;
    private static final float PUNCH_RANGE = ResourceGatheringRules.PUNCH_RANGE;
    private static final long PUNCH_COOLDOWN_NS =
        ServerConfig.getLong("gameplay.punch.cooldown.ms", 250L) * 1_000_000L;
    private static final float MOB_SYNC_INTERVAL = ServerConfig.getFloat("ai.mob.sync.interval", 0.1f);

    private static float hungerSyncTimer = 0f;
    private static final float HUNGER_SYNC_INTERVAL = ServerConfig.getFloat("gameplay.hunger.sync.interval", 5f);
    private static float starvationHealthSyncTimer = 0f;
    private static final float STARVATION_HEALTH_SYNC_INTERVAL = ServerConfig.getFloat("gameplay.starvation.health.sync.interval", 1f);
    private static float regenerationHealthSyncTimer = 0f;
    private static final float REGENERATION_HEALTH_SYNC_INTERVAL = ServerConfig.getFloat("gameplay.regeneration.health.sync.interval", 1f);

    private static float mobSpawnTimer = 0f;
    private static int nextMobSeq = 1;
    private static final float MIN_SPAWN_RADIUS = ServerConfig.getFloat("ai.spawn.min.radius", 380f);
    private static final float MAX_SPAWN_RADIUS = ServerConfig.getFloat("ai.spawn.max.radius", 750f);
    private static final float MOB_DESPAWN_RADIUS = ServerConfig.getFloat("ai.despawn.radius", 1100f);
    private static List<CampfireUpdated> extinguishedCampfires;
    private static WeatherSystem weatherSystem;
    private static Consumer<Object> broadcastToRegistered;


    public static void main(String[] args) throws IOException {
        long defaultSeed = Long.parseLong(Network.CONFIG.getProperty("world.seed", "123"));
        long worldSeed = ServerConfig.getLong("world.seed", defaultSeed);
        int tcpPort = ServerConfig.getInt("server.tcp.port", Network.TCP_PORT);
        int udpPort = ServerConfig.getInt("server.udp.port", Network.UDP_PORT);
        worldGenerator = new WorldGenerator(worldSeed);
        worldChunks = new ArrayList<>(worldGenerator.generateInitialChunks());
        System.out.println("SERVER: World seed " + worldSeed + ", generator version "
            + WorldGenerator.VERSION + ", chunks " + worldChunks.size());
        Server server = new Server();
        Network.register(server);
        server.bind(tcpPort, udpPort);


        PlayerAdmission playerAdmission = new PlayerAdmission();

        broadcastToRegistered = packet -> {
            for (Connection recipient : server.getConnections()) {
                if (recipient.isConnected()
                    && playerAdmission.isRegistered(recipient.getID())) {
                    recipient.sendTCP(packet);
                }
            }
        };

        ChatService chatService = new ChatService(
            broadcastToRegistered::accept
        );


        players = new HashMap<>();
        playerInventories = new HashMap<>();
        AttackValidator attacks = new AttackValidator(CombatConfig.defaults());
        CombatSystem combat = new CombatSystem();
        combatSystem = combat;
        combatPlayers = new HashMap<>();
        aiPlayers = new HashMap<>();

        survival = new SurvivalSystem();
        survivalPlayers = new HashMap<>();

        overseerTelemetry = new TelemetryCollector();

        Map<Long, Integer> treeHits = new HashMap<>();
        Map<Integer, Long> lastPunchTime = new HashMap<>();
        List<TreeRemoved> destroyedTrees = new ArrayList<>();

        Map<Long, Integer> rockHits = new HashMap<>();
        List<RockRemoved> destroyedRocks = new ArrayList<>();

        List<BerryBushUpdated> depletedBerryBushes = new ArrayList<>();

        Map<Long, Integer> campfireHits = new HashMap<>();
        List<CampfireRemoved> destroyedCampfires = new ArrayList<>();
        PlacementMap placements = new PlacementMap();
        weatherSystem = new WeatherSystem(placements);
        extinguishedCampfires = new ArrayList<>();
        WorldCollision collision = new WorldCollision(
            placements,
            (tileX, tileY) -> {
                Chunk chunk = findChunk(tileX, tileY);

                return chunk != null && chunk.isWalkable(
                    Chunk.localCoordinate(tileX),
                    Chunk.localCoordinate(tileY)
                );
            }
        );

        aiSystem = new AiSystem(
            new AStarPathfinder(placements),
            worldChunks,
            TILE_SIZE,
            collision::canOccupy
        );

        float spawnX = ServerConfig.getFloat("player.spawn.x", 200f);
        float spawnY = ServerConfig.getFloat("player.spawn.y", 200f);

        PlacementService placementService = new PlacementService(
            placements,
            ServerLauncher::findChunk,
            weatherSystem::current
        );

        PlacementHandler placementHandler = new PlacementHandler(
            placementService,
            combatPlayers,
            playerInventories,
            aiSystem.getEntities(),
            ServerLauncher::sendInventorySync,
            broadcastToRegistered::accept
        );

        server.addListener(new Listener() {

            @Override
            public void connected(Connection connection) {
                System.out.println(
                    "SERVER: Connection " + connection.getID()
                        + " established. Waiting for player name."
                );
            }

            @Override
            public void received(Connection connection, Object object) {
                executeOnGameThread(() -> {

                    if (object instanceof JoinRequest request) {
                        int playerId = connection.getID();

                        if (!connection.isConnected()) {
                            return;
                        }

                        PlayerAdmission.Result result = playerAdmission.register(
                            playerId,
                            request.playerName
                        );

                        if (result.status() == PlayerAdmission.Status.INVALID_NAME) {
                            connection.sendTCP(new JoinRejected(
                                "Invalid player name. Use 1-16 letters, digits, _ or -."
                            ));
                            return;
                        }

                        if (result.status() != PlayerAdmission.Status.ACCEPTED) {
                            return;
                        }

                        WorldCollision.Spawn spawn = collision.findSpawn(spawnX, spawnY);

                        if (spawn == null) {
                            playerAdmission.removePlayer(playerId);

                            connection.sendTCP(
                                new JoinRejected("No free spawn point.")
                            );

                            return;
                        }

                        String playerName = result.playerName();

                        if (!gameStarted) {
                            gameStarted = true;
                            lastTime = System.nanoTime();
                            System.out.println("SERVER: Game started!");
                        }

                        Welcome welcome = new Welcome();
                        welcome.playerId = playerId;
                        welcome.worldSeed = worldSeed;
                        welcome.generatorVersion = WorldGenerator.VERSION;
                        connection.sendTCP(welcome);

                        CombatPlayer combatPlayer = new CombatPlayer(playerId);
                        combatPlayer.respawn(spawn.x(), spawn.y());
                        combatPlayers.put(playerId, combatPlayer);
                        combat.register(combatPlayer);

                        aiPlayers.put(playerId, new ServerPlayerTarget(combatPlayer, damagedPlayer -> {
                            server.sendToTCP(damagedPlayer.playerId(), healthPacket(damagedPlayer));
                            if (!damagedPlayer.isAlive()) {
                                handlePlayerDeath(damagedPlayer.playerId(), server);
                            }
                        }));
                        survivalPlayers.put(playerId, new SurvivalPlayer());

                        connection.sendTCP(healthPacket(combatPlayer));
                        connection.sendTCP(createMobSync());
                        playerInventories.put(playerId, new Inventory());

                        sendInventorySync(connection, playerInventories.get(playerId));
                        for (PlayerPosition player : players.values()) {
                            connection.sendTCP(player);
                        }

                        System.out.println(
                            "SERVER: Player " + playerName
                                + " (" + playerId + ") connected."
                        );

                        for (TreeRemoved removed : destroyedTrees) {
                            connection.sendTCP(removed);
                        }

                        for (RockRemoved removed : destroyedRocks) {
                            connection.sendTCP(removed);
                        }

                        for (BerryBushUpdated updated : depletedBerryBushes) {
                            connection.sendTCP(updated);
                        }

                        for (CampfireRemoved removed : destroyedCampfires) {
                            connection.sendTCP(removed);
                        }

                        connection.sendTCP(new WeatherSync(weatherSystem.current()));

                        for (CampfireUpdated updated : extinguishedCampfires) {
                            connection.sendTCP(updated);
                        }

                        placementHandler.syncTo(connection);
                        sendPositionCorrection(
                            combatPlayer,
                            broadcastToRegistered
                        );
                        return;
                    }

                    if (!playerAdmission.isRegistered(connection.getID())) {
                        return;
                    }

                    if (object instanceof PlaceObjectRequest request) {
                        placementHandler.handle(connection, request);
                        return;
                    }

                    if (object instanceof InteractObjectRequest request) {
                        placementHandler.handleInteraction(connection, request);
                        return;
                    }
                    if (object instanceof LightCampfireRequest request) {
                        placementHandler.handleLight(
                            connection,
                            request,
                            extinguishedCampfires
                        );

                        return;
                    }
                    if (object instanceof HitObjectRequest request) {
                        int playerId = connection.getID();
                        long now = System.nanoTime();

                        Long lastPunch = lastPunchTime.get(playerId);

                        if (lastPunch != null
                            && now - lastPunch < PUNCH_COOLDOWN_NS) {
                            return;
                        }

                        if (placementHandler.handleHit(connection, request)) {
                            lastPunchTime.put(playerId, now);
                        }

                        return;
                    }

                    CombatPlayer combatPlayer = combatPlayers.get(connection.getID());

                    if (combatPlayer == null) return;

                    if (object instanceof ChatMessage message) {
                        int playerId = connection.getID();
                        String playerName = playerAdmission.getName(playerId);

                        chatService.handleMessage(
                            playerId,
                            playerName,
                            message,
                            System.nanoTime()
                        );

                        return;
                    }
                    if (object instanceof RespawnRequest) {
                        if (combatPlayer.isAlive()) return;

                        int playerId = connection.getID();

                        WorldCollision.Spawn spawn = collision.findSpawn(
                            spawnX,
                            spawnY
                        );

                        if (spawn == null) {
                            return;
                        }

                        combatPlayer.respawn(spawn.x(), spawn.y());

                        SurvivalPlayer survivalPlayer = survivalPlayers.get(playerId);

                        if (survivalPlayer != null) {
                            survivalPlayer.reset();
                        }

                        sendPositionCorrection(
                            combatPlayer,
                            broadcastToRegistered
                        );

                        connection.sendTCP(healthPacket(combatPlayer));

                        if (survivalPlayer != null) {
                            connection.sendTCP(
                                new PlayerHunger(playerId, survivalPlayer.hunger())
                            );
                        }

                        System.out.println("SERVER: Player " + playerId + " respawned.");

                        return;
                    } else if (object instanceof PositionUpdate update) {
                        if (update.movementRevision != combatPlayer.movementRevision()) {
                            return;
                        }

                        if (!collision.canMovePlayer(
                            combatPlayer.x(),
                            combatPlayer.y(),
                            update.x,
                            update.y
                        )) {
                            combatPlayer.moveTo(
                                combatPlayer.x(),
                                combatPlayer.y()
                            );

                            sendPositionCorrection(
                                combatPlayer,
                                broadcastToRegistered
                            );

                            return;
                        }

                        if (!combatPlayer.updatePosition(
                            update.x,
                            update.y,
                            update.movementRevision
                        )) {
                            return;
                        }

                        PlayerPosition position = new PlayerPosition(
                            connection.getID(),
                            update.x,
                            update.y,
                            update.direction,
                            update.moving
                        );

                        players.put(connection.getID(), position);

                        position.movementRevision = combatPlayer.movementRevision();

                        Inventory inventory = playerInventories.get(connection.getID());

                        if (inventory != null
                            && Inventory.isHotbarSlot(update.selectedSlot)) {

                            ItemStack held = inventory.getSlot(update.selectedSlot);

                            position.heldItemId = held == null
                                ? ""
                                : held.itemId();
                        }

                        for (Connection recipient : server.getConnections()) {
                            if (recipient.getID() != connection.getID()
                                && playerAdmission.isRegistered(recipient.getID())) {

                                recipient.sendUDP(position);
                            }
                        }
                    } else if (object instanceof AttackRequest request) {
                        int id = connection.getID();
                        PlayerPosition position = players.get(id);
                        if (position == null) return;
                        AttackValidator.Swing swing = attacks.accept(id, playerInventories.get(id),
                            position.x + 16f, position.y + 16f, gameStarted && day <= WIN_THRESHOLD,
                            request, System.nanoTime());
                        if (swing == null) return;
                        AttackAccepted accepted = new AttackAccepted();
                        accepted.playerId = id;
                        accepted.itemId = swing.itemId();
                        accepted.originX = swing.originX();
                        accepted.originY = swing.originY();
                        accepted.directionX = swing.directionX();
                        accepted.directionY = swing.directionY();
                        server.sendToAllTCP(accepted);
                        boolean mobsChanged = false;
                        for (CombatTarget target : combat.resolve(combatPlayer.combatId(), swing)) {
                            Knockback.apply(
                                target,
                                swing.directionX(),
                                swing.directionY(),
                                swing.stats().knockback(),
                                collision
                            );
                            System.out.println("SERVER: " + combatPlayer.combatId() + " hit "
                                + target.combatId() + " for " + swing.stats().damage());
                            if (target instanceof AiEntity enemy) {
                                mobsChanged = true;
                                if (enemy.isAlive()) {
                                    ServerPlayerTarget attacker = aiPlayers.get(id);
                                    if (attacker != null) {
                                        enemy.onDamagedBy(attacker);
                                    }
                                }
                            }
                            if (target instanceof CombatPlayer victim) {
                                sendPositionCorrection(
                                    victim,
                                    broadcastToRegistered
                                );

                                if (victim.isAlive()) {
                                    server.sendToTCP(
                                        victim.playerId(),
                                        healthPacket(victim)
                                    );
                                } else {
                                    handlePlayerDeath(
                                        victim.playerId(),
                                        server
                                    );
                                }
                            }
                        }
                        if (mobsChanged) {
                            for (AiEntity deadEnemy : aiSystem.removeDead()) {
                                combatSystem.remove(deadEnemy.combatId());
                                overseerTelemetry.recordEnemyKill();
                            }
                            server.sendToAllUDP(createMobSync());
                        }
                    } else if (object instanceof PunchTree punch) {
                        int playerId = connection.getID();
                        PlayerPosition playerPosition = players.get(playerId);
                        if (playerPosition == null) {
                            return;
                        }
                        Chunk chunk = findChunk(punch.tileX, punch.tileY);
                        if (chunk == null) {
                            return;
                        }
                        int localX = Chunk.localCoordinate(punch.tileX);
                        int localY = Chunk.localCoordinate(punch.tileY);
                        WorldResource resource = chunk.getResource(localX, localY);
                        if (resource == null || resource.type() != ResourceType.TREE) {
                            return;
                        }
                        float treeX = (punch.tileX + 0.5f) * TILE_SIZE;
                        float treeY = (punch.tileY + 0.5f) * TILE_SIZE;
                        float dx = playerPosition.x + 16f - treeX;
                        float dy = playerPosition.y + 16f - treeY;
                        if (dx * dx + dy * dy > PUNCH_RANGE * PUNCH_RANGE) {
                            return;
                        }
                        long now = System.nanoTime();
                        Long lastPunch = lastPunchTime.get(playerId);
                        if (lastPunch != null && now - lastPunch < PUNCH_COOLDOWN_NS) {
                            return;
                        }
                        Inventory inventory = playerInventories.get(playerId);

                        if (inventory == null || !inventory.hasRoomFor("wood")) {
                            return;
                        }
                        int damage = ResourceGatheringRules.hitDamage(
                            ResourceType.TREE,
                            inventory,
                            punch.selectedSlot
                        );

                        if (damage == 0) {
                            return;
                        }

                        lastPunchTime.put(playerId, now);
                        long treeId =
                            ((long) punch.tileX << 32)
                                | (punch.tileY & 0xFFFFFFFFL);

                        int hits = treeHits.getOrDefault(treeId, 0) + damage;

                        TreeHit hitMessage = new TreeHit(
                            punch.tileX,
                            punch.tileY,
                            hits
                        );

                        server.sendToAllTCP(hitMessage);
                        if (hits < TREE_HITS_REQUIRED) {
                            treeHits.put(treeId, hits);
                            System.out.println("SERVER: Tree hit " + hits + "/6");
                            return;
                        }
                        if (inventory.addItem("wood", 1) != 0) {
                            return;
                        }
                        treeHits.remove(treeId);
                        chunk.removeResource(localX, localY);
                        sendInventorySync(connection, inventory);
                        TreeRemoved removed = new TreeRemoved();
                        removed.tileX = punch.tileX;
                        removed.tileY = punch.tileY;
                        destroyedTrees.add(removed);
                        server.sendToAllTCP(removed);

                        System.out.println(
                            "SERVER: Player " + playerId
                                + " destroyed tree at "
                                + punch.tileX + ", " + punch.tileY
                        );
                    } else if (object instanceof PunchRock punch) {
                        int playerId = connection.getID();
                        PlayerPosition playerPosition = players.get(playerId);
                        if (playerPosition == null) {
                            return;
                        }

                        Chunk chunk = findChunk(punch.tileX, punch.tileY);
                        if (chunk == null) {
                            return;
                        }

                        int localX = Chunk.localCoordinate(punch.tileX);
                        int localY = Chunk.localCoordinate(punch.tileY);

                        WorldResource resource = chunk.getResource(localX, localY);
                        if (resource == null || resource.type() != ResourceType.ROCK) {
                            return;
                        }

                        float rockX = (punch.tileX + 0.5f) * TILE_SIZE;
                        float rockY = (punch.tileY + 0.5f) * TILE_SIZE;

                        float dx = playerPosition.x + 16f - rockX;
                        float dy = playerPosition.y + 16f - rockY;

                        if (dx * dx + dy * dy > PUNCH_RANGE * PUNCH_RANGE) {
                            return;
                        }

                        long now = System.nanoTime();
                        Long lastPunch = lastPunchTime.get(playerId);
                        if (lastPunch != null && now - lastPunch < PUNCH_COOLDOWN_NS) {
                            return;
                        }

                        Inventory inventory = playerInventories.get(playerId);
                        if (inventory == null || !inventory.hasRoomFor("stone")) {
                            return;
                        }

                        int damage = ResourceGatheringRules.hitDamage(
                            ResourceType.ROCK,
                            inventory,
                            punch.selectedSlot
                        );

                        if (damage == 0) {
                            return;
                        }

                        lastPunchTime.put(playerId, now);
                        long rockId =
                            ((long) punch.tileX << 32)
                                | (punch.tileY & 0xFFFFFFFFL);

                        int hits = rockHits.getOrDefault(rockId, 0) + damage;

                        RockHit hitMessage = new RockHit(
                            punch.tileX,
                            punch.tileY,
                            hits
                        );

                        server.sendToAllTCP(hitMessage);
                        if (hits < ROCK_HITS_REQUIRED) {
                            rockHits.put(rockId, hits);
                            System.out.println("SERVER: Rock hit " + hits + "/7");
                            return;
                        }

                        if (!RockDrops.tryCollect(inventory, punch.selectedSlot, Math::random)) {
                            return;
                        }
                        rockHits.remove(rockId);
                        chunk.removeResource(localX, localY);

                        sendInventorySync(connection, inventory);

                        RockRemoved removed = new RockRemoved();
                        removed.tileX = punch.tileX;
                        removed.tileY = punch.tileY;

                        destroyedRocks.add(removed);
                        server.sendToAllTCP(removed);

                        System.out.println(
                            "SERVER: Player " + playerId
                                + " destroyed rock at "
                                + punch.tileX + ", " + punch.tileY
                        );
                    } else if (object instanceof CollectBerryBush collect) {
                        System.out.println("SERVER: Received berry collection request at "
                            + collect.tileX + ", " + collect.tileY);

                        int playerId = connection.getID();

                        PlayerPosition playerPosition = players.get(playerId);
                        if (playerPosition == null) {
                            System.out.println("SERVER: Player position not found");
                            return;
                        }

                        Chunk chunk = findChunk(collect.tileX, collect.tileY);
                        if (chunk == null) {
                            System.out.println("SERVER: Chunk not found");
                            return;
                        }

                        int localX = Chunk.localCoordinate(collect.tileX);
                        int localY = Chunk.localCoordinate(collect.tileY);

                        WorldResource resource = chunk.getResource(localX, localY);

                        if (resource == null) {
                            System.out.println("SERVER: Resource is null at local coordinates "
                                + localX + ", " + localY);
                            return;
                        }

                        if (resource.type() != ResourceType.BERRY_BUSH) {
                            System.out.println("SERVER: Wrong resource type: " + resource.type());
                            return;
                        }

                        if (resource.count() <= 0) {
                            System.out.println("SERVER: Bush has no berry: " + resource.count());
                            return;
                        }

                        float bushX = (collect.tileX + 0.5f) * TILE_SIZE;
                        float bushY = (collect.tileY + 0.5f) * TILE_SIZE;

                        float dx = playerPosition.x + 16f - bushX;
                        float dy = playerPosition.y + 16f - bushY;

                        float distanceSquared = dx * dx + dy * dy;

                        System.out.println("SERVER: Distance squared = " + distanceSquared
                            + ", allowed = " + (PUNCH_RANGE * PUNCH_RANGE));

                        if (distanceSquared > PUNCH_RANGE * PUNCH_RANGE) {
                            System.out.println("SERVER: Too far from bush");
                            return;
                        }

                        Inventory inventory = playerInventories.get(playerId);
                        int berryCount = resource.count();

                        if (inventory == null) {
                            System.out.println("SERVER: Inventory not found");
                            return;
                        }

                        if (!inventory.hasRoomFor("berry", berryCount)) {
                            System.out.println("SERVER: Not enough inventory space");
                            return;
                        }

                        if (inventory.addItem("berry", berryCount) != 0) {
                            System.out.println("SERVER: Failed to add berry");
                            return;
                        }

                        chunk.setResource(localX, localY, ResourceType.BERRY_BUSH, 0);

                        sendInventorySync(connection, inventory);

                        BerryBushUpdated updated = new BerryBushUpdated(
                            collect.tileX,
                            collect.tileY,
                            0
                        );

                        depletedBerryBushes.add(updated);
                        server.sendToAllTCP(updated);

                        System.out.println("SERVER: Successfully collected "
                            + berryCount + " berry");
                    } else if (object instanceof PunchCampfire punch) {
                        int playerId = connection.getID();

                        PlayerPosition playerPosition = players.get(playerId);
                        if (playerPosition == null) return;

                        Chunk chunk = findChunk(punch.tileX, punch.tileY);
                        if (chunk == null) return;

                        int localX = Chunk.localCoordinate(punch.tileX);
                        int localY = Chunk.localCoordinate(punch.tileY);

                        WorldResource resource = chunk.getResource(localX, localY);

                        if (resource == null || resource.type() != ResourceType.CAMPFIRE) {
                            return;
                        }

                        float campfireX = (punch.tileX + 0.5f) * TILE_SIZE;
                        float campfireY = (punch.tileY + 0.5f) * TILE_SIZE;

                        float dx = playerPosition.x + 16f - campfireX;
                        float dy = playerPosition.y + 16f - campfireY;

                        if (dx * dx + dy * dy > PUNCH_RANGE * PUNCH_RANGE) {
                            return;
                        }

                        long now = System.nanoTime();
                        Long lastPunch = lastPunchTime.get(playerId);

                        if (lastPunch != null && now - lastPunch < PUNCH_COOLDOWN_NS) {
                            return;
                        }

                        Inventory inventory = playerInventories.get(playerId);

                        if (inventory == null || !inventory.hasRoomFor("campfire")) {
                            return;
                        }

                        int damage = ResourceGatheringRules.hitDamage(
                            ResourceType.CAMPFIRE,
                            inventory,
                            punch.selectedSlot
                        );

                        if (damage <= 0) return;

                        lastPunchTime.put(playerId, now);

                        long campfireId =
                            ((long) punch.tileX << 32) | (punch.tileY & 0xFFFFFFFFL);

                        int hits = campfireHits.getOrDefault(campfireId, 0) + damage;

                        server.sendToAllTCP(new CampfireHit(
                            punch.tileX,
                            punch.tileY,
                            hits
                        ));

                        if (hits < CAMPFIRE_HITS_REQUIRED) {
                            campfireHits.put(campfireId, hits);

                            System.out.println(
                                "SERVER: Campfire hit " + hits + "/" + CAMPFIRE_HITS_REQUIRED
                            );
                            return;
                        }

                        if (inventory.addItem("campfire", 1) != 0) {
                            return;
                        }

                        campfireHits.remove(campfireId);
                        chunk.removeResource(localX, localY);

                        sendInventorySync(connection, inventory);

                        CampfireRemoved removed = new CampfireRemoved(
                            punch.tileX,
                            punch.tileY
                        );

                        extinguishedCampfires.removeIf(
                            u -> u.tileX == punch.tileX && u.tileY == punch.tileY
                        );
                        destroyedCampfires.add(removed);
                        server.sendToAllTCP(removed);

                        System.out.println(
                            "SERVER: Player " + playerId
                                + " destroyed campfire at "
                                + punch.tileX + ", " + punch.tileY
                        );
                    } else if (object instanceof MoveItemRequest request) {
                        Inventory inventory = playerInventories.get(connection.getID());

                        if (inventory == null) return;

                        if (request.expectedRevision == inventory.getRevision()) {
                            inventory.tryMoveItem(
                                request.fromSlot,
                                request.toSlot
                            );
                        }

                        sendInventorySync(connection, inventory);

                    } else if (object instanceof CraftRequest request) {
                        int playerId = connection.getID();
                        Inventory inventory = playerInventories.get(playerId);

                        CraftingRecipe recipe = CraftingRecipe.fromId(request.itemId);

                        boolean success = inventory != null
                            && recipe != null
                            && inventory.tryCraft(recipe);

                        CraftResult result = new CraftResult(request.itemId, success);
                        connection.sendTCP(result);

                        if (success) {
                            sendInventorySync(connection, inventory);
                            System.out.println(
                                "SERVER: Player " + playerId
                                    + " crafted " + request.itemId
                            );
                        }
                    } else if (object instanceof ConsumeItemRequest request) {
                        int playerId = connection.getID();

                        Inventory inventory = playerInventories.get(playerId);
                        SurvivalPlayer survivalPlayer = survivalPlayers.get(playerId);

                        if (inventory == null || survivalPlayer == null) return;

                        int slot = request.selectedSlot;
                        if (!Inventory.isHotbarSlot(slot)) return;

                        ItemStack stack = inventory.getSlot(slot);
                        if (stack == null) return;

                        FoodItem food = FoodItem.fromId(stack.itemId());
                        if (food == null) return;

                        if (!inventory.tryConsumeHotbarItem(slot, stack.itemId())) return;

                        survivalPlayer.restoreHunger(food.hungerRestoration());

                        connection.sendTCP(
                            new PlayerHunger(playerId, survivalPlayer.hunger())
                        );

                        sendInventorySync(connection, inventory);

                        System.out.println(
                            "SERVER: Player " + playerId
                                + " consumed " + stack.itemId()
                        );
                    }
                });
            }

            @Override
            public void disconnected(Connection connection) {
                executeOnGameThread(() -> {
                    int playerId = connection.getID();
                    boolean joined = playerAdmission.removePlayer(playerId);
                    CombatPlayer removed = combatPlayers.remove(playerId);
                    survivalPlayers.remove(playerId);
                    if (removed != null) combat.remove(removed.combatId());
                    players.remove(playerId);
                    if (joined) {
                        PlayerLeft left = new PlayerLeft(playerId);

                        ServerPlayerTarget aiPlayer = aiPlayers.remove(connection.getID());

                        if (aiPlayer != null) {
                            aiPlayer.disconnect();
                        }

                        broadcastToRegistered.accept(left);
                    }
                    if (playerAdmission.isEmpty() && gameStarted) {
                        gameStarted = false;
                        timeTimer = 0;
                        syncTimer = 0;
                        mobSyncTimer = 0;
                        mobSpawnTimer = 0;
                        day = 1;
                        System.out.println("SERVER: All players disconnected. Game stopped.");
                    }
                    lastPunchTime.remove(playerId);
                    attacks.removePlayer(playerId);
                    playerInventories.remove(playerId);
                    chatService.removePlayer(playerId);
                    System.out.println("SERVER: Player " + playerId + " disconnected.");
                });
            }

        });

        server.start();
        System.out.println("SERVER: Listening on TCP " + tcpPort + " and UDP " + udpPort + "...");

        lastTime = System.nanoTime();

        while (true) {
            long currentTime = System.nanoTime();
            float delta = (currentTime - lastTime) / 1_000_000_000.0f;
            lastTime = currentTime;

            update(delta, server);

            try {
                Thread.sleep(SERVER_SLEEP_TIME); // Target ~20 TPS
            } catch (InterruptedException e) {
                System.err.println("SERVER: Thread interrupted!");
                Thread.currentThread().interrupt();
                break;
            }
        }
    }

    private static void sendPositionCorrection(
        CombatPlayer player,
        Consumer<Object> broadcast
    ) {
        int id = player.playerId();

        PlayerPosition previous = players.get(id);

        PlayerPosition correction = new PlayerPosition(
            id,
            player.x(),
            player.y(),
            previous == null ? 0 : previous.direction,
            false
        );

        correction.correction = true;
        correction.movementRevision = player.movementRevision();

        correction.heldItemId = player.isAlive() && previous != null
            ? previous.heldItemId
            : "";

        players.put(id, correction);

        broadcast.accept(correction);
    }
    private static PlayerHealth healthPacket(CombatPlayer player) {
        PlayerHealth packet = new PlayerHealth();
        packet.playerId = player.playerId();
        packet.health = player.health();
        packet.x = player.x();
        packet.y = player.y();
        return packet;
    }

    private static void sendInventorySync(
        Connection connection,
        Inventory inventory
    ) {
        InventorySync sync = new InventorySync();

        sync.revision = inventory.getRevision();
        sync.itemIds = new String[Inventory.SLOT_COUNT];
        sync.quantities = new int[Inventory.SLOT_COUNT];

        for (int i = 0; i < Inventory.SLOT_COUNT; i++) {
            ItemStack stack = inventory.getSlot(i);

            if (stack != null) {
                sync.itemIds[i] = stack.itemId();
                sync.quantities[i] = stack.quantity();
            }
        }

        connection.sendTCP(sync);
    }

    private static void handleDeadPlayers(List<Integer> deadPlayers, Server server) {
        for (int playerId : deadPlayers) {
            handlePlayerDeath(playerId, server);
        }
    }

    private static void handlePlayerDeath(int playerId, Server server) {
        overseerTelemetry.recordPlayerDeath();

        Inventory inventory = playerInventories.get(playerId);
        if (inventory != null) {
            for (int i = 0; i < Inventory.SLOT_COUNT; i++) {
                inventory.clearSlot(i);
            }

            for (Connection client : server.getConnections()) {
                if (client.getID() == playerId) {
                    sendInventorySync(client, inventory);
                    break;
                }
            }
        }

        PlayerPosition position = players.get(playerId);
        if (position != null) {
            position.moving = false;
            position.heldItemId = "";
            server.sendToAllTCP(position);
        }

        CombatPlayer combatPlayer = combatPlayers.get(playerId);
        if (combatPlayer != null) {
            server.sendToTCP(playerId, healthPacket(combatPlayer));
        }

        System.out.println("SERVER: Player " + playerId + " died.");
    }

    private static void syncHunger(float delta, Server server) {
        hungerSyncTimer += delta;

        if (hungerSyncTimer >= HUNGER_SYNC_INTERVAL) {
            hungerSyncTimer = 0f;

            for (Map.Entry<Integer, SurvivalPlayer> entry : survivalPlayers.entrySet()) {
                int playerId = entry.getKey();
                float hunger = entry.getValue().hunger();

                server.sendToTCP(
                    playerId,
                    new Network.PlayerHunger(playerId, hunger)
                );
            }
        }
    }

    private static void syncStarvationHealth(float delta, Server server) {
        starvationHealthSyncTimer += delta;

        if (starvationHealthSyncTimer >= STARVATION_HEALTH_SYNC_INTERVAL) {
            starvationHealthSyncTimer = 0f;

            for (Map.Entry<Integer, SurvivalPlayer> entry : survivalPlayers.entrySet()) {
                int playerId = entry.getKey();
                SurvivalPlayer survivalPlayer = entry.getValue();
                CombatPlayer combatPlayer = combatPlayers.get(playerId);

                if (survivalPlayer.isStarving()
                    && combatPlayer != null
                    && combatPlayer.isAlive()) {
                    server.sendToTCP(playerId, healthPacket(combatPlayer));
                }
            }
        }
    }

    private static void syncRegenerationHealth(float delta, Server server) {
        regenerationHealthSyncTimer += delta;

        if (regenerationHealthSyncTimer >= REGENERATION_HEALTH_SYNC_INTERVAL) {
            regenerationHealthSyncTimer = 0f;

            for (Map.Entry<Integer, SurvivalPlayer> entry : survivalPlayers.entrySet()) {
                int playerId = entry.getKey();
                SurvivalPlayer survivalPlayer = entry.getValue();
                CombatPlayer combatPlayer = combatPlayers.get(playerId);

                if (survivalPlayer.hunger() > SurvivalRules.HEALTH_REGENERATION_HUNGER_THRESHOLD
                    && combatPlayer != null
                    && combatPlayer.health() <= CombatRules.PLAYER_MAX_HEALTH
                    && combatPlayer.isAlive()) {
                    server.sendToTCP(playerId, healthPacket(combatPlayer));
                }
            }
        }
    }

    public static void update(float delta, Server server) {
        long tickStartNs = System.nanoTime();
        processGameTasks();

        if (!gameStarted || server.getConnections().isEmpty()) return;

        boolean isNight = timeTimer > DAY_LENGTH_SECONDS * NIGHT_THRESHOLD;

        weatherSystem.update(
            delta,
            worldChunks,
            broadcastToRegistered,
            extinguishedCampfires
        );

        handleDeadPlayers(survival.update(delta, survivalPlayers, combatPlayers, weatherSystem.current()), server);
        syncHunger(delta, server);
        syncStarvationHealth(delta, server);
        syncRegenerationHealth(delta, server);

        updateMobSpawning(delta, isNight);
        aiSystem.update(delta, aiPlayers.values());
        for (AiEntity deadEnemy : aiSystem.removeDead()) {
            combatSystem.remove(deadEnemy.combatId());
            overseerTelemetry.recordEnemyKill();
        }
        mobSyncTimer += delta;
        if (mobSyncTimer >= MOB_SYNC_INTERVAL) {
            mobSyncTimer = 0f;
            server.sendToAllUDP(createMobSync());
        }

        float actualTickMs = (System.nanoTime() - tickStartNs) / 1_000_000.0f;
        overseerTelemetry.update(delta, actualTickMs, day, isNight, aiSystem.getEntities().size(), combatPlayers, playerInventories, weatherSystem.current().name());

        timeTimer += delta;
        syncTimer += delta;

        if (timeTimer >= DAY_LENGTH_SECONDS) {
            timeTimer = 0;
            day++;
            System.out.println("SERVER: A new day begins! Day " + day);
        }

        if (syncTimer >= SERVER_SYNC_INTERVAL) {
            syncTimer = 0f;

            TimeSync syncPacket = new TimeSync();
            syncPacket.currentDay = day;
            syncPacket.isNight = isNight;
            server.sendToAllTCP(syncPacket);

            if (day > WIN_THRESHOLD) {
                GameEnd endPacket = new GameEnd();
                endPacket.isVictory = true;
                server.sendToAllTCP(endPacket);
                System.out.println("SERVER: " + WIN_THRESHOLD + " days survived. Victory packet sent!");
                System.exit(0); // Close server when win is reached
            }
        }
    }

    private static Chunk findChunk(int tileX, int tileY) {
        int chunkX = Chunk.chunkCoordinate(tileX);
        int chunkY = Chunk.chunkCoordinate(tileY);

        for (Chunk chunk : worldChunks) {
            if (chunk.getChunkX() == chunkX && chunk.getChunkY() == chunkY) {
                return chunk;
            }
        }

        Chunk newChunk = worldGenerator.generateChunk(chunkX, chunkY);
        worldChunks.add(newChunk);

        return newChunk;
    }

    private static void updateMobSpawning(float delta, boolean isNight) {
        // Despawn idle/wandering mobs far from all players
        for (AiEntity entity : aiSystem.getEntities()) {
            if (!entity.canAcquireTarget()) continue;
            boolean nearAny = false;
            for (PlayerPosition p : players.values()) {
                float dx = entity.getPosition().x - (p.x + 16f);
                float dy = entity.getPosition().y - (p.y + 16f);
                if (dx * dx + dy * dy <= MOB_DESPAWN_RADIUS * MOB_DESPAWN_RADIUS) {
                    nearAny = true;
                    break;
                }
            }
            if (!nearAny) {
                entity.setHealth(0f);
            }
        }

        OverseerDecision.SpawnDecisionData decision = overseerTelemetry.getSpawnDecision(isNight);
        if (!decision.enabled || players.isEmpty()) return;

        mobSpawnTimer += delta;
        if (mobSpawnTimer < decision.interval_seconds) return;
        mobSpawnTimer = 0f;

        int remaining = decision.max_alive - aiSystem.getEntities().size();
        int toSpawn = Math.min(decision.recommended_count, remaining);
        if (toSpawn <= 0) return;

        List<PlayerPosition> activePlayers = new ArrayList<>(players.values());
        for (int i = 0; i < toSpawn; i++) {
            PlayerPosition anchor = activePlayers.get((int) (Math.random() * activePlayers.size()));
            AggressiveMobType type = Math.random() < (isNight ? 0.35 : 0.20)
                ? AggressiveMobType.BEAR
                : AggressiveMobType.WOLF;

            for (int attempt = 0; attempt < 10; attempt++) {
                double angle = Math.random() * Math.PI * 2.0;
                double dist = MIN_SPAWN_RADIUS + Math.random() * (MAX_SPAWN_RADIUS - MIN_SPAWN_RADIUS);
                float worldX = (float) (anchor.x + 16f + Math.cos(angle) * dist);
                float worldY = (float) (anchor.y + 16f + Math.sin(angle) * dist);
                int tileX = (int) Math.floor(worldX / TILE_SIZE);
                int tileY = (int) Math.floor(worldY / TILE_SIZE);
                float centerX = (tileX + 0.5f) * TILE_SIZE;
                float centerY = (tileY + 0.5f) * TILE_SIZE;
                if (!aiSystem.canSpawnAt(centerX, centerY)) {continue;}
                boolean tooClose = false;
                for (PlayerPosition other : activePlayers) {
                    float dx = centerX - (other.x + 16f);
                    float dy = centerY - (other.y + 16f);
                    if (dx * dx + dy * dy < MIN_SPAWN_RADIUS * MIN_SPAWN_RADIUS) {
                        tooClose = true;
                        break;
                    }
                }
                if (tooClose) continue;

                String id = type.name().toLowerCase() + "-" + (nextMobSeq++);
                AggressiveAiEntity mob = aiSystem.spawnAggressive(id, centerX, centerY, type);
                combatSystem.register(mob);
                break;
            }
        }
    }

    private static MobSync createMobSync() {
        List<MobSnapshot> snapshots = new ArrayList<>();
        for (AiEntity entity : aiSystem.getEntities()) {
            if (!(entity instanceof AggressiveAiEntity mob)) continue;
            MobSnapshot snapshot = new MobSnapshot();
            snapshot.id = mob.getId();
            snapshot.type = mob.getType().name();
            snapshot.state = mob.getCurrentState().name();
            snapshot.x = mob.getPosition().x;
            snapshot.y = mob.getPosition().y;
            snapshot.health = mob.getHealth();
            snapshots.add(snapshot);
        }
        MobSync sync = new MobSync();
        sync.mobs = snapshots.toArray(new MobSnapshot[0]);
        return sync;
    }

    private static void executeOnGameThread(Runnable task) {
        gameTasks.add(task);
    }

    private static void processGameTasks() {
        Runnable task;

        while ((task = gameTasks.poll()) != null) {
            task.run();
        }
    }
}
