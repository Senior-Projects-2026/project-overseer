package com.projectoverseer.gameplay;

import com.projectoverseer.shared.placement.PlacedObject;
import com.projectoverseer.shared.placement.PlacementKey;
import com.projectoverseer.shared.placement.PlacementMap;
import com.projectoverseer.shared.placement.PlacementProtocol.PlacedObjectRemoved;
import com.projectoverseer.shared.placement.PlacementProtocol.PlacedObjectSync;

import java.util.HashMap;
import java.util.Map;

public final class PlacementSyncController {

    private final PlacementMap placements;
    private final Map<PlacementKey, Long> removedIds = new HashMap<>();

    public PlacementSyncController(PlacementMap placements) {
        this.placements = placements;
    }

    public boolean apply(PlacedObjectSync sync) {
        PlacedObject incoming = sync.object();
        PlacementKey key = incoming.key();
        PlacedObject current = placements.get(key);

        if (current == null) {
            if (incoming.id() <= removedIds.getOrDefault(key, 0L)) {
                return false;
            }

            removedIds.remove(key);
            return placements.tryAdd(incoming);
        }

        if (incoming.id() != current.id()) {
            return placements.tryReplace(current, incoming);
        }

        return incoming.type() == current.type()
            && placements.trySetState(current, incoming.state());
    }

    public boolean apply(PlacedObjectRemoved removed) {
        PlacementKey key = removed.key();
        PlacedObject current = placements.get(key);

        if (current == null) {
            removedIds.merge(key, removed.objectId(), Math::max);
            return false;
        }

        if (!removed.matches(current) || !placements.remove(current)) {
            return false;
        }

        removedIds.put(key, removed.objectId());
        return true;
    }

    public void reset() {
        placements.clear();
        removedIds.clear();
    }
}
