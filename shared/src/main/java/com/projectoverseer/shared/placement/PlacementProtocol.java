package com.projectoverseer.shared.placement;

import com.esotericsoftware.kryo.Kryo;
import com.esotericsoftware.kryo.serializers.EnumNameSerializer;
import com.projectoverseer.shared.items.ItemType;

import java.util.Objects;

public final class PlacementProtocol {

    private PlacementProtocol() {
    }

    public static void register(Kryo kryo) {
        registerEnum(kryo, ItemType.class);
        registerEnum(kryo, PlacementAnchor.class);
        registerEnum(kryo, PlacedObject.State.class);
        registerEnum(kryo, PlacementResult.class);

        kryo.register(PlacementKey.class);
        kryo.register(PlacedObject.class);

        kryo.register(PlaceObjectRequest.class);
        kryo.register(PlacedObjectSync.class);
        kryo.register(PlacementRejected.class);
        kryo.register(PlacedObjectRemoved.class);
        kryo.register(InteractObjectRequest.class);
        kryo.register(HitObjectRequest.class);
        kryo.register(PlacedObjectHit.class);
        kryo.register(LightCampfireRequest.class);
    }

    private static <E extends Enum<E>> void registerEnum(
        Kryo kryo,
        Class<E> type
    ) {
        kryo.register(type, new EnumNameSerializer(type));
    }

    public record PlaceObjectRequest(
        int selectedSlot,
        ItemType expected,
        PlacementKey key
    ) {
    }

    public record PlacedObjectSync(PlacedObject object) {
        public PlacedObjectSync {
            Objects.requireNonNull(object, "object");
        }
    }

    public record PlacementRejected(
        PlacementKey key,
        PlacementResult reason
    ) {
        public PlacementRejected {
            if (reason == null || reason.isValid()) {
                throw new IllegalArgumentException(
                    "Invalid placement rejection"
                );
            }
        }
    }

    public record PlacedObjectRemoved(
        long objectId,
        PlacementKey key
    ) {
        public PlacedObjectRemoved {
            Objects.requireNonNull(key, "key");

            if (objectId <= 0) {
                throw new IllegalArgumentException(
                    "Invalid object ID: " + objectId
                );
            }
        }

        public PlacedObjectRemoved(PlacedObject object) {
            this(object.id(), object.key());
        }

        public boolean matches(PlacedObject current) {
            return current != null
                && current.id() == objectId
                && current.key().equals(key);
        }
    }
    public record InteractObjectRequest(
        long objectId,
        PlacementKey key,
        PlacedObject.State expectedState
    ) {
    }
    public record HitObjectRequest(
        long objectId,
        PlacementKey key,
        int selectedSlot
    ) {
    }

    public record PlacedObjectHit(
        long objectId,
        PlacementKey key
    ) {
    }
    public record LightCampfireRequest(
        long objectId,
        PlacementKey key,
        int selectedSlot
    ) {
        public static final long GENERATED = 0L;
    }
}
