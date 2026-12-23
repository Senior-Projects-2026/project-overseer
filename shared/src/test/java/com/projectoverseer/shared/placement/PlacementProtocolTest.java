package com.projectoverseer.shared.placement;

import com.esotericsoftware.kryo.io.Input;
import com.esotericsoftware.kryo.io.Output;
import com.esotericsoftware.kryonet.Client;
import com.esotericsoftware.kryonet.EndPoint;
import com.esotericsoftware.kryonet.Server;
import com.projectoverseer.shared.Network;
import com.projectoverseer.shared.items.ItemType;
import com.projectoverseer.shared.placement.PlacementProtocol.*;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.io.IOException;

import static com.projectoverseer.shared.items.ItemType.*;
import static com.projectoverseer.shared.placement.PlacementAnchor.*;
import static com.projectoverseer.shared.placement.PlacementResult.*;
import static org.junit.Assert.*;

public class PlacementProtocolTest {

    private static final PlacementKey EDGE =
        new PlacementKey(-16, 17, EDGE_Y);

    private final Client client = new Client();
    private final Server server = new Server();

    @Before
    public void registerPackets() {
        Network.register(client);
        Network.register(server);
    }

    @After
    public void dispose() throws IOException {
        try {
            client.dispose();
        } finally {
            server.dispose();
        }
    }

    private static void assertRoundTrip(
        EndPoint from,
        EndPoint to,
        Object packet
    ) {
        try (Output output = new Output(128, -1)) {
            from.getKryo().writeClassAndObject(
                output,
                packet
            );

            try (Input input = new Input(output.toBytes())) {
                Object received = to.getKryo()
                    .readClassAndObject(input);

                assertEquals(packet, received);
            }
        }
    }

    @Test
    public void requestPreservesSlotTypeAndGlobalCoordinates() {
        assertRoundTrip(
            client,
            server,
            new PlaceObjectRequest(
                8,
                FENCE_GATE,
                EDGE
            )
        );

        assertRoundTrip(
            client,
            server,
            new PlaceObjectRequest(
                0,
                TORCH,
                new PlacementKey(16, -1, TILE)
            )
        );
    }

    @Test
    public void invalidRequestReachesServerValidationUnchanged() {
        assertRoundTrip(
            client,
            server,
            new PlaceObjectRequest(
                -1,
                null,
                null
            )
        );

        assertRoundTrip(
            client,
            server,
            new PlaceObjectRequest(
                9,
                FURNACE,
                EDGE
            )
        );
    }

    @Test
    public void syncPreservesEverySupportedOrientationAndState() {
        long id = 1L << 40;

        for (ItemType type : ItemType.values()) {
            for (PlacementAnchor anchor : PlacementAnchor.values()) {
                if (!anchor.accepts(type)) {
                    continue;
                }

                PlacementKey key = new PlacementKey(
                    -17,
                    16,
                    anchor
                );

                for (PlacedObject.State state : PlacedObject.State.values()) {
                    if (!state.supports(type)) {
                        continue;
                    }

                    PlacedObject object = new PlacedObject(
                        id++,
                        type,
                        key,
                        state
                    );

                    assertRoundTrip(
                        server,
                        client,
                        new PlacedObjectSync(object)
                    );
                }
            }
        }
    }

    @Test
    public void everyRejectionReasonSurvivesSerialization() {
        for (PlacementResult reason : PlacementResult.values()) {
            if (!reason.isValid()) {
                assertRoundTrip(
                    server,
                    client,
                    new PlacementRejected(
                        EDGE,
                        reason
                    )
                );
            }
        }

        assertRoundTrip(
            server,
            client,
            new PlacementRejected(
                null,
                INVALID_POSITION
            )
        );
    }

    @Test
    public void removalMatchesOnlyTheOriginalObjectAtItsLocation() {
        PlacedObject gate = PlacedObject.create(
            42,
            FENCE_GATE,
            EDGE
        );

        PlacedObjectRemoved packet =
            new PlacedObjectRemoved(gate);

        assertRoundTrip(server, client, packet);

        assertTrue(packet.matches(gate));

        assertFalse(packet.matches(null));

        assertFalse(
            packet.matches(
                PlacedObject.create(
                    43,
                    FENCE_GATE,
                    EDGE
                )
            )
        );

        assertFalse(
            packet.matches(
                PlacedObject.create(
                    42,
                    FENCE_GATE,
                    new PlacementKey(-16, 17, EDGE_X)
                )
            )
        );
    }

    @Test
    public void invalidServerPacketsAreRejected() {
        assertThrows(
            IllegalArgumentException.class,
            () -> new PlacementRejected(EDGE, VALID)
        );

        assertThrows(
            IllegalArgumentException.class,
            () -> new PlacementRejected(EDGE, null)
        );

        assertThrows(
            IllegalArgumentException.class,
            () -> new PlacedObjectRemoved(0, EDGE)
        );

        assertThrows(
            NullPointerException.class,
            () -> new PlacedObjectRemoved(1, null)
        );

        assertThrows(
            NullPointerException.class,
            () -> new PlacedObjectSync(null)
        );
    }
}
