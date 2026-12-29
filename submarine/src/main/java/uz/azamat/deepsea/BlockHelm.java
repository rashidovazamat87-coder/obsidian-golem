package uz.azamat.deepsea;

import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** A steering wheel. The left one steers, the right one works the depth. */
public class BlockHelm extends BlockPart {
    BlockHelm() { super("helm", 7); }

    @Override
    public boolean isOpaqueCube(IBlockState s) { return false; }

    @Override
    public boolean isFullCube(IBlockState s) { return false; }

    @Override
    public BlockRenderLayer getBlockLayer() { return BlockRenderLayer.CUTOUT; }

    @Override
    public boolean onBlockActivated(World world, BlockPos pos, IBlockState state, EntityPlayer player, EnumHand hand,
                                    EnumFacing side, float x, float y, float z) {
        if (world.provider.getDimension() != DeepSea.DIM) return false;
        if (!world.isRemote) {
            int local = Math.floorMod(pos.getX(), Interior.SPACING);
            Server.takeHelm((EntityPlayerMP) player, local < 4 ? 0 : 1);
        }
        return true;
    }
}
