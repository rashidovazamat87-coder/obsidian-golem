package uz.azamat.streamtest;

import io.netty.buffer.ByteBuf;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;

public class FrameMessage implements IMessage {
    public int frame, index, count;
    public byte[] data = new byte[0];

    public FrameMessage() {}

    public FrameMessage(int frame, int index, int count, byte[] data) {
        this.frame = frame;
        this.index = index;
        this.count = count;
        this.data = data;
    }

    @Override
    public void toBytes(ByteBuf b) {
        b.writeInt(frame);
        b.writeByte(index);
        b.writeByte(count);
        b.writeShort(data.length);
        b.writeBytes(data);
    }

    @Override
    public void fromBytes(ByteBuf b) {
        frame = b.readInt();
        index = b.readByte();
        count = b.readByte();
        int len = b.readShort();
        if (len < 0 || len > StreamTest.CHUNK || len > b.readableBytes()) {
            count = 0;
            return;
        }
        data = new byte[len];
        b.readBytes(data);
    }

    public static class ToServer implements IMessageHandler<FrameMessage, IMessage> {
        @Override
        public IMessage onMessage(final FrameMessage m, MessageContext ctx) {
            final EntityPlayerMP p = ctx.getServerHandler().player;
            p.getServerWorld().addScheduledTask(() -> ServerStreams.relay(p, m));
            return null;
        }
    }

    public static class ToClient implements IMessageHandler<FrameMessage, IMessage> {
        @Override
        public IMessage onMessage(FrameMessage m, MessageContext ctx) {
            StreamTest.proxy.onFrame(m);
            return null;
        }
    }
}
