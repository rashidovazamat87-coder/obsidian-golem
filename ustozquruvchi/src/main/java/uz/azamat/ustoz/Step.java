package uz.azamat.ustoz;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/** One block of the design, in the schematic's own coordinates. */
public record Step(BlockPos pos, BlockState state) {}
