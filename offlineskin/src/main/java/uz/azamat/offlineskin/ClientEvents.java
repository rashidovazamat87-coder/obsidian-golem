package uz.azamat.offlineskin;

import com.mojang.authlib.minecraft.MinecraftProfileTexture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiIngameMenu;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.common.network.FMLNetworkEvent;

import java.io.File;
import java.lang.reflect.Field;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/*
 * Private fields of NetworkPlayerInfo are found by type (it has one Map and one String),
 * so the code works with obfuscated and development names.
 */
class ClientEvents {
    private static final int BUTTON = 7777;

    private final Skins skins;
    private final Set<String> changed = new HashSet<>();
    private NetHandlerPlayClient sentTo;
    private int sentVersion;
    private int ticks;

    ClientEvents(File gameDir) {
        skins = new Skins(gameDir);
    }

    @SubscribeEvent
    public void onTick(TickEvent.ClientTickEvent event) {
        Minecraft mc = Minecraft.getMinecraft();
        NetHandlerPlayClient connection = mc.getConnection();
        if (event.phase != TickEvent.Phase.END || connection == null || mc.player == null || ++ticks % 10 != 0) {
            return;
        }
        String me = mc.player.getName();
        if (connection != sentTo || sentVersion != skins.version) {
            sentTo = connection;
            sentVersion = skins.version;
            OfflineSkin.network.sendToServer(new SkinMessage(me, skins.slim, skins.data));
        }
        // Own skin is shown even if the host does not have the mod.
        Sync.CLIENT_SKINS.put(me, new SkinMessage(me, skins.slim, skins.data));
        for (SkinMessage skin : Sync.CLIENT_SKINS.values()) {
            apply(connection.getPlayerInfo(skin.name), skin);
        }
    }

    @SuppressWarnings("unchecked")
    private void apply(NetworkPlayerInfo info, SkinMessage skin) {
        if (info == null) {
            return;
        }
        boolean custom = SkinMessage.isValidSkin(skin.png);
        if (!custom && !changed.contains(skin.name)) {
            return;
        }
        ResourceLocation texture = custom ? skins.texture(skin.png) : null;
        try {
            for (Field field : NetworkPlayerInfo.class.getDeclaredFields()) {
                field.setAccessible(true);
                if (field.getType() == Map.class) {
                    Map<MinecraftProfileTexture.Type, ResourceLocation> map =
                            (Map<MinecraftProfileTexture.Type, ResourceLocation>) field.get(info);
                    if (texture != null) {
                        map.put(MinecraftProfileTexture.Type.SKIN, texture);
                    } else {
                        map.remove(MinecraftProfileTexture.Type.SKIN);
                    }
                } else if (field.getType() == String.class) {
                    field.set(info, texture == null ? null : skin.slim ? "slim" : "default");
                }
            }
            if (texture != null) {
                changed.add(skin.name);
            } else {
                changed.remove(skin.name);
            }
        } catch (IllegalAccessException e) {
            e.printStackTrace();
        }
    }

    @SubscribeEvent
    public void onDisconnect(FMLNetworkEvent.ClientDisconnectionFromServerEvent event) {
        Sync.CLIENT_SKINS.clear();
        sentTo = null;
    }

    @SubscribeEvent
    public void onInitGui(GuiScreenEvent.InitGuiEvent.Post event) {
        if (event.getGui() instanceof GuiMainMenu) {
            int w = event.getGui().width;
            int area = w / 2 - 104;
            int bw = Math.max(40, Math.min(90, area - 8));
            event.getButtonList().add(new GuiButton(BUTTON, w - bw - 4, event.getGui().height - 36, bw, 20, "Skin"));
        } else if (event.getGui() instanceof GuiIngameMenu) {
            event.getButtonList().add(new GuiButton(BUTTON, 4, 4, 60, 20, "Skin"));
        }
    }

    @SubscribeEvent
    public void onClick(GuiScreenEvent.ActionPerformedEvent.Post event) {
        boolean ours = event.getGui() instanceof GuiMainMenu || event.getGui() instanceof GuiIngameMenu;
        if (ours && event.getButton().id == BUTTON) {
            Minecraft.getMinecraft().displayGuiScreen(new GuiSkin(event.getGui(), skins));
        }
    }

    @SubscribeEvent
    public void onDraw(GuiScreenEvent.DrawScreenEvent.Post event) {
        if (!(event.getGui() instanceof GuiMainMenu)) {
            return;
        }
        int w = event.getGui().width;
        int h = event.getGui().height;
        int area = w / 2 - 104;
        if (area < 40) {
            return;
        }
        int cx = w / 2 + 104 + area / 2;
        float pixels = Math.min(h / 4.0F, area / 1.2F);
        skins.draw(cx, (int) (h / 2 - pixels / 2), pixels, 180.0F + (cx - event.getMouseX()) * 0.4F);
    }
}
