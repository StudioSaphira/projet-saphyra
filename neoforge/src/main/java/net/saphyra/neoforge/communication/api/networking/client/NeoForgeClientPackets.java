package net.saphyra.neoforge.communication.api.networking.client;

import net.minecraft.client.Minecraft;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.network.registration.NetworkRegistry;
import net.saphyra.common.communication.api.networking.client.ClientPacketSender;
import net.saphyra.common.core.api.platform.PlatformServices;

/** Binds the NeoForge client sender without loading client classes on a dedicated server. */
public final class NeoForgeClientPackets {
    private NeoForgeClientPackets() {}

    public static void initialize() {
        PlatformServices.registerExtension(ClientPacketSender.class, payload -> {
            var connection = Minecraft.getInstance().getConnection();
            if (connection == null || !NetworkRegistry.hasChannel(connection, payload.type().id())) return false;
            ClientPacketDistributor.sendToServer(payload);
            return true;
        });
    }
}
