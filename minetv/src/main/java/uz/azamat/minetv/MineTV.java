package uz.azamat.minetv;

import net.minecraft.block.Block;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraftforge.client.event.ModelRegistryEvent;
import net.minecraftforge.client.model.ModelLoader;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.registry.GameRegistry;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

@Mod(modid = MineTV.MODID, name = "MineTV Test", version = "0.1", acceptedMinecraftVersions = "[1.12.2]")
@Mod.EventBusSubscriber(modid = MineTV.MODID)
public class MineTV {
    public static final String MODID = "minetv";
    static Block tv;

    @SubscribeEvent
    public static void blocks(RegistryEvent.Register<Block> event) {
        tv = new BlockTV().setRegistryName(MODID, "tv").setUnlocalizedName("minetv_tv");
        event.getRegistry().register(tv);
        GameRegistry.registerTileEntity(TileTV.class, MODID + ":tv");
    }

    @SubscribeEvent
    public static void items(RegistryEvent.Register<Item> event) {
        event.getRegistry().register(new ItemBlock(tv).setRegistryName(tv.getRegistryName()));
    }

    @SubscribeEvent
    @SideOnly(Side.CLIENT)
    public static void models(ModelRegistryEvent event) {
        ModelLoader.setCustomModelResourceLocation(Item.getItemFromBlock(tv), 0,
                new ModelResourceLocation(tv.getRegistryName(), "inventory"));
        ClientRegistry.bindTileEntitySpecialRenderer(TileTV.class, new RenderTV());
    }
}
