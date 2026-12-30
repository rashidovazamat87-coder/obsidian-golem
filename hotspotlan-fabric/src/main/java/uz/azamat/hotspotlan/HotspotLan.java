package uz.azamat.hotspotlan;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.client.server.LanServerDetection;
import net.minecraft.network.chat.Component;
import uz.azamat.hotspotlan.mixin.JoinMultiplayerScreenAccessor;

public class HotspotLan implements ClientModInitializer {
    static final int DISCOVERY_PORT = 44545;
    static final String HEADER = "HOTSPOTLAN1";

    private final Discovery discovery = new Discovery();
    private IntegratedServer announced;
    private int ticks;

    @Override
    public void onInitializeClient() {
        discovery.start();
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (++ticks % 20 != 0) {
                return;
            }
            hostSide(mc);
            if (mc.screen instanceof JoinMultiplayerScreen screen) {
                joinSide(screen);
            }
        });
    }

    private void hostSide(Minecraft mc) {
        IntegratedServer server = mc.getSingleplayerServer();
        if (server == null || !server.isPublished()) {
            announced = null;
            return;
        }
        server.setUsesAuthentication(false);
        int port = server.getPort();
        if (port <= 0) {
            return;
        }
        Discovery.announce(port, String.valueOf(server.getMotd()));
        if (announced != server && mc.player != null) {
            announced = server;
            mc.player.displayClientMessage(Component.literal(
                    "HotspotLAN: room is open (offline mode, port " + port + ")"), false);
        }
    }

    private void joinSide(JoinMultiplayerScreen screen) {
        LanServerDetection.LanServerList list = ((JoinMultiplayerScreenAccessor) screen).hotspotlan$getLanServerList();
        if (list == null) {
            return;
        }
        long now = System.currentTimeMillis();
        for (Discovery.Room room : discovery.rooms.values()) {
            if (now - room.seen < 5000) {
                list.addServer("[MOTD]" + room.name + "[/MOTD][AD]" + room.port + "[/AD]", room.address);
            }
        }
    }
}
