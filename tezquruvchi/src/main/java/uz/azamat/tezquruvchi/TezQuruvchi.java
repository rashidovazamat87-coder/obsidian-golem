package uz.azamat.tezquruvchi;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.resources.ResourceLocation;

public class TezQuruvchi implements ModInitializer {
    public static final ResourceLocation BUILD = new ResourceLocation("tezquruvchi", "build");
    public static final ResourceLocation KEYS = new ResourceLocation("tezquruvchi", "keys");

    @Override
    public void onInitialize() {
        ServerPlayNetworking.registerGlobalReceiver(BUILD, (server, player, handler, buf, sender) ->
                server.execute(() -> Builder.start(player)));
        ServerPlayNetworking.registerGlobalReceiver(KEYS, (server, player, handler, buf, sender) -> {
            int keys = buf.readByte();
            server.execute(() -> Driving.keys(player, keys));
        });
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            Builder.tick();
            Driving.tick(server);
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            Builder.clear();
            Driving.clear();
        });
    }
}
