package uz.azamat.deepsea;

import net.minecraft.block.Block;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.IRecipe;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.DimensionType;
import net.minecraftforge.common.DimensionManager;
import net.minecraftforge.common.ForgeChunkManager;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.SidedProxy;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import net.minecraftforge.fml.common.registry.EntityRegistry;
import net.minecraftforge.fml.relauncher.Side;

@Mod(modid = DeepSea.ID, name = "DeepSea", version = "1.0", acceptedMinecraftVersions = "[1.12.2]")
@Mod.EventBusSubscriber(modid = DeepSea.ID)
public class DeepSea {
    public static final String ID = "deepsea";
    static final int DIM = 7423;
    static DimensionType DIM_TYPE;
    static SimpleNetworkWrapper NET;

    @Mod.Instance(ID)
    static DeepSea instance;

    @SidedProxy(clientSide = "uz.azamat.deepsea.ClientProxy", serverSide = "uz.azamat.deepsea.CommonProxy")
    public static CommonProxy proxy;

    static final CreativeTabs TAB = new CreativeTabs(ID) {
        @Override
        public ItemStack getTabIconItem() { return new ItemStack(SUB_ITEM); }
    };

    static final Item SUB_ITEM = new ItemSubmarine();
    static final Block HULL = new BlockPart("hull", 0);
    static final Block DECK = new BlockPart("deck", 0);
    static final Block PORTHOLE = new BlockPart("porthole", 8);
    static final Block PIPE = new BlockPart("pipe", 0);
    static final Block GEAR = new BlockPart("gear", 4);
    static final Block GAUGE = new BlockPart("gauge", 7);
    static final Block HATCH = new BlockPart("hatch", 6);
    static final Block HELM = new BlockHelm();
    static final Block[] BLOCKS = {HULL, DECK, PORTHOLE, PIPE, GEAR, GAUGE, HATCH, HELM};

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent e) {
        NET = NetworkRegistry.INSTANCE.newSimpleChannel(ID);
        NET.registerMessage(Net.ControlHandler.class, Net.Control.class, 0, Side.SERVER);
        NET.registerMessage(Net.AnimHandler.class, Net.Anim.class, 1, Side.CLIENT);
        EntityRegistry.registerModEntity(new ResourceLocation(ID, "submarine"), EntitySubmarine.class,
                "deepsea.submarine", 1, this, 128, 1, true);
        MinecraftForge.EVENT_BUS.register(new Server());
        proxy.preInit();
    }

    @Mod.EventHandler
    public void init(FMLInitializationEvent e) {
        DIM_TYPE = DimensionType.register("deepsea_inside", "_deepsea", DIM, InteriorProvider.class, false);
        DimensionManager.registerDimension(DIM, DIM_TYPE);
        ForgeChunkManager.setForcedChunkLoadingCallback(this, (tickets, world) -> {
            for (ForgeChunkManager.Ticket t : tickets) ForgeChunkManager.releaseTicket(t);
        });
    }

    @SubscribeEvent
    public static void blocks(RegistryEvent.Register<Block> e) {
        e.getRegistry().registerAll(BLOCKS);
    }

    @SubscribeEvent
    public static void items(RegistryEvent.Register<Item> e) {
        e.getRegistry().register(SUB_ITEM);
        for (Block b : BLOCKS) e.getRegistry().register(new net.minecraft.item.ItemBlock(b).setRegistryName(b.getRegistryName()));
    }
}
