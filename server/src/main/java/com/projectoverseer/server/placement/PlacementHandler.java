package com.projectoverseer.server.placement;

import com.esotericsoftware.kryonet.Connection;
import com.projectoverseer.gameplay.Inventory;
import com.projectoverseer.server.ai.AiEntity;
import com.projectoverseer.server.combat.CombatPlayer;
import com.projectoverseer.shared.placement.PlacedObject;
import com.projectoverseer.shared.placement.PlacementActors;
import com.projectoverseer.shared.placement.PlacementKey.Bounds;
import com.projectoverseer.shared.placement.PlacementProtocol.PlaceObjectRequest;
import com.projectoverseer.shared.placement.PlacementProtocol.PlacedObjectSync;
import com.projectoverseer.shared.placement.PlacementProtocol.PlacementRejected;
import com.projectoverseer.shared.placement.PlacementResult;
import com.projectoverseer.shared.placement.PlacementKey;
import com.projectoverseer.shared.placement.PlacementProtocol.InteractObjectRequest;
import com.projectoverseer.shared.placement.PlacementProtocol.HitObjectRequest;
import com.projectoverseer.shared.placement.PlacementProtocol.PlacedObjectHit;
import com.projectoverseer.shared.placement.PlacementProtocol.PlacedObjectRemoved;
import com.projectoverseer.shared.Network.CampfireUpdated;
import com.projectoverseer.shared.placement.PlacementProtocol.LightCampfireRequest;

import java.util.List;

import java.util.Collection;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

import static com.projectoverseer.shared.placement.PlacementResult.*;

public final class PlacementHandler {

    private final PlacementService service;
    private final Map<Integer, CombatPlayer> players;
    private final Map<Integer, Inventory> inventories;
    private final Collection<AiEntity> mobs;
    private final BiConsumer<Connection, Inventory> syncInventory;
    private final Consumer<Object> broadcast;

    public PlacementHandler(
        PlacementService service,
        Map<Integer, CombatPlayer> players,
        Map<Integer, Inventory> inventories,
        Collection<AiEntity> mobs,
        BiConsumer<Connection, Inventory> syncInventory,
        Consumer<Object> broadcast
    ) {
        this.service = service;
        this.players = players;
        this.inventories = inventories;
        this.mobs = mobs;
        this.syncInventory = syncInventory;
        this.broadcast = broadcast;
    }

    public void handle(
        Connection connection,
        PlaceObjectRequest request
    ) {
        CombatPlayer player = activePlayer(connection, request.key());

        if (player == null) {
            return;
        }

        Inventory inventory = inventories.get(connection.getID());

        PlacementService.Result result = service.tryPlace(
            actorsFor(player),
            inventory,
            request.selectedSlot(),
            request.expected(),
            request.key()
        );

        PlacementResult status = result.status();

        if (!status.isValid()) {
            connection.sendTCP(
                new PlacementRejected(request.key(), status)
            );

            if (inventory != null
                && (status == MISSING_ITEM || status == ITEM_MISMATCH)) {
                syncInventory.accept(connection, inventory);
            }

            return;
        }

        syncInventory.accept(connection, inventory);
        broadcast.accept(new PlacedObjectSync(result.object()));
    }

    public void handleInteraction(
        Connection connection,
        InteractObjectRequest request
    ) {
        CombatPlayer player = activePlayer(connection, request.key());

        if (player == null) {
            return;
        }

        PlacementService.Result result = service.tryInteract(
            actorsFor(player),
            request.objectId(),
            request.key(),
            request.expectedState()
        );

        if (!result.status().isValid()) {
            connection.sendTCP(
                new PlacementRejected(
                    request.key(),
                    result.status()
                )
            );
            return;
        }

        broadcast.accept(new PlacedObjectSync(result.object()));
    }

    public void handleLight(
        Connection connection,
        LightCampfireRequest request,
        List<CampfireUpdated> extinguished
    ) {
        PlacementKey key = request.key();

        CombatPlayer player = activePlayer(connection, key);

        if (player == null) {
            return;
        }

        Inventory inventory = inventories.get(connection.getID());

        PlacementResult status = service.tryLightCampfire(
            actorsFor(player),
            inventory,
            request.selectedSlot(),
            request.objectId(),
            key
        );

        if (!status.isValid()) {
            connection.sendTCP(
                new PlacementRejected(key, status)
            );

            return;
        }

        if (request.objectId() == LightCampfireRequest.GENERATED) {
            extinguished.removeIf(
                fire -> fire.tileX == key.tileX()
                    && fire.tileY == key.tileY()
            );

            broadcast.accept(
                new CampfireUpdated(
                    key.tileX(),
                    key.tileY(),
                    1
                )
            );
        } else {
            broadcast.accept(
                new PlacedObjectSync(
                    service.get(key)
                )
            );
        }

        syncInventory.accept(connection, inventory);
    }

    public boolean handleHit(
        Connection connection,
        HitObjectRequest request
    ) {
        CombatPlayer player = activePlayer(
            connection,
            request.key()
        );

        if (player == null) {
            return false;
        }

        Inventory inventory = inventories.get(connection.getID());

        PlacementService.HitResult result = service.tryHit(
            actorsFor(player),
            inventory,
            request.selectedSlot(),
            request.objectId(),
            request.key()
        );

        if (!result.status().isValid()) {
            connection.sendTCP(
                new PlacementRejected(
                    request.key(),
                    result.status()
                )
            );

            return false;
        }

        broadcast.accept(new PlacedObjectHit(
            request.objectId(),
            request.key()
        ));

        if (result.destroyed()) {
            broadcast.accept(new PlacedObjectRemoved(
                request.objectId(),
                request.key()
            ));

            syncInventory.accept(connection, inventory);
        }

        return true;
    }

    private CombatPlayer activePlayer(
        Connection connection,
        PlacementKey key
    ) {
        CombatPlayer player = players.get(connection.getID());

        if (!connection.isConnected()
            || player == null
            || !player.isAlive()) {
            return null;
        }

        if (!player.isPositioned()) {
            connection.sendTCP(
                new PlacementRejected(key, INVALID_POSITION)
            );
            return null;
        }

        return player;
    }

    public void syncTo(Connection connection) {
        for (PlacedObject object : service.snapshot()) {
            connection.sendTCP(
                new PlacedObjectSync(object)
            );
        }
    }

    private PlacementActors actorsFor(CombatPlayer player) {
        Iterable<Bounds> others = () -> players.values().stream()
            .filter(other -> other.playerId() != player.playerId())
            .filter(CombatPlayer::isAlive)
            .filter(CombatPlayer::isPositioned)
            .map(other -> PlacementActors.playerFeet(
                other.x(),
                other.y()
            ))
            .iterator();

        Iterable<Bounds> livingMobs = () -> mobs.stream()
            .filter(AiEntity::isAlive)
            .map(mob -> PlacementActors.mobBounds(
                mob.getPosition().x,
                mob.getPosition().y
            ))
            .iterator();

        return new PlacementActors(
            player.x(),
            player.y(),
            others,
            livingMobs
        );
    }
}
