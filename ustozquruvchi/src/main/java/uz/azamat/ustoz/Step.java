package uz.azamat.ustoz;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/** One block of the design, in the schematic's own coordinates. materials = copycat skins, one per part. */
public record Step(BlockPos pos, BlockState state, List<String> materials) {
    public Step(BlockPos pos, BlockState state) {
        this(pos, state, List.of());
    }
}
