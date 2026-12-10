package net.saphyra.common.communication.api.networking.configuration.client;

import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ClientConfigViewTest {
    @Test
    void lateOldPacketsCannotReplaceSettingsOnANewConnection() {
        var oldConnection = new Connection(PacketFlow.CLIENTBOUND);
        var current = new Connection(PacketFlow.CLIENTBOUND);
        var view = new ClientConfigView<Integer>();
        view.accept(oldConnection, 2);
        assertTrue(view.forConnection(current).isEmpty());
        view.accept(current, 8);
        view.accept(oldConnection, 4);
        assertEquals(8, view.forConnection(current).orElseThrow());
    }
}
