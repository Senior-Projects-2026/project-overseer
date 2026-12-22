package com.projectoverseer.server.placement;

import com.esotericsoftware.kryonet.Connection;
import com.projectoverseer.gameplay.Inventory;
import com.projectoverseer.gameplay.ItemStack;
import com.projectoverseer.server.ai.AggressiveMobType;
import com.projectoverseer.server.ai.AiEntity;
import com.projectoverseer.server.ai.AiSystem;
import com.projectoverseer.server.combat.CombatPlayer;
import com.projectoverseer.shared.placement.PlacedObject;
import com.projectoverseer.shared.placement.PlacementKey;
import com.projectoverseer.shared.placement.PlacementMap;
import com.projectoverseer.shared.placement.PlacementProtocol.*;
import com.projectoverseer.shared.world.Chunk;
import com.projectoverseer.shared.world.TileType;
import com.projectoverseer.shared.world.WeatherType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static com.projectoverseer.shared.items.ItemType.*;
import static com.projectoverseer.shared.placement.PlacementAnchor.*;
import static com.projectoverseer.shared.placement.PlacementResult.*;
import static org.junit.jupiter.api.Assertions.*;

public class PlacementHandlerTest {

    private static final PlacementKey CELL =
        new PlacementKey(0, 0, TILE);

    private static final PlaceObjectRequest REQUEST =
        new PlaceObjectRequest(8, FURNACE, CELL);

    private final PlacementMap map = new PlacementMap();

    private final Map<Integer, CombatPlayer> players =
        new HashMap<>();

    private final CombatPlayer player = new CombatPlayer(1);

    private final Inventory inventory = new Inventory();

    private final AiSystem ai = new AiSystem();

    private final List<PlacedObjectSync> broadcasts =
        new ArrayList<>();

    private final List<Object> replies = new ArrayList<>();

    private final List<Integer> revisions = new ArrayList<>();

    private PlacementHandler handler;

    private boolean connected = true;

    private final Connection connection = new Connection() {
        @Override
        public int getID() {
            return 1;
        }

        @Override
        public boolean isConnected() {
            return connected;
        }

        @Override
        public int sendTCP(Object packet) {
            replies.add(packet);
            return 1;
        }
    };

    @BeforeEach
    public void setUp() {
        Chunk chunk = new Chunk(0, 0, TileType.GRASS);

        PlacementService service = new PlacementService(
            map,
            (x, y) -> chunk,
            () -> WeatherType.CLEAR
        );

        player.updatePosition(32, 32);

        players.put(1, player);

        inventory.setSlot(
            8,
            new ItemStack(FURNACE.itemId(), 1)
        );

        handler = new PlacementHandler(
            service,
            players,
            Map.of(1, inventory),
            ai.getEntities(),
            (recipient, updated) -> {
                assertSame(connection, recipient);
                assertSame(inventory, updated);
                revisions.add(updated.getRevision());
            },
            broadcasts::add
        );
    }

    @Test
    public void successSyncsTheOwnersNewRevisionAndBroadcastsOnce() {
        int revision = inventory.getRevision();

        handler.handle(connection, REQUEST);

        assertNull(inventory.getSlot(8));

        assertEquals(
            List.of(revision + 1),
            revisions
        );

        assertEquals(
            List.of(new PlacedObjectSync(map.get(CELL))),
            broadcasts
        );

        assertTrue(replies.isEmpty());
    }

    @Test
    public void missingPositionDoesNotDefaultToWorldOrigin() {
        players.put(1, new CombatPlayer(1));

        handler.handle(connection, REQUEST);

        assertEquals(
            List.of(new PlacementRejected(
                CELL,
                INVALID_POSITION
            )),
            replies
        );

        assertNotNull(inventory.getSlot(8));
        assertTrue(broadcasts.isEmpty());
        assertTrue(revisions.isEmpty());
    }

    @Test
    public void disconnectedDeadAndUnknownPlayersCannotPlace() {
        connected = false;

        handler.handle(connection, REQUEST);

        connected = true;

        player.takeDamage(1000);

        handler.handle(connection, REQUEST);

        players.clear();

        handler.handle(connection, REQUEST);

        assertTrue(map.snapshot().isEmpty());
        assertNotNull(inventory.getSlot(8));

        assertTrue(replies.isEmpty());
        assertTrue(revisions.isEmpty());
        assertTrue(broadcasts.isEmpty());
    }

    @Test
    public void onlyLivingPositionedPlayersBlockPlacement() {
        CombatPlayer other = new CombatPlayer(2);

        players.put(2, other);

        other.updatePosition(0, 0);

        handler.handle(connection, REQUEST);

        assertEquals(
            List.of(new PlacementRejected(
                CELL,
                PLAYER_BLOCKING
            )),
            replies
        );

        assertTrue(revisions.isEmpty());
        assertTrue(broadcasts.isEmpty());

        other.takeDamage(1000);

        players.put(3, new CombatPlayer(3));

        handler.handle(connection, REQUEST);

        assertNotNull(map.get(CELL));
    }

    @Test
    public void mobsSpawnedAfterSetupBlockUntilDeath() {
        AiEntity mob = ai.spawn(
            "wolf",
            16,
            16,
            AggressiveMobType.WOLF.config()
        );

        handler.handle(connection, REQUEST);

        assertEquals(
            List.of(new PlacementRejected(
                CELL,
                MOB_BLOCKING
            )),
            replies
        );

        assertTrue(broadcasts.isEmpty());

        mob.setHealth(0);

        handler.handle(connection, REQUEST);

        assertNotNull(map.get(CELL));
    }

    @Test
    public void staleSlotResyncsOnlyTheOwnerWithoutConsumingItems() {
        inventory.setSlot(
            8,
            new ItemStack(TORCH.itemId(), 3)
        );

        int revision = inventory.getRevision();

        handler.handle(connection, REQUEST);

        assertEquals(
            3,
            inventory.getSlot(8).quantity()
        );

        inventory.clearSlot(8);

        handler.handle(connection, REQUEST);

        assertEquals(
            List.of(
                new PlacementRejected(CELL, ITEM_MISMATCH),
                new PlacementRejected(CELL, MISSING_ITEM)
            ),
            replies
        );

        assertEquals(
            List.of(revision, revision + 1),
            revisions
        );

        assertTrue(broadcasts.isEmpty());
        assertTrue(map.snapshot().isEmpty());
    }

    @Test
    public void joiningPlayerReceivesCurrentStateWithoutRemovedObjects() {
        PlacedObject gate = PlacedObject.create(
            1,
            FENCE_GATE,
            new PlacementKey(3, 3, EDGE_X)
        );

        PlacedObject torch = PlacedObject.create(
            2,
            TORCH,
            CELL
        );

        assertTrue(map.tryAdd(gate));
        assertTrue(map.tryAdd(torch));

        assertTrue(
            map.trySetState(
                gate,
                PlacedObject.State.OPEN
            )
        );

        assertTrue(map.remove(torch));

        handler.syncTo(connection);

        assertEquals(
            List.of(
                new PlacedObjectSync(map.get(gate.key()))
            ),
            replies
        );

        assertTrue(broadcasts.isEmpty());
        assertTrue(revisions.isEmpty());
    }
}
