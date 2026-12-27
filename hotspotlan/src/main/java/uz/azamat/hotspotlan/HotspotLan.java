package uz.azamat.hotspotlan;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;

@Mod(modid = "hotspotlan", name = "HotspotLAN", version = "1.0", clientSideOnly = true,
        acceptedMinecraftVersions = "[1.12.2]", acceptableRemoteVersions = "*")
public class HotspotLan {
    static final int DISCOVERY_PORT = 44545;
    static final String HEADER = "HOTSPOTLAN1";

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        Discovery discovery = new Discovery();
        discovery.start();
        MinecraftForge.EVENT_BUS.register(new ClientHandler(discovery));
    }
}
