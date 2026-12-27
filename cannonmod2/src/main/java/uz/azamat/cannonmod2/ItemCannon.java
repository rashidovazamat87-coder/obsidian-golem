package uz.azamat.cannonmod2;

import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

public class ItemCannon extends Item {
    private final int size;

    ItemCannon(int size) {
        this.size = size;
        setMaxStackSize(1);
        setCreativeTab(CreativeTabs.COMBAT);
    }

    @Override
    public EnumActionResult onItemUse(EntityPlayer player, World world, BlockPos pos, EnumHand hand,
                                      EnumFacing facing, float hitX, float hitY, float hitZ) {
        if (!world.isRemote) {
            BlockPos at = pos.offset(facing);
            EntityCannon cannon = new EntityCannon(world);
            cannon.setCannonSize(size);
            cannon.setLocationAndAngles(at.getX() + 0.5D, at.getY(), at.getZ() + 0.5D, player.rotationYaw, 0.0F);
            world.spawnEntity(cannon);
            if (!player.capabilities.isCreativeMode) {
                player.getHeldItem(hand).shrink(1);
            }
        }
        return EnumActionResult.SUCCESS;
    }
}
