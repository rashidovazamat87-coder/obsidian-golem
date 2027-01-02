package uz.azamat.ustoz;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.lwjgl.glfw.GLFW;

@Mod(value = "ustozquruvchi", dist = Dist.CLIENT)
public class Ustoz {
    private static final KeyMapping PICK = new KeyMapping("Ustoz Quruvchi: loyihalar",
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_B, "Ustoz Quruvchi");
    private static final KeyMapping PLACE = new KeyMapping("Ustoz Quruvchi: joylashtirish",
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_J, "Ustoz Quruvchi");
    private boolean loaded;

    public Ustoz(IEventBus modBus) {
        modBus.addListener((RegisterKeyMappingsEvent event) -> {
            event.register(PICK);
            event.register(PLACE);
        });
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post event) -> tick(Minecraft.getInstance()));
        NeoForge.EVENT_BUS.addListener((RenderLevelStageEvent event) -> Ghost.render(event));
        NeoForge.EVENT_BUS.addListener((RenderGuiEvent.Post event) -> hud(event.getGuiGraphics()));
    }

    private void tick(Minecraft client) {
        if (client.player == null) return;
        if (!loaded) {
            loaded = true;
            Build.load();
        }
        while (PICK.consumeClick()) client.setScreen(new Screens.Pick());
        while (PLACE.consumeClick()) {
            if (Build.project == null) client.setScreen(new Screens.Pick());
            else client.setScreen(new Screens.Place(Screens.looking(client)));
        }
        // Before it is locked the design follows the crosshair
        if (!Build.locked && Build.project != null && client.screen == null) {
            BlockPos looked = Screens.looking(client);
            if (looked != null) Build.anchor = looked;
        }
        Build.tick(client);
    }

    private static void hud(GuiGraphics g) {
        Minecraft client = Minecraft.getInstance();
        Step s = Build.current();
        if (s == null || client.level == null || client.screen != null || client.options.hideGui
                || client.getDebugOverlay().showDebugScreen()) return;
        if (!Build.locked) {
            g.drawString(client.font, "Joyni tanlang, keyin J bosib qotiring", 4, 4, 0xFFFF55);
            return;
        }
        int width = Math.min(200, client.getWindow().getGuiScaledWidth() / 2);
        if (Build.step == Build.project.steps().size() - 1 && Build.done(client, s)) {
            lines(g, client, "Tayyor! Oxirgi blok qo'yildi.", width, 4, 0x55FF55);
            return;
        }
        BlockState want = Build.wanted(s);
        BlockPos pos = Build.pos(s);
        g.drawString(client.font, "Qadam " + (Build.step + 1) + "/" + Build.project.steps().size(), 4, 4, 0xAAAAAA);
        int y = lines(g, client, want.getBlock().getName().getString(), width, 15, 0xFFFF55);
        y = lines(g, client, "Joyi: " + pos.getX() + " " + pos.getY() + " " + pos.getZ(), width, y, 0xFFFFFF);
        String parts = parts(want);
        if (!parts.isEmpty()) y = lines(g, client, parts, width, y, 0x55FFFF);
        for (String material : s.materials().stream().distinct().toList())
            y = lines(g, client, "Material: " + name(material), width, y, 0x55FF55);
        String turn = turn(want);
        if (!turn.isEmpty()) y = lines(g, client, turn, width, y, 0xFFFFFF);
        BlockState actual = client.level.getBlockState(pos);
        if (!actual.isAir() && !Build.matches(s, actual))
            lines(g, client, actual.is(want.getBlock())
                    ? "Hali to'g'ri emas: qatlam soni yoki yo'nalishni tekshiring"
                    : "XATO: boshqa blok qo'yilgan", width, y, 0xFF5555);
    }

    /** How many layers or small cubes this block needs. */
    private static String parts(BlockState state) {
        StringBuilder out = new StringBuilder();
        int cubes = 0;
        for (Property<?> property : state.getProperties()) {
            String name = property.getName();
            String value = state.getValue(property).toString();
            if (name.equals("layers")) out.append("Qatlam: ").append(value);
            else if (name.equals("positive_layers")) out.append("Musbat tomon qatlami: ").append(value).append("  ");
            else if (name.equals("negative_layers")) out.append("Manfiy tomon qatlami: ").append(value).append("  ");
            else if ((name.startsWith("top_") || name.startsWith("bottom_")) && value.equals("true")) cubes++;
        }
        if (cubes > 0) out.append("Kichik kubiklar: ").append(cubes);
        return out.toString().trim();
    }

    static String name(String id) {
        ResourceLocation key = ResourceLocation.tryParse(id);
        if (key != null && BuiltInRegistries.BLOCK.containsKey(key))
            return BuiltInRegistries.BLOCK.get(key).getName().getString();
        return id + " (mod yo'q)";
    }

    private static String turn(BlockState state) {
        StringBuilder out = new StringBuilder();
        for (Property<?> property : state.getProperties()) {
            String name = property.getName();
            if (name.equals("facing") || name.equals("axis") || name.equals("half") || name.equals("face")
                    || name.equals("type") || name.equals("side") || name.equals("open"))
                out.append(name).append(": ").append(state.getValue(property).toString().toLowerCase()).append("  ");
        }
        return out.toString().trim();
    }

    private static int lines(GuiGraphics g, Minecraft client, String text, int width, int y, int color) {
        for (FormattedCharSequence line : client.font.split(Component.literal(text), width)) {
            g.drawString(client.font, line, 4, y, color);
            y += 10;
        }
        return y;
    }
}
