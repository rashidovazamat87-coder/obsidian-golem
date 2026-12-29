package uz.azamat.deepsea;

import net.minecraft.block.material.Material;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.world.World;

public class ItemSubmarine extends Item {
    ItemSubmarine() {
        setRegistryName(DeepSea.ID, "submarine");
        setUnlocalizedName(DeepSea.ID + ".submarine");
        setCreativeTab(DeepSea.TAB);
        setMaxStackSize(1);
    }

    @Override
    public ActionResult<ItemStack> onItemRightClick(World world, EntityPlayer player, EnumHand hand) {
        ItemStack stack = player.getHeldItem(hand);
        RayTraceResult hit = rayTrace(world, player, true);
        if (hit == null || hit.typeOfHit != RayTraceResult.Type.BLOCK) return new ActionResult<>(EnumActionResult.PASS, stack);
        BlockPos pos = hit.getBlockPos();
        if (world.getBlockState(pos).getMaterial() != Material.WATER) {
            if (!world.isRemote) player.sendStatusMessage(new TextComponentString("Kemani suvga qo'ying."), true);
            return new ActionResult<>(EnumActionResult.FAIL, stack);
        }
        if (world.provider.getDimension() == DeepSea.DIM) return new ActionResult<>(EnumActionResult.FAIL, stack);
        if (!world.isRemote) {
            EntitySubmarine sub = new EntitySubmarine(world);
            NBTTagCompound tag = stack.getTagCompound();
            sub.slot = tag != null && tag.hasKey("slot") ? tag.getInteger("slot") : SubData.get(world).newSlot();
            sub.setLocationAndAngles(pos.getX() + 0.5, pos.getY() - 0.5, pos.getZ() + 0.5, player.rotationYaw, 0);
            world.spawnEntity(sub);
            SubData.get(world).record(sub);
            stack.shrink(1);
        }
        return new ActionResult<>(EnumActionResult.SUCCESS, stack);
    }
}
