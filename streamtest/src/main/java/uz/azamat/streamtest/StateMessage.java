package uz.azamat.streamtest;

import io.netty.buffer.ByteBuf;
import net.minecraftforge.fml.common.network.ByteBufUtils;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;

public class StateMessage implements IMessage {
    public static final int CAPTURE_ON = 0, CAPTURE_OFF = 1, WATCH = 2, UNWATCH = 3, BIG = 4;
    public int type;
    public String name = "";

    public StateMessage() {}

    public StateMessage(int type, String name) {
        this.type = type;
        this.name = name;
    }

    @Override
    public void toBytes(ByteBuf b) {
        b.writeByte(type);
        ByteBufUtils.writeUTF8String(b, name);
    }

    @Override
    public void fromBytes(ByteBuf b) {
        type = b.readByte();
        name = ByteBufUtils.readUTF8String(b);
    }

    public static class Handler implements IMessageHandler<StateMessage, IMessage> {
        @Override
        public IMessage onMessage(StateMessage m, MessageContext ctx) {
            StreamTest.proxy.onState(m);
            return null;
        }
    }
}
