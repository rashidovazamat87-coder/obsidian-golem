package uz.azamat.tezquruvchi;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;

import java.util.ArrayList;
import java.util.List;

/** The small car. Local coordinates: x = right, y = up, z = forward. y=0 is the drivetrain, y=1 the floor. */
public final class CarPlan {
    public record Part(BlockPos pos, BlockState state) {}

    public static final int MOTOR_SPEED = 64;

    public final List<Part> floor = new ArrayList<>();
    public final List<Part> parts = new ArrayList<>();
    public BlockPos motor, reverse, leftClutch, rightClutch, seat;

    private final BlockPos origin;
    private final Direction forward, right;

    public CarPlan(BlockPos origin, Direction forward) {
        this.origin = origin;
        this.forward = forward;
        this.right = forward.getClockWise();

        for (int z = -1; z <= 5; z++)
            for (int x = -2; x <= 2; x++)
                floor.add(new Part(at(x, 1, z), block("minecraft:spruce_planks")));

        String along = forward.getAxis().getSerializedName();
        String across = right.getAxis().getSerializedName();
        BlockState gearbox = with(block("create:gearbox"), "axis", "y");

        motor = add(0, 0, 0, with(block("create:creative_motor"), "facing", forward.getSerializedName()));
        reverse = add(0, 0, 1, with(block("create:gearshift"), "axis", along));
        add(0, 0, 2, gearbox);
        leftClutch = add(-1, 0, 2, with(block("create_connected:inverted_clutch"), "axis", across));
        rightClutch = add(1, 0, 2, with(block("create_connected:inverted_clutch"), "axis", across));
        for (int side : new int[]{-1, 1}) {
            add(2 * side, 0, 2, gearbox);
            // The right side mirrors the left, so its shafts are inverted gearshifts to turn the same way
            BlockState line = side < 0 ? with(block("create:shaft"), "axis", along)
                    : with(block("create_connected:inverted_gearshift"), "axis", along);
            add(2 * side, 0, 1, line);
            add(2 * side, 0, 3, line);
            add(2 * side, 0, 0, gearbox);
            add(2 * side, 0, 4, gearbox);
        }
        for (int side : new int[]{-1, 1}) {
            Direction inward = side < 0 ? right : right.getOpposite();
            BlockState wheel = with(block("trackwork:simple_wheel"), "facing", inward.getSerializedName());
            add(3 * side, 0, 0, wheel);
            add(3 * side, 0, 4, wheel);
        }

        BlockState body = block("minecraft:red_wool");
        for (int z = -1; z <= 3; z++) {
            add(-2, 2, z, body);
            add(2, 2, z, body);
        }
        for (int x = -1; x <= 1; x++) add(x, 2, -1, body);
        for (int x = -1; x <= 1; x++) add(x, 2, 4, block("minecraft:glass"));
        add(-2, 2, 5, block("minecraft:sea_lantern"));
        add(2, 2, 5, block("minecraft:sea_lantern"));
        seat = add(0, 2, 2, block("create:red_seat"));
    }

    private BlockPos at(int x, int y, int z) {
        return origin.relative(right, x).relative(forward, z).above(y);
    }

    private BlockPos add(int x, int y, int z, BlockState state) {
        BlockPos pos = at(x, y, z);
        parts.add(new Part(pos, state));
        return pos;
    }

    private static BlockState block(String id) {
        Block block = BuiltInRegistries.BLOCK.getOptional(new ResourceLocation(id))
                .orElseThrow(() -> new IllegalStateException("Blok topilmadi: " + id));
        return block.defaultBlockState();
    }

    private static BlockState with(BlockState state, String name, String value) {
        Property<?> property = state.getBlock().getStateDefinition().getProperty(name);
        if (property == null) throw new IllegalStateException(state.getBlock() + " blokida '" + name + "' yo'q");
        return set(state, property, value);
    }

    private static <T extends Comparable<T>> BlockState set(BlockState state, Property<T> property, String value) {
        return state.setValue(property, property.getValue(value)
                .orElseThrow(() -> new IllegalStateException(state.getBlock() + ": " + value)));
    }
}
