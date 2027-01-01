package uz.azamat.ustoz;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

import java.util.LinkedHashMap;
import java.util.Map;

public final class Screens {
    /** The block the player would put a block into. */
    static BlockPos looking(Minecraft client) {
        if (client.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK)
            return hit.getBlockPos().relative(hit.getDirection());
        return null;
    }

    private static Button button(int x, int y, int w, String text, Runnable action) {
        return Button.builder(Component.literal(text), b -> action.run()).bounds(x, y, w, 20).build();
    }

    static final class Pick extends Screen {
        Pick() {
            super(Component.literal("Loyiha tanlang"));
        }

        @Override
        protected void init() {
            int y = height / 2 - 30;
            for (Projects.Project project : Projects.ALL) {
                addRenderableWidget(button(width / 2 - 110, y, 220, project.title(), () -> {
                    Build.project = project;
                    Build.step = 0;
                    Build.locked = false;
                    Build.anchor = minecraft.player.blockPosition().relative(minecraft.player.getDirection(), 5);
                    Build.forward = minecraft.player.getDirection();
                    Build.save();
                    minecraft.setScreen(null);
                    minecraft.player.displayClientMessage(Component.literal(
                            "Joy tanlang va J bosib qotiring."), false);
                }));
                y += 24;
            }
            addRenderableWidget(button(width / 2 - 110, y, 220, "Yopish", this::onClose));
        }

        @Override
        public void render(GuiGraphics g, int mx, int my, float delta) {
            renderBackground(g);
            g.drawCenteredString(font, title, width / 2, height / 2 - 50, 0xFFFFFF);
            super.render(g, mx, my, delta);
        }

        @Override
        public boolean isPauseScreen() {
            return false;
        }
    }

    static final class Place extends Screen {
        private final BlockPos start;
        private EditBox x, y, z;
        private String error = "";

        Place(BlockPos looked) {
            super(Component.literal("Joylashtirish"));
            start = Build.locked || looked == null ? Build.anchor : looked;
        }

        private EditBox box(int left, int value) {
            EditBox box = new EditBox(font, left, 26, 62, 18, Component.empty());
            box.setMaxLength(12);
            box.setValue(Integer.toString(value));
            addRenderableWidget(box);
            return box;
        }

        @Override
        protected void init() {
            x = box(10, start.getX());
            y = box(76, start.getY());
            z = box(142, start.getZ());
            int row = 50;
            addRenderableWidget(button(10, row, 194, "Burish (oldi: " + Build.forward.getName() + ")", () -> {
                Build.forward = Build.forward.getClockWise();
                Build.save();
                rebuildWidgets();
            }));
            addRenderableWidget(button(10, row += 23, 194, Build.locked ? "Shu koordinataga ko'chir" : "Shu yerga qotir", () -> {
                try {
                    Build.anchor = new BlockPos(Integer.parseInt(x.getValue().trim()),
                            Integer.parseInt(y.getValue().trim()), Integer.parseInt(z.getValue().trim()));
                    Build.locked = true;
                    Build.save();
                    onClose();
                } catch (NumberFormatException e) {
                    error = "Koordinata faqat butun son bo'lsin";
                }
            }));
            addRenderableWidget(button(10, row += 23, 95, "< Oldingi", () -> Build.move(-1)));
            addRenderableWidget(button(109, row, 95, "Keyingi qadam >", () -> {
                Build.move(1);
                onClose();
            }));
            addRenderableWidget(button(10, row += 23, 194, "Namunani o'chirish", () -> {
                Build.project = null;
                Build.locked = false;
                Build.save();
                onClose();
            }));
        }

        @Override
        public void render(GuiGraphics g, int mx, int my, float delta) {
            renderBackground(g);
            g.drawString(font, "X            Y            Z  koordinata", 10, 14, 0xFFFFFF);
            super.render(g, mx, my, delta);
            g.drawString(font, error, 10, 145, 0xFF5555);

            Map<String, Integer> count = new LinkedHashMap<>();
            Map<String, String> names = new LinkedHashMap<>();
            for (Step s : Build.project.steps()) {
                if (!s.isBlock()) continue;
                count.merge(s.block(), 1, Integer::sum);
                names.put(s.block(), s.name().replace(" (vaqtinchalik)", ""));
            }
            g.drawString(font, "Kerakli bloklar (bor/kerak):", 212, 8, 0xFFFF55);
            int row = 20;
            for (var entry : count.entrySet()) {
                Item item = BuiltInRegistries.ITEM.get(new ResourceLocation(entry.getKey()));
                int have = minecraft.player.getInventory().countItem(item);
                g.drawString(font, names.get(entry.getKey()) + "  " + have + "/" + entry.getValue(), 212, row,
                        have >= entry.getValue() ? 0x55FF55 : 0xFFFFFF);
                row += 10;
            }
            g.drawString(font, "Yana: Wire, Linked Controller,", 212, row + 2, 0xAAAAAA);
            g.drawString(font, "Wrench, Ammo Container, AP Round", 212, row + 12, 0xAAAAAA);
        }

        @Override
        public boolean isPauseScreen() {
            return false;
        }
    }
}
