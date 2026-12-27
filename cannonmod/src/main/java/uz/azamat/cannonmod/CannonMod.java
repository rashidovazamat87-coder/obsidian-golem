package uz.azamat.cannonmod;

import net.minecraft.item.Item;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.registry.EntityEntry;
import net.minecraftforge.fml.common.registry.EntityEntryBuilder;

@Mod(modid = CannonMod.MODID, name = "Cannon Mod", version = "1.0", acceptedMinecraftVersions = "[1.12.2]")
@Mod.EventBusSubscriber(modid = CannonMod.MODID)
public class CannonMod {
    public static final String MODID = "cannonmod";
    static final String[] SIZES = {"small", "big", "huge"};
    static final Item[] CANNONS = new Item[3];
    static final Item[] SHELLS = new Item[3];

    @SubscribeEvent
    public static void items(RegistryEvent.Register<Item> event) {
        for (int i = 0; i < 3; i++) {
            CANNONS[i] = new ItemCannon(i).setRegistryName(MODID, SIZES[i] + "_cannon")
                    .setUnlocalizedName(SIZES[i] + "_cannon");
            SHELLS[i] = new Item().setRegistryName(MODID, SIZES[i] + "_shell")
                    .setUnlocalizedName(SIZES[i] + "_shell")
                    .setCreativeTab(net.minecraft.creativetab.CreativeTabs.COMBAT);
            event.getRegistry().registerAll(CANNONS[i], SHELLS[i]);
        }
    }

    @SubscribeEvent
    public static void entities(RegistryEvent.Register<EntityEntry> event) {
        event.getRegistry().register(EntityEntryBuilder.create().entity(EntityCannon.class)
                .id(new ResourceLocation(MODID, "cannon"), 1).name("cannon").tracker(96, 2, true).build());
        event.getRegistry().register(EntityEntryBuilder.create().entity(EntityShell.class)
                .id(new ResourceLocation(MODID, "shell"), 2).name("cannon_shell").tracker(160, 1, true).build());
    }
}
