package uz.azamat.realphone;

import io.netty.buffer.ByteBuf;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.fml.common.network.ByteBufUtils;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;

public class Net {
    public static final int CHUNK = 30000, MAX_PARTS = 4;

    public static void send(String cmd, String... args) {
        Action a = new Action();
        a.cmd = cmd;
        a.args = args;
        RealPhone.NET.sendToServer(a);
    }

    public static class Action implements IMessage {
        String cmd = "";
        String[] args = new String[0];

        @Override
        public void toBytes(ByteBuf b) {
            ByteBufUtils.writeUTF8String(b, cmd);
            b.writeByte(args.length);
            for (String s : args) ByteBufUtils.writeUTF8String(b, s);
        }

        @Override
        public void fromBytes(ByteBuf b) {
            cmd = ByteBufUtils.readUTF8String(b);
            int n = Math.max(0, Math.min(8, b.readByte()));
            args = new String[n];
            for (int i = 0; i < n; i++) {
                String s = ByteBufUtils.readUTF8String(b);
                args[i] = s.length() > 200 ? s.substring(0, 200) : s;
            }
        }
    }

    public static class ActionHandler implements IMessageHandler<Action, IMessage> {
        @Override
        public IMessage onMessage(final Action m, MessageContext ctx) {
            final EntityPlayerMP p = ctx.getServerHandler().player;
            p.getServerWorld().addScheduledTask(() -> Server.handle(p, m.cmd, m.args));
            return null;
        }
    }

    public static class Sync implements IMessage {
        NBTTagCompound tag = new NBTTagCompound();

        public Sync() {}
        Sync(NBTTagCompound t) { tag = t; }

        @Override
        public void toBytes(ByteBuf b) { ByteBufUtils.writeTag(b, tag); }

        @Override
        public void fromBytes(ByteBuf b) { tag = ByteBufUtils.readTag(b); }
    }

    public static class SyncHandler implements IMessageHandler<Sync, IMessage> {
        @Override
        public IMessage onMessage(Sync m, MessageContext ctx) {
            RealPhone.proxy.onSync(m.tag);
            return null;
        }
    }

    public static class Frame implements IMessage {
        int frame, index, count;
        byte[] data = new byte[0];

        public Frame() {}

        Frame(int frame, int index, int count, byte[] data) {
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
            if (len < 0 || len > CHUNK || len > b.readableBytes()) {
                count = 0;
                return;
            }
            data = new byte[len];
            b.readBytes(data);
        }
    }

    public static class VoicePacket extends Frame {}

    public static class VoiceUp implements IMessageHandler<VoicePacket, IMessage> {
        @Override
        public IMessage onMessage(final VoicePacket m, MessageContext ctx) {
            final EntityPlayerMP p = ctx.getServerHandler().player;
            p.getServerWorld().addScheduledTask(() -> Server.voice(p, m));
            return null;
        }
    }

    public static class VoiceDown implements IMessageHandler<VoicePacket, IMessage> {
        @Override
        public IMessage onMessage(VoicePacket m, MessageContext ctx) {
            RealPhone.proxy.onVoice(m);
            return null;
        }
    }

    public static class FrameUp implements IMessageHandler<Frame, IMessage> {
        @Override
        public IMessage onMessage(final Frame m, MessageContext ctx) {
            final EntityPlayerMP p = ctx.getServerHandler().player;
            p.getServerWorld().addScheduledTask(() -> Server.relay(p, m));
            return null;
        }
    }

    public static class FrameDown implements IMessageHandler<Frame, IMessage> {
        @Override
        public IMessage onMessage(Frame m, MessageContext ctx) {
            RealPhone.proxy.onFrame(m);
            return null;
        }
    }
}
