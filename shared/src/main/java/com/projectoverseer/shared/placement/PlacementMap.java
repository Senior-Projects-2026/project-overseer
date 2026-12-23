package com.projectoverseer.shared.placement;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Collection;
import java.util.Collections;
import com.projectoverseer.shared.placement.PlacementKey.Bounds;
import static com.projectoverseer.shared.placement.PlacementKey.HALF_THICKNESS;
import static com.projectoverseer.shared.world.ResourceGatheringRules.TILE_SIZE;

public final class PlacementMap {

    private final Map<PlacementKey, PlacedObject> objects =
        new HashMap<>();
    private final Collection<PlacedObject> values =
        Collections.unmodifiableCollection(objects.values());

    private static final PlacementAnchor[] ANCHORS = PlacementAnchor.values();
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

    public boolean blocksMovement(Bounds area) {
        if (objects.isEmpty()) {
            return false;
        }

        int minX = tileAt(area.x() - HALF_THICKNESS);
        int minY = tileAt(area.y() - HALF_THICKNESS);
        int maxX = tileAt(area.x() + area.width() + HALF_THICKNESS);
        int maxY = tileAt(area.y() + area.height() + HALF_THICKNESS);

        for (long y = minY; y <= maxY; y++) {
            for (long x = minX; x <= maxX; x++) {
                for (PlacementAnchor anchor : ANCHORS) {
                    PlacementKey key = new PlacementKey((int) x, (int) y, anchor);

                    if (blocks(key) && area.overlaps(key.bounds())) {
                        return true;
                    }
                }
            }
        }

        return false;
    }

    private static int tileAt(double coordinate) {
        return (int) Math.floor(coordinate / TILE_SIZE);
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
