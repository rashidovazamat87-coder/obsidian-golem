package uz.azamat.deepsea;

import net.minecraft.block.material.Material;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/** Control menu: sonar map, readings, lights and the way back inside. */
public class GuiHelm extends GuiScreen {
    private static final int R = 24, CELL = 3;
    private final int[] sonar = new int[(2 * R + 1) * (2 * R + 1)];
    private int age;

    @Override
    public void initGui() {
        buttonList.clear();
        int x = width / 2 + 10, y = height / 2 - 30;
        buttonList.add(new GuiButton(1, x, y, 120, 20, "Chiroq"));
        buttonList.add(new GuiButton(2, x, y + 24, 120, 20, "Ichkariga qaytish"));
        buttonList.add(new GuiButton(3, x, y + 48, 120, 20, "Yopish"));
        scan();
    }

    @Override
    public boolean doesGuiPauseGame() { return false; }

    @Override
    public void updateScreen() {
        if (ClientEvents.riding() == null) mc.displayGuiScreen(null);
        else if (++age % 10 == 0) scan();
    }

    /** Rocks at the depth of the submarine, turned so that ahead is up. */
    private void scan() {
        EntitySubmarine s = ClientEvents.riding();
        if (s == null) return;
        Vec3d f = Vec3d.fromPitchYaw(0, s.rotationYaw);
        for (int i = -R; i <= R; i++) {
            for (int j = -R; j <= R; j++) {
                BlockPos p = new BlockPos(s.posX + (f.x * -j - f.z * i) * 2, s.posY + 1, s.posZ + (f.z * -j + f.x * i) * 2);
                Material m = mc.world.getBlockState(p).getMaterial();
                sonar[(i + R) * (2 * R + 1) + j + R] = m == Material.WATER ? 0xFF06283A : m == Material.AIR ? 0xFF102A20 : 0xFF3DDC84;
            }
        }
    }

    @Override
    protected void actionPerformed(GuiButton b) {
        if (b.id == 1) DeepSea.NET.sendToServer(new Net.Control(Net.LIGHTS, 0, 0, 0));
        if (b.id == 2) DeepSea.NET.sendToServer(new Net.Control(Net.INSIDE, 0, 0, 0));
        if (b.id != 1) mc.displayGuiScreen(null);
    }

    @Override
    public void drawScreen(int mx, int my, float pt) {
        EntitySubmarine s = ClientEvents.riding();
        if (s == null) return;
        int size = (2 * R + 1) * CELL, x0 = width / 2 - size - 10, y0 = height / 2 - size / 2;
        drawRect(x0 - 10, y0 - 26, width / 2 + 140, y0 + size + 8, 0xE6101820);
        drawCenteredString(fontRenderer, "DEEPSEA BOSHQARUV", width / 2, y0 - 20, 0x4FC3F7);
        for (int i = 0; i <= 2 * R; i++) {
            for (int j = 0; j <= 2 * R; j++) {
                drawRect(x0 + i * CELL, y0 + j * CELL, x0 + (i + 1) * CELL, y0 + (j + 1) * CELL, sonar[i * (2 * R + 1) + j]);
            }
        }
        drawRect(x0 + R * CELL - 1, y0 + R * CELL - 3, x0 + R * CELL + 4, y0 + R * CELL + 6, 0xFFFFC107);
        int x = width / 2 + 10, y = height / 2 - 62;
        drawString(fontRenderer, "Chuqurlik: " + Math.max(0, (int) (mc.world.getSeaLevel() - s.posY)) + " m", x, y, 0xFFFFFF);
        drawString(fontRenderer, "Yo'nalish: " + (int) MathHelper.positiveModulo(s.rotationYaw, 360) + "\u00b0", x, y + 10, 0xFFFFFF);
        drawString(fontRenderer, "Chiroq: " + (s.lights() ? "yoniq" : "o'chiq"), x, y + 20, 0xFFFFFF);
        super.drawScreen(mx, my, pt);
    }
}
