package uz.azamat.lagdetektor;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import org.joml.primitives.AABBdc;
import org.joml.primitives.AABBic;
import org.valkyrienskies.core.api.ships.LoadedServerShip;
import org.valkyrienskies.core.api.ships.Ship;
import org.valkyrienskies.mod.common.VSGameUtilsKt;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.LongAdder;

/** Numbers gathered on the server thread and read by the client. */
public final class Stats {
    static volatile MinecraftServer server;
    static volatile boolean recording;
    static final ConcurrentHashMap<String, LongAdder> BLOCK_ENTITIES = new ConcurrentHashMap<>();
    static final ConcurrentHashMap<String, LongAdder> ENTITIES = new ConcurrentHashMap<>();
    static final LongAdder TICK_NANOS = new LongAdder();
    static final LongAdder TICKS = new LongAdder();
    static volatile String shipState = State.NONE;
    static volatile String shipInfo = "";
    private static long tickStart;

    static final class State {
        static final String NONE = "mashina yo'q";
        static final String STILL = "mashina turibdi";
        static final String MOVING = "mashina yuryapti";
        static final String ON_STILL = "mashina ustida (turibdi)";
        static final String ON_MOVING = "mashina ustida (yuryapti)";
    }

    public static boolean onServerThread() {
        MinecraftServer s = server;
        return recording && s != null && s.isSameThread();
    }

    public static void blockEntity(String type, long nanos) {
        BLOCK_ENTITIES.computeIfAbsent(type, k -> new LongAdder()).add(nanos);
    }

    public static void entity(String type, long nanos) {
        if (onServerThread()) {
            ENTITIES.computeIfAbsent(type, k -> new LongAdder()).add(nanos);
        }
    }

    static void tickStart() {
        tickStart = System.nanoTime();
    }

    static void tickEnd(MinecraftServer s) {
        if (!recording || tickStart == 0) {
            return;
        }
        TICK_NANOS.add(System.nanoTime() - tickStart);
        TICKS.increment();
        if (s.getTickCount() % 10 == 0) {
            try {
                ships(s);
            } catch (Throwable t) {
                shipInfo = "kema ma'lumotini o'qib bo'lmadi: " + t;
            }
        }
    }

    private static void ships(MinecraftServer s) {
        if (s.getPlayerList().getPlayers().isEmpty()) {
            return;
        }
        ServerPlayer player = s.getPlayerList().getPlayers().get(0);
        ServerLevel level = player.serverLevel();
        String state = State.NONE;
        String info = "";
        double nearest = 48;
        for (Ship ship : VSGameUtilsKt.getShipObjectWorld(level).getLoadedShips()) {
            if (!(ship instanceof LoadedServerShip loaded)) {
                continue;
            }
            AABBdc box = ship.getWorldAABB();
            double dx = Math.max(0, Math.max(box.minX() - player.getX(), player.getX() - box.maxX()));
            double dy = Math.max(0, Math.max(box.minY() - player.getY(), player.getY() - box.maxY()));
            double dz = Math.max(0, Math.max(box.minZ() - player.getZ(), player.getZ() - box.maxZ()));
            double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (distance >= nearest) {
                continue;
            }
            nearest = distance;
            boolean moving = loaded.getVelocity().length() > 0.5;
            boolean on = distance < 1.5;
            state = on ? (moving ? State.ON_MOVING : State.ON_STILL) : (moving ? State.MOVING : State.STILL);
            AABBic size = loaded.getShipAABB();
            String dimensions = size == null ? "?" : (size.maxX() - size.minX()) + "x" + (size.maxY() - size.minY())
                    + "x" + (size.maxZ() - size.minZ());
            info = ship.getSlug() + ": massa " + Math.round(loaded.getInertiaData().getMass()) + " kg, o'lchami "
                    + dimensions + (loaded.isStatic() ? ", qotirilgan" : "");
        }
        shipState = state;
        shipInfo = info;
    }
}
