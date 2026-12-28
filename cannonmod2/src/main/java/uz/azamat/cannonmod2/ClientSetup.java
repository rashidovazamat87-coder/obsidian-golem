package uz.azamat.cannonmod2;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.entity.Entity;
import net.minecraft.item.Item;
import net.minecraftforge.client.event.EntityViewRenderEvent;
import net.minecraftforge.client.event.ModelRegistryEvent;
import net.minecraftforge.client.model.ModelLoader;
import net.minecraftforge.fml.client.registry.RenderingRegistry;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;

@Mod.EventBusSubscriber(value = Side.CLIENT, modid = CannonMod.MODID)
public class ClientSetup {

    @SubscribeEvent
    public static void models(ModelRegistryEvent event) {
        for (int i = 0; i < 4; i++) {
            model(CannonMod.CANNONS[i]);
            model(CannonMod.SHELLS[i]);
        }
        model(CannonMod.lighter);
        model(CannonMod.fireShot);
        net.minecraftforge.fml.client.registry.ClientRegistry.registerKeyBinding(AimClient.LOCK);
        net.minecraftforge.fml.client.registry.ClientRegistry.registerKeyBinding(AimClient.MODE);
        RenderingRegistry.registerEntityRenderingHandler(EntityCannon.class, RenderCannon::new);
        RenderingRegistry.registerEntityRenderingHandler(EntityShell.class, RenderShell::new);
    }

    private static void model(Item item) {
        ModelLoader.setCustomModelResourceLocation(item, 0,
                new ModelResourceLocation(item.getRegistryName(), "inventory"));
    }

    /** Screen shake for players standing near a firing cannon. */
    @SubscribeEvent
    public static void shake(EntityViewRenderEvent.CameraSetup event) {
        Entity viewer = Minecraft.getMinecraft().getRenderViewEntity();
        if (viewer == null) {
            return;
        }
        float power = 0.0F;
        for (EntityCannon cannon : viewer.world.getEntitiesWithinAABB(EntityCannon.class,
                viewer.getEntityBoundingBox().grow(16.0D))) {
            int t = EntityCannon.RECOIL_TICKS - cannon.recoil;
            if (cannon.recoil > 0 && t < 12) {
                float near = Math.max(0.0F, 1.0F - viewer.getDistance(cannon) / 16.0F);
                power = Math.max(power, (cannon.getCannonSize() % 3 + 1) * 1.5F * near * (1.0F - t / 12.0F));
            }
        }
        if (power > 0.0F) {
            float time = viewer.ticksExisted + (float) event.getRenderPartialTicks();
            event.setPitch(event.getPitch() + (float) Math.sin(time * 2.7F) * power);
            event.setRoll(event.getRoll() + (float) Math.sin(time * 2.1F) * power * 0.7F);
        }
    }
}
