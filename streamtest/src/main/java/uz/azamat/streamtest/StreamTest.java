package uz.azamat.streamtest;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.SidedProxy;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.event.FMLServerStartingEvent;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import net.minecraftforge.fml.relauncher.Side;

@Mod(modid = "streamtest", name = "RealPhone Stream Test", version = "0.1", acceptedMinecraftVersions = "[1.12.2]")
public class StreamTest {
    public static final int W = 240, H = 136, CHUNK = 30000, MAX_PARTS = 4;
    public static SimpleNetworkWrapper NET;

    @SidedProxy(clientSide = "uz.azamat.streamtest.ClientProxy", serverSide = "uz.azamat.streamtest.CommonProxy")
    public static CommonProxy proxy;

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent e) {
        NET = NetworkRegistry.INSTANCE.newSimpleChannel("streamtest");
        NET.registerMessage(FrameMessage.ToServer.class, FrameMessage.class, 0, Side.SERVER);
        NET.registerMessage(FrameMessage.ToClient.class, FrameMessage.class, 0, Side.CLIENT);
        NET.registerMessage(StateMessage.Handler.class, StateMessage.class, 2, Side.CLIENT);
        MinecraftForge.EVENT_BUS.register(new ServerStreams());
        proxy.init();
    }

    @Mod.EventHandler
    public void serverStart(FMLServerStartingEvent e) {
        ServerStreams.clear();
        e.registerServerCommand(new StreamCommand());
    }
}
