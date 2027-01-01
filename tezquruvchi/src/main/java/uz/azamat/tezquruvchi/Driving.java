package uz.azamat.tezquruvchi;

import edn.stratodonut.drivebywire.wire.ShipWireNetworkManager;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import org.valkyrienskies.core.api.ships.Ship;
import org.valkyrienskies.mod.common.VSGameUtilsKt;

import java.util.*;

/** Turns the driver's WASD into Drive-By-Wire signals. */
public final class Driving {
    static final String LEFT = "tq_left", RIGHT = "tq_right", REVERSE = "tq_reverse";
    static final int W = 1, A = 2, S = 4, D = 8;

    private record Drive(ServerLevel level, BlockPos seat) {}

    private static final Map<UUID, Drive> DRIVERS = new HashMap<>();

    static void clear() {
        DRIVERS.clear();
    }

    static void keys(ServerPlayer player, int keys) {
        Ship ship = VSGameUtilsKt.getShipMountedTo(player);
        ServerLevel level = player.serverLevel();
        BlockPos seat = ship == null ? null : Cars.get(level).seat(ship.getId());
        if (seat == null) {
            stop(player.getUUID());
            return;
        }
        DRIVERS.put(player.getUUID(), new Drive(level, seat));
        boolean w = (keys & W) != 0, a = (keys & A) != 0, s = (keys & S) != 0, d = (keys & D) != 0;
        set(level, seat, LEFT, (w || s || d) && !a);
        set(level, seat, RIGHT, (w || s || a) && !d);
        set(level, seat, REVERSE, s && !w);
    }

    static void tick(MinecraftServer server) {
        for (UUID id : new ArrayList<>(DRIVERS.keySet())) {
            ServerPlayer player = server.getPlayerList().getPlayer(id);
            if (player == null || player.getVehicle() == null) stop(id);
        }
    }

    private static void stop(UUID id) {
        Drive drive = DRIVERS.remove(id);
        if (drive == null) return;
        for (String channel : new String[]{LEFT, RIGHT, REVERSE}) set(drive.level, drive.seat, channel, false);
    }

    private static void set(ServerLevel level, BlockPos seat, String channel, boolean on) {
        ShipWireNetworkManager.trySetSignalAt(level, seat, channel, on ? 15 : 0);
    }
}
