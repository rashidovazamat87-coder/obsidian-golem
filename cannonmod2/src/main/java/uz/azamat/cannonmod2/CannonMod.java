package uz.azamat.cannonmod2;

import net.minecraft.item.Item;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundEvent;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.registry.EntityEntry;
import net.minecraftforge.fml.common.registry.EntityEntryBuilder;

@Mod(modid = CannonMod.MODID, name = "CannonMod", version = "3.0.3", acceptedMinecraftVersions = "[1.12.2]")
@Mod.EventBusSubscriber(modid = CannonMod.MODID)
public class CannonMod {
    public static final String MODID = "cannonmod2";
    static final String[] SIZES = {"field", "big", "huge"};
    static final Item[] CANNONS = new Item[4];
    static final Item[] SHELLS = new Item[4];

    static SimpleNetworkWrapper network;
    static Item lighter;
    static final SoundEvent LOAD = sound("load");
    static final SoundEvent IMPACT = sound("impact");

    private static SoundEvent sound(String name) {
        ResourceLocation id = new ResourceLocation(MODID, name);
        return new SoundEvent(id).setRegistryName(id);
    }

    @SubscribeEvent
    public static void sounds(RegistryEvent.Register<SoundEvent> event) {
        event.getRegistry().registerAll(LOAD, IMPACT);
    }

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        network = NetworkRegistry.INSTANCE.newSimpleChannel(MODID);
        network.registerMessage(AimMessage.Handler.class, AimMessage.class, 0, Side.SERVER);
    }

    @SubscribeEvent
    public static void items(RegistryEvent.Register<Item> event) {
        for (int i = 0; i < 4; i++) {
            String cannon = i == 3 ? "catapult" : SIZES[i] + "_cannon";
            String shot = i == 3 ? "stone_shot" : SIZES[i] + "_shell";
            CANNONS[i] = new ItemCannon(i).setRegistryName(MODID, cannon)
                    .setUnlocalizedName(cannon);
            SHELLS[i] = new Item().setRegistryName(MODID, shot)
                    .setUnlocalizedName(shot)
                    .setCreativeTab(net.minecraft.creativetab.CreativeTabs.COMBAT);
            event.getRegistry().registerAll(CANNONS[i], SHELLS[i]);
        }
        lighter = new Item().setRegistryName(MODID, "cannon_lighter").setUnlocalizedName("cannon_lighter")
                .setMaxStackSize(1).setCreativeTab(net.minecraft.creativetab.CreativeTabs.COMBAT);
        event.getRegistry().register(lighter);
    }

    @SubscribeEvent
    public static void entities(RegistryEvent.Register<EntityEntry> event) {
        event.getRegistry().register(EntityEntryBuilder.create().entity(EntityCannon.class)
                .id(new ResourceLocation(MODID, "cannon"), 1).name("cannon").tracker(96, 2, true).build());
        event.getRegistry().register(EntityEntryBuilder.create().entity(EntityShell.class)
                .id(new ResourceLocation(MODID, "shell"), 2).name("cannon_shell").tracker(160, 1, true).build());
    }
}
