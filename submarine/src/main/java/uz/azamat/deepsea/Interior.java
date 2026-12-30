package uz.azamat.deepsea;

import net.minecraft.block.BlockChest;
import net.minecraft.block.BlockFurnace;
import net.minecraft.block.BlockLadder;
import net.minecraft.block.BlockStairs;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * The three rooms, 7 wide and 4 high: cargo (z 1-6), deck to walk on (z 8-17), control room (z 19-25).
 * The floor is at y 64.
 */
final class Interior {
    static final int SPACING = 128;
    private static final int LENGTH = 26;

    static void build(World w, int slot) {
        int x0 = slot * SPACING;
        for (int x = 0; x <= 8; x++) {
            for (int z = 0; z <= LENGTH; z++) {
                for (int y = 64; y <= 69; y++) {
                    boolean side = x == 0 || x == 8, end = z == 0 || z == LENGTH, wall = z == 7 || z == 18;
                    boolean door = wall && x >= 3 && x <= 5 && y >= 65 && y <= 67;
                    IBlockState s = Blocks.AIR.getDefaultState();
                    if (y == 64) s = (x == 4 && z % 4 == 2 ? Blocks.SEA_LANTERN : DeepSea.DECK).getDefaultState();
                    else if (y == 69) s = (x == 4 && z % 3 == 1 ? Blocks.SEA_LANTERN : DeepSea.HULL).getDefaultState();
                    else if (side || end || wall && !door) s = DeepSea.HULL.getDefaultState();
                    // portholes in the walls of the deck and the control room
                    if (side && z > 7 && (y == 66 || y == 67) && (z % 4 == 2 || z % 4 == 3) && z != 18) s = DeepSea.PORTHOLE.getDefaultState();
                    if (z == LENGTH && x >= 1 && x <= 7 && (y == 66 || y == 67)) s = DeepSea.PORTHOLE.getDefaultState();
                    // pipes under the ceiling, gears and gauges around the doors
                    if (y == 68 && (x == 1 || x == 7) && !end && !wall) s = DeepSea.PIPE.getDefaultState();
                    if (wall && (x == 1 || x == 7) && y == 66) s = DeepSea.GEAR.getDefaultState();
                    if (wall && (x == 2 || x == 6) && y == 67) s = DeepSea.GAUGE.getDefaultState();
                    w.setBlockState(new BlockPos(x0 + x, y, z), s, 2);
                }
            }
        }
        // cargo: four double chests
        for (int z = 2; z <= 5; z++) {
            boolean trapped = z >= 4;
            net.minecraft.block.Block chest = trapped ? Blocks.TRAPPED_CHEST : Blocks.CHEST;
            put(w, x0 + 1, 65, z, chest.getDefaultState().withProperty(BlockChest.FACING, EnumFacing.EAST));
            put(w, x0 + 7, 65, z, chest.getDefaultState().withProperty(BlockChest.FACING, EnumFacing.WEST));
        }
        put(w, x0 + 2, 65, 1, Blocks.CRAFTING_TABLE.getDefaultState());
        put(w, x0 + 6, 65, 1, Blocks.FURNACE.getDefaultState().withProperty(BlockFurnace.FACING, EnumFacing.SOUTH));
        // deck: ladder to the hatch, seats, a table and carpet
        BlockPos hatch = new BlockPos(x0 + 1, 69, 12);
        for (int y = 65; y <= 68; y++) {
            put(w, x0 + 1, y, 12, Blocks.LADDER.getDefaultState().withProperty(BlockLadder.FACING, EnumFacing.EAST));
        }
        w.setBlockState(hatch, DeepSea.HATCH.getDefaultState(), 2);
        IBlockState seat = Blocks.SPRUCE_STAIRS.getDefaultState();
        put(w, x0 + 7, 65, 11, seat.withProperty(BlockStairs.FACING, EnumFacing.NORTH));
        put(w, x0 + 7, 65, 13, seat.withProperty(BlockStairs.FACING, EnumFacing.SOUTH));
        put(w, x0 + 7, 65, 12, Blocks.OAK_FENCE.getDefaultState());
        put(w, x0 + 7, 66, 12, Blocks.WOODEN_PRESSURE_PLATE.getDefaultState());
        for (int z = 9; z <= 16; z++) put(w, x0 + 4, 65, z, Blocks.CARPET.getStateFromMeta(11));
        // control room: two helms, instruments
        put(w, x0 + 2, 65, 24, DeepSea.HELM.getDefaultState());
        put(w, x0 + 6, 65, 24, DeepSea.HELM.getDefaultState());
        for (int x = 1; x <= 7; x++) if (x != 2 && x != 6) put(w, x0 + x, 65, 25, DeepSea.GAUGE.getDefaultState());
    }

    private static void put(World w, int x, int y, int z, IBlockState s) { w.setBlockState(new BlockPos(x, y, z), s, 2); }
}
