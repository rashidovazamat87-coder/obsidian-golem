package uz.azamat.offlineskin;

import io.netty.buffer.ByteBuf;
import net.minecraftforge.fml.common.network.ByteBufUtils;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;

public class SkinMessage implements IMessage {
    /** Client-to-server packets are limited to 32 KB; normal skins are a few KB. */
    static final int MAX_BYTES = 24000;

    String name = "";
    boolean slim;
    byte[] png = new byte[0];

    public SkinMessage() {
    }

    SkinMessage(String name, boolean slim, byte[] png) {
        this.name = name;
        this.slim = slim;
        this.png = png;
    }

    @Override
    public void toBytes(ByteBuf buf) {
        ByteBufUtils.writeUTF8String(buf, name);
        buf.writeBoolean(slim);
        buf.writeInt(png.length);
        buf.writeBytes(png);
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        name = ByteBufUtils.readUTF8String(buf);
        slim = buf.readBoolean();
        int length = buf.readInt();
        if (length < 0 || length > MAX_BYTES || length > buf.readableBytes()) {
            length = 0;
        }
        png = new byte[length];
        buf.readBytes(png);
    }

    /** Checks the PNG header and size before anything decodes the image. */
    static boolean isValidSkin(byte[] data) {
        if (data.length < 24 || data.length > MAX_BYTES || data[1] != 'P' || data[2] != 'N' || data[3] != 'G') {
            return false;
        }
        java.nio.ByteBuffer header = java.nio.ByteBuffer.wrap(data, 16, 8);
        int width = header.getInt();
        int height = header.getInt();
        return width == 64 && (height == 64 || height == 32);
    }
}
