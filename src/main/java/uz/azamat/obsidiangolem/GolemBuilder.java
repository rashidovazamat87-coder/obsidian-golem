package uz.azamat.obsidiangolem;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.event.world.BlockEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

@Mod.EventBusSubscriber(modid = ObsidianGolemMod.MODID)
public class GolemBuilder {

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onPlace(BlockEvent.EntityPlaceEvent event) {
        World world = event.getWorld();
        Block placed = event.getPlacedBlock().getBlock();
        if (world.isRemote || (placed != Blocks.PUMPKIN && placed != Blocks.LIT_PUMPKIN)) {
            return;
        }

        BlockPos head = event.getPos();
        BlockPos body = head.down();
        BlockPos legs = head.down(2);

        for (EnumFacing side : new EnumFacing[] {EnumFacing.EAST, EnumFacing.SOUTH}) {
            BlockPos arm1 = body.offset(side);
            BlockPos arm2 = body.offset(side.getOpposite());
            if (isObsidian(world, body) && isObsidian(world, legs)
                    && isObsidian(world, arm1) && isObsidian(world, arm2)) {
                for (BlockPos pos : new BlockPos[] {head, body, legs, arm1, arm2}) {
                    world.setBlockToAir(pos);
                }
                EntityObsidianGolem golem = new EntityObsidianGolem(world);
                golem.setPlayerCreated(true);
                golem.setLocationAndAngles(legs.getX() + 0.5D, legs.getY() + 0.05D, legs.getZ() + 0.5D, 0.0F, 0.0F);
                world.spawnEntity(golem);
                return;
            }
        }
    }

    private static boolean isObsidian(World world, BlockPos pos) {
        return world.getBlockState(pos).getBlock() == Blocks.OBSIDIAN;
    }
}
