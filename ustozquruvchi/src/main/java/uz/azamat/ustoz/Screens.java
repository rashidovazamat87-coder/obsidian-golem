package uz.azamat.ustoz;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

import java.util.LinkedHashMap;
import java.util.List;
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

    /** Plain dark background (no blur) that does not pause the game. */
    private abstract static class Plain extends Screen {
        Plain(String title) {
            super(Component.literal(title));
        }

        @Override
        public void renderBackground(GuiGraphics g, int mx, int my, float delta) {
            g.fill(0, 0, width, height, 0xA0000000);
        }

        @Override
        public boolean isPauseScreen() {
            return false;
        }
    }

    static final class Pick extends Plain {
        private int page;
        private String error = "";

        Pick() {
            super("Loyiha tanlang");
        }

        @Override
        protected void init() {
            List<String> names = Projects.list();
            int perPage = Math.max(1, (height - 90) / 22);
            int pages = (names.size() + perPage - 1) / perPage;
            page = Math.max(0, Math.min(pages - 1, page));
            int y = 30;
            for (int i = page * perPage; i < Math.min(names.size(), (page + 1) * perPage); i++, y += 22) {
                String name = names.get(i);
                addRenderableWidget(button(width / 2 - 110, y, 220,
                        font.plainSubstrByWidth(name, 210), () -> choose(name)));
            }
            int bottom = height - 28;
            addRenderableWidget(button(width / 2 - 110, bottom, 40, "<", () -> { page--; rebuildWidgets(); }));
            addRenderableWidget(button(width / 2 - 66, bottom, 132, "Yopish", this::onClose));
            addRenderableWidget(button(width / 2 + 70, bottom, 40, ">", () -> { page++; rebuildWidgets(); }));
        }

        private void choose(String name) {
            try {
                Projects.Project project = Projects.load(name);
                Build.start(project, minecraft.player.blockPosition().relative(minecraft.player.getDirection(), 4));
                minecraft.player.displayClientMessage(Component.literal(
                        "Joy tanlang va J bosib qotiring. Bloklar: " + project.steps().size()), false);
                if (!project.missing().isEmpty())
                    minecraft.player.displayClientMessage(Component.literal(
                            "O'yinda yo'q bloklar tashlab ketildi: " + String.join(", ", project.missing())), false);
                minecraft.setScreen(null);
            } catch (Exception e) {
                e.printStackTrace();
                error = "Ochilmadi: " + e.getMessage();
            }
        }

        @Override
        public void render(GuiGraphics g, int mx, int my, float delta) {
            super.render(g, mx, my, delta);
            g.drawCenteredString(font, title, width / 2, 10, 0xFFFFFF);
            g.drawCenteredString(font, error.isEmpty() ? ".nbt fayllar: schematics papkasi" : error,
                    width / 2, height - 42, error.isEmpty() ? 0xAAAAAA : 0xFF5555);
        }
    }

    static final class Place extends Plain {
        private final BlockPos start;
        private EditBox x, y, z;
        private String error = "";
        private boolean sure;

        Place(BlockPos looked) {
            super("Joylashtirish");
            start = Build.locked || looked == null ? Build.anchor : looked;
        }

        private EditBox box(int left, int value) {
            EditBox box = new EditBox(font, left, 18, 62, 18, Component.empty());
            box.setMaxLength(12);
            box.setValue(Integer.toString(value));
            addRenderableWidget(box);
            return box;
        }

        @Override
        protected void init() {
            BlockPos shown = Build.locked ? Build.anchor : start;
            x = box(10, shown.getX());
            y = box(76, shown.getY());
            z = box(142, shown.getZ());
            int row = 40;
            addRenderableWidget(button(10, row, 194, "Burish 90°", () -> {
                Build.rotation = Build.rotation.getRotated(Rotation.CLOCKWISE_90);
                Build.save();
            }));
            addRenderableWidget(button(10, row += 22, 194,
                    Build.locked ? "Shu koordinataga ko'chir" : "Shu yerga qotir", () -> {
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
            addRenderableWidget(button(10, row += 22, 95, "< Oldingi", () -> Build.move(-1)));
            addRenderableWidget(button(109, row, 95, "Keyingi >", () -> Build.move(1)));
            addRenderableWidget(button(10, row += 22, 194,
                    Build.wholeDesign ? "Ko'rinish: hammasi" : "Ko'rinish: shu qavat", () -> {
                Build.wholeDesign = !Build.wholeDesign;
                rebuildWidgets();
            }));
            addRenderableWidget(button(10, row += 22, 194,
                    sure ? "Ha, shu yerga qur!" : "O'zi qursin", () -> {
                try {
                    Build.anchor = new BlockPos(Integer.parseInt(x.getValue().trim()),
                            Integer.parseInt(y.getValue().trim()), Integer.parseInt(z.getValue().trim()));
                } catch (NumberFormatException e) {
                    error = "Koordinata faqat butun son bo'lsin";
                    return;
                }
                Build.locked = true;
                Build.save();
                // Second tap confirms: it replaces whatever stands there
                if (!sure) {
                    sure = true;
                    error = "Joydagi bloklar almashadi. Yana bosing.";
                    rebuildWidgets();
                    return;
                }
                String problem = Auto.build(minecraft);
                if (problem == null) onClose();
                else error = problem;
            }));
            addRenderableWidget(button(10, row += 22, 194, "Namunani o'chirish", () -> {
                Build.project = null;
                Build.locked = false;
                Build.save();
                onClose();
            }));
        }

        @Override
        public void render(GuiGraphics g, int mx, int my, float delta) {
            super.render(g, mx, my, delta);
            if (Build.project == null) return;
            g.drawString(font, "X            Y            Z", 10, 7, 0xFFFFFF);
            g.drawString(font, error, 10, 174, 0xFF5555);

            Map<Block, Integer> count = new LinkedHashMap<>();
            for (Step s : Build.project.steps()) count.merge(s.state().getBlock(), 1, Integer::sum);
            g.drawString(font, "Kerakli bloklar (bor/jami):", 212, 8, 0xFFFF55);
            int row = 20;
            int hidden = 0;
            for (var entry : count.entrySet()) {
                if (row > height - 22) {
                    hidden++;
                    continue;
                }
                int have = minecraft.player.getInventory().countItem(entry.getKey().asItem());
                g.drawString(font, entry.getKey().getName().getString() + "  " + have + "/" + entry.getValue(),
                        212, row, have >= entry.getValue() ? 0x55FF55 : 0xFFFFFF);
                row += 10;
            }
            Map<String, Integer> skins = new LinkedHashMap<>();
            for (Step s : Build.project.steps())
                for (String material : s.materials()) skins.merge(material, 1, Integer::sum);
            for (var entry : skins.entrySet()) {
                if (row > height - 22) {
                    hidden++;
                    continue;
                }
                g.drawString(font, "Material: " + Ustoz.name(entry.getKey()) + " x" + entry.getValue(),
                        212, row, 0x55FFFF);
                row += 10;
            }
            if (hidden > 0) g.drawString(font, "+ yana " + hidden + " xil", 212, row, 0xAAAAAA);
        }
    }
}
