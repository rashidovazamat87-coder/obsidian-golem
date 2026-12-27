package uz.azamat.hotspotlan;

import io.netty.channel.ChannelFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiMultiplayer;
import net.minecraft.client.network.LanServerDetector;
import net.minecraft.network.NetworkSystem;
import net.minecraft.server.integrated.IntegratedServer;
import net.minecraft.util.text.TextComponentString;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.SocketAddress;
import java.util.List;

/*
 * Private game fields are looked up by their type, not by name,
 * so the same code works with obfuscated and development names.
 */
class ClientHandler {
    private final Discovery discovery;
    private int ticks;
    private IntegratedServer announced;

    ClientHandler(Discovery discovery) {
        this.discovery = discovery;
    }

    @SubscribeEvent
    public void onTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || ++ticks % 20 != 0) {
            return;
        }
        Minecraft mc = Minecraft.getMinecraft();
        try {
            hostSide(mc);
            if (mc.currentScreen instanceof GuiMultiplayer) {
                joinSide((GuiMultiplayer) mc.currentScreen);
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void hostSide(Minecraft mc) throws Exception {
        IntegratedServer server = mc.getIntegratedServer();
        if (server == null || !server.getPublic()) {
            announced = null;
            return;
        }
        server.setOnlineMode(false);
        int port = findPort(server.getNetworkSystem());
        if (port <= 0) {
            return;
        }
        Discovery.announce(port, server.getMOTD());
        if (announced != server && mc.player != null) {
            announced = server;
            mc.player.sendMessage(new TextComponentString(
                    "HotspotLAN: room is open (offline mode, port " + port + ")"));
        }
    }

    private static int findPort(NetworkSystem network) throws Exception {
        for (Field field : NetworkSystem.class.getDeclaredFields()) {
            field.setAccessible(true);
            Object value = field.get(network);
            if (!(value instanceof List)) {
                continue;
            }
            synchronized (value) {
                for (Object item : (List<?>) value) {
                    if (item instanceof ChannelFuture) {
                        SocketAddress address = ((ChannelFuture) item).channel().localAddress();
                        if (address instanceof InetSocketAddress) {
                            return ((InetSocketAddress) address).getPort();
                        }
                    }
                }
            }
        }
        return -1;
    }

    private void joinSide(GuiMultiplayer screen) throws Exception {
        Object list = null;
        for (Field field : GuiMultiplayer.class.getDeclaredFields()) {
            if (field.getType() == LanServerDetector.LanServerList.class) {
                field.setAccessible(true);
                list = field.get(screen);
            }
        }
        if (list == null) {
            return;
        }
        for (Method method : LanServerDetector.LanServerList.class.getDeclaredMethods()) {
            Class<?>[] types = method.getParameterTypes();
            if (types.length == 2 && types[0] == String.class && types[1] == InetAddress.class) {
                method.setAccessible(true);
                long now = System.currentTimeMillis();
                for (Discovery.Room room : discovery.rooms.values()) {
                    if (now - room.seen < 5000) {
                        method.invoke(list, "[MOTD]" + room.name + "[/MOTD][AD]" + room.port + "[/AD]", room.address);
                    }
                }
            }
        }
    }
}
