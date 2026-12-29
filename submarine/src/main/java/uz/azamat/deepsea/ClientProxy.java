package uz.azamat.deepsea;

import net.minecraft.block.Block;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.item.Item;
import net.minecraftforge.client.event.ModelRegistryEvent;
import net.minecraftforge.client.model.ModelLoader;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.client.registry.RenderingRegistry;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

public class ClientProxy extends CommonProxy {
    @Override
    public void preInit() {
        RenderingRegistry.registerEntityRenderingHandler(EntitySubmarine.class, RenderSubmarine::new);
        MinecraftForge.EVENT_BUS.register(this);
        MinecraftForge.EVENT_BUS.register(new ClientEvents());
    }

    @Override
    void enterAnimation() { ClientEvents.enterAt = System.currentTimeMillis(); }

    @SubscribeEvent
    public void models(ModelRegistryEvent e) {
        model(DeepSea.SUB_ITEM);
        for (Block b : DeepSea.BLOCKS) model(Item.getItemFromBlock(b));
    }

    private static void model(Item i) {
        ModelLoader.setCustomModelResourceLocation(i, 0, new ModelResourceLocation(i.getRegistryName(), "inventory"));
    }
}
