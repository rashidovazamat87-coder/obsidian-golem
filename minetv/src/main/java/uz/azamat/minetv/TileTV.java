package uz.azamat.minetv;

import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.ISound;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.text.TextComponentString;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/** Playback state lives on each player's own game in this test version. */
public class TileTV extends TileEntity {
    int channel;
    boolean playing;
    private long startedAt;
    private long lastLoop = -1;
    private ISound sound;

    @SideOnly(Side.CLIENT)
    void click(EntityPlayer player) {
        if (player.isSneaking()) {
            stop();
            channel++;
            Video.refresh();
        } else if (playing) {
            stop();
            tell(player, "TV o'chirildi");
            return;
        }
        playing = true;
        startedAt = System.currentTimeMillis();
        lastLoop = -1;
        tell(player, "Video: " + Video.get(channel).name);
    }

    private static void tell(EntityPlayer player, String text) {
        player.sendStatusMessage(new TextComponentString(text), true);
    }

    @SideOnly(Side.CLIENT)
    void stop() {
        playing = false;
        if (sound != null) {
            Minecraft.getMinecraft().getSoundHandler().stopSound(sound);
            sound = null;
        }
    }

    /** Milliseconds since the video started; also restarts the demo sound each loop. */
    @SideOnly(Side.CLIENT)
    long time(Video video) {
        long elapsed = System.currentTimeMillis() - startedAt;
        if (video.demo && video.length > 0 && elapsed / video.length != lastLoop) {
            lastLoop = elapsed / video.length;
            sound = new PositionedSoundRecord(new SoundEvent(new ResourceLocation(MineTV.MODID, "demo")),
                    SoundCategory.RECORDS, 1.0F, 1.0F, pos.getX() + 0.5F, pos.getY() + 2.0F, pos.getZ() + 0.5F);
            Minecraft.getMinecraft().getSoundHandler().playSound(sound);
        }
        return elapsed;
    }

    @Override
    public void invalidate() {
        super.invalidate();
        if (world != null && world.isRemote) {
            stop();
        }
    }

    @Override
    public void onChunkUnload() {
        if (world != null && world.isRemote) {
            stop();
        }
    }

    @Override
    @SideOnly(Side.CLIENT)
    public AxisAlignedBB getRenderBoundingBox() {
        return new AxisAlignedBB(pos).grow(3.0D, 3.0D, 3.0D);
    }
}
