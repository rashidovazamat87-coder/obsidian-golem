package uz.azamat.deepsea;

import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** The unbreakable blocks the rooms are built from. */
public class BlockPart extends Block {
    BlockPart(String name, int light) {
        super(Material.IRON);
        setRegistryName(DeepSea.ID, name);
        setUnlocalizedName(DeepSea.ID + "." + name);
        setCreativeTab(DeepSea.TAB);
        setSoundType(SoundType.METAL);
        setBlockUnbreakable();
        setResistance(6000000F);
        setLightLevel(light / 15F);
    }

    @Override
    public boolean onBlockActivated(World world, BlockPos pos, IBlockState state, EntityPlayer player, EnumHand hand,
                                    EnumFacing side, float x, float y, float z) {
        if (this != DeepSea.HATCH || world.provider.getDimension() != DeepSea.DIM) return false;
        if (!world.isRemote) Server.leave((EntityPlayerMP) player);
        return true;
    }
}
