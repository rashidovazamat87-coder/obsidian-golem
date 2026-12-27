package uz.azamat.obsidiangolem;

import net.minecraft.util.ResourceLocation;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.registry.EntityEntry;
import net.minecraftforge.fml.common.registry.EntityEntryBuilder;

@Mod(modid = ObsidianGolemMod.MODID, name = "Obsidian Golem", version = "1.0", acceptedMinecraftVersions = "[1.12.2]")
@Mod.EventBusSubscriber(modid = ObsidianGolemMod.MODID)
public class ObsidianGolemMod {
    public static final String MODID = "obsidiangolem";

    @SubscribeEvent
    public static void registerEntities(RegistryEvent.Register<EntityEntry> event) {
        event.getRegistry().register(EntityEntryBuilder.create()
                .entity(EntityObsidianGolem.class)
                .id(new ResourceLocation(MODID, "obsidian_golem"), 1)
                .name("obsidian_golem")
                .tracker(80, 3, true)
                .egg(0x15101F, 0x8A2BE2)
                .build());
    }
}
