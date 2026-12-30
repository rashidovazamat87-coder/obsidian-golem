package edn.stratodonut.drivebywire.client;

import edn.stratodonut.drivebywire.WirePackets;
import net.fabricmc.api.ClientModInitializer;

public class DriveByWireClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ClientWireNetworkHandler.register();
        WirePackets.registerClientPackets();
    }
}
