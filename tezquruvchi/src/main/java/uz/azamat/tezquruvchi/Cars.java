package uz.azamat.tezquruvchi;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.Map;

/** Remembers which ships are our cars and where their seat is. */
public final class Cars extends SavedData {
    private final Map<Long, Long> seats = new HashMap<>();

    static Cars get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(Cars::load, Cars::new, "tezquruvchi_cars");
    }

    private static Cars load(CompoundTag tag) {
        Cars cars = new Cars();
        for (String key : tag.getAllKeys()) cars.seats.put(Long.parseLong(key), tag.getLong(key));
        return cars;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        seats.forEach((ship, seat) -> tag.putLong(Long.toString(ship), seat));
        return tag;
    }

    void add(long ship, BlockPos seat) {
        seats.put(ship, seat.asLong());
        setDirty();
    }

    BlockPos seat(long ship) {
        Long seat = seats.get(ship);
        return seat == null ? null : BlockPos.of(seat);
    }
}
