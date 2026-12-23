package com.projectoverseer.shared.placement;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Collection;
import java.util.Collections;

public final class PlacementMap {

    private final Map<PlacementKey, PlacedObject> objects =
        new HashMap<>();
    private final Collection<PlacedObject> values =
        Collections.unmodifiableCollection(objects.values());

    public Collection<PlacedObject> values() {
        return values;
    }

    public PlacedObject get(PlacementKey key) {
        return objects.get(key);
    }

    public boolean tryAdd(PlacedObject object) {
        return objects.putIfAbsent(
            object.key(),
            object
        ) == null;
    }

    public boolean trySetState(
        PlacedObject current,
        PlacedObject.State next
    ) {
        if (next == null
            || current.state() == next
            || !next.supports(current.type())) {

            return false;
        }

        PlacedObject updated = new PlacedObject(
            current.id(),
            current.type(),
            current.key(),
            next
        );

        return objects.replace(
            current.key(),
            current,
            updated
        );
    }

    public boolean tryReplace(PlacedObject current, PlacedObject replacement) {
        return replacement.id() > current.id()
            && replacement.key().equals(current.key())
            && objects.replace(current.key(), current, replacement);
    }

    public void clear() {
        objects.clear();
    }

    public boolean remove(PlacedObject current) {
        return objects.remove(
            current.key(),
            current
        );
    }

    public boolean blocksTile(int x, int y) {
        return blocks(
            new PlacementKey(
                x,
                y,
                PlacementAnchor.TILE
            )
        );
    }

    public boolean blocksEdge(
        int x,
        int y,
        int nextX,
        int nextY
    ) {
        return blocks(
            PlacementKey.between(
                x,
                y,
                nextX,
                nextY
            )
        );
    }

    private boolean blocks(PlacementKey key) {
        PlacedObject object = objects.get(key);

        return object != null
            && object.blocksMovement();
    }

    public List<PlacedObject> snapshot() {
        return List.copyOf(objects.values());
    }
}
