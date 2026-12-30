package edn.stratodonut.drivebywire;

import com.mojang.logging.LogUtils;
import edn.stratodonut.drivebywire.wire.ShipWireNetworkManager;
import kotlin.Unit;
import org.valkyrienskies.mod.common.ValkyrienSkiesMod;
import com.simibubi.create.foundation.data.CreateRegistrate;
import com.simibubi.create.foundation.item.ItemDescription;
import net.createmod.catnip.lang.FontHelper;
import net.fabricmc.api.ModInitializer;
import net.minecraft.resources.ResourceLocation;
import org.slf4j.Logger;

public class DriveByWireMod implements ModInitializer {
    private static final Logger LOGGER = LogUtils.getLogger();

    public static final String MOD_ID = "drivebywire";
    public static final CreateRegistrate REGISTRATE = CreateRegistrate.create(MOD_ID);

    static {
        REGISTRATE.setTooltipModifierFactory(item ->
                new ItemDescription.Modifier(item, FontHelper.Palette.STANDARD_CREATE));
    }

    @Override
    public void onInitialize() {
        // VS2 2.4 only saves attachments that were registered
        ValkyrienSkiesMod.getVsCore().registerAttachment(ShipWireNetworkManager.class, builder -> {
            builder.useLegacySerializer();
            return Unit.INSTANCE;
        });
        WireCreativeTabs.register();
        WireBlocks.register();
        WireBlockEntities.register();
        WireItems.register();
        WirePackets.registerPackets();
        WireSounds.register();
        ServerEvents.register();

        REGISTRATE.register();
    }

    public static void warn(String format, Object arg) {
        LOGGER.warn(format, arg);
    }

    public static void warn(String format, Object... args) {
        LOGGER.warn(format, args);
    }

    public static ResourceLocation getResource(String path) {
        return new ResourceLocation(MOD_ID, path);
    }
}
