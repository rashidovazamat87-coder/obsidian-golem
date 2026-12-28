package uz.azamat.streamtest;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.text.TextComponentString;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.PlayerEvent;

/** Who is streaming and who is watching (server side only). */
public class ServerStreams {
    private static final Set<UUID> LIVE = new HashSet<>();
    private static final Map<UUID, UUID> WATCHING = new HashMap<>(); // viewer -> streamer

    static void clear() {
        LIVE.clear();
        WATCHING.clear();
    }

    static void say(EntityPlayerMP p, String s) {
        p.sendMessage(new TextComponentString("\u00a7b[Stream] \u00a7f" + s));
    }

    static void start(MinecraftServer server, EntityPlayerMP p) {
        LIVE.add(p.getUniqueID());
        StreamTest.NET.sendTo(new StateMessage(StateMessage.CAPTURE_ON, p.getName()), p);
        for (EntityPlayerMP o : server.getPlayerList().getPlayers()) {
            say(o, p.getName() + " jonli efir boshladi. Ko'rish: /stream watch " + p.getName());
        }
    }

    static void watch(MinecraftServer server, EntityPlayerMP viewer, String name) {
        EntityPlayerMP target = null;
        if (name != null) {
            EntityPlayerMP t = server.getPlayerList().getPlayerByUsername(name);
            if (t != null && LIVE.contains(t.getUniqueID())) target = t;
        } else {
            // prefer somebody else's stream, fall back to our own (one-phone test)
            for (UUID id : LIVE) {
                EntityPlayerMP t = server.getPlayerList().getPlayerByUUID(id);
                if (t != null && (target == null || target == viewer)) target = t;
            }
        }
        if (target == null) {
            say(viewer, "Jonli efir topilmadi. Efir boshlash: /stream start");
            return;
        }
        WATCHING.put(viewer.getUniqueID(), target.getUniqueID());
        StreamTest.NET.sendTo(new StateMessage(StateMessage.WATCH, target.getName()), viewer);
        if (target != viewer) say(target, viewer.getName() + " efiringizni ko'ryapti");
    }

    static void leave(EntityPlayerMP viewer) {
        if (WATCHING.remove(viewer.getUniqueID()) != null) {
            StreamTest.NET.sendTo(new StateMessage(StateMessage.UNWATCH, ""), viewer);
        }
    }

    static void stop(MinecraftServer server, UUID streamer) {
        if (!LIVE.remove(streamer)) return;
        EntityPlayerMP p = server.getPlayerList().getPlayerByUUID(streamer);
        if (p != null) {
            StreamTest.NET.sendTo(new StateMessage(StateMessage.CAPTURE_OFF, ""), p);
            say(p, "Efir to'xtatildi");
        }
        WATCHING.entrySet().removeIf(e -> {
            if (!e.getValue().equals(streamer)) return false;
            EntityPlayerMP v = server.getPlayerList().getPlayerByUUID(e.getKey());
            if (v != null) StreamTest.NET.sendTo(new StateMessage(StateMessage.UNWATCH, ""), v);
            return true;
        });
    }

    static void relay(EntityPlayerMP from, FrameMessage m) {
        if (!LIVE.contains(from.getUniqueID())) return;
        if (m.count < 1 || m.count > StreamTest.MAX_PARTS || m.index < 0 || m.index >= m.count) return;
        MinecraftServer server = from.getServer();
        for (Map.Entry<UUID, UUID> e : WATCHING.entrySet()) {
            if (!e.getValue().equals(from.getUniqueID())) continue;
            EntityPlayerMP v = server.getPlayerList().getPlayerByUUID(e.getKey());
            if (v != null) StreamTest.NET.sendTo(m, v);
        }
    }

    @SubscribeEvent
    public void logout(PlayerEvent.PlayerLoggedOutEvent e) {
        UUID id = e.player.getUniqueID();
        WATCHING.remove(id);
        if (e.player.getServer() != null) stop(e.player.getServer(), id);
    }
}
