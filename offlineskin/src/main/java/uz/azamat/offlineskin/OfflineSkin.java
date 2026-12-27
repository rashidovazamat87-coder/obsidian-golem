package uz.azamat.offlineskin;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.event.FMLServerStoppedEvent;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import net.minecraftforge.fml.relauncher.Side;

@Mod(modid = "offlineskin", name = "OfflineSkin", version = "1.0",
        acceptedMinecraftVersions = "[1.12.2]", acceptableRemoteVersions = "*")
public class OfflineSkin {
    static SimpleNetworkWrapper network;

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        network = NetworkRegistry.INSTANCE.newSimpleChannel("offlineskin");
        network.registerMessage(Sync.ServerHandler.class, SkinMessage.class, 0, Side.SERVER);
        network.registerMessage(Sync.ClientHandler.class, SkinMessage.class, 1, Side.CLIENT);
        MinecraftForge.EVENT_BUS.register(new Sync());
        if (event.getSide() == Side.CLIENT) {
            MinecraftForge.EVENT_BUS.register(new ClientEvents(event.getModConfigurationDirectory().getParentFile()));
        }
    }

    @Mod.EventHandler
    public void serverStopped(FMLServerStoppedEvent event) {
        Sync.SERVER_SKINS.clear();
    }
}
