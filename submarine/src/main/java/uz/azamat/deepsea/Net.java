package uz.azamat.deepsea;

import io.netty.buffer.ByteBuf;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;

public class Net {
    static final byte KEYS = 0, LIGHTS = 1, INSIDE = 2;

    public static class Control implements IMessage {
        byte type;
        float forward, turn, depth;

        public Control() {
        }

        Control(byte type, float forward, float turn, float depth) {
            this.type = type;
            this.forward = forward;
            this.turn = turn;
            this.depth = depth;
        }

        @Override
        public void toBytes(ByteBuf b) {
            b.writeByte(type);
            b.writeFloat(forward);
            b.writeFloat(turn);
            b.writeFloat(depth);
        }

        @Override
        public void fromBytes(ByteBuf b) {
            type = b.readByte();
            forward = b.readFloat();
            turn = b.readFloat();
            depth = b.readFloat();
        }
    }

    public static class ControlHandler implements IMessageHandler<Control, IMessage> {
        @Override
        public IMessage onMessage(Control m, MessageContext ctx) {
            EntityPlayerMP p = ctx.getServerHandler().player;
            p.getServerWorld().addScheduledTask(() -> {
                Entity e = p.getRidingEntity();
                if (!(e instanceof EntitySubmarine)) return;
                if (m.type == KEYS) ((EntitySubmarine) e).control(p, m.forward, m.turn, m.depth);
                else if (m.type == LIGHTS) ((EntitySubmarine) e).toggleLights();
                else if (m.type == INSIDE) Server.backInside(p);
            });
            return null;
        }
    }

    public static class Anim implements IMessage {
        @Override
        public void toBytes(ByteBuf b) {
        }

        @Override
        public void fromBytes(ByteBuf b) {
        }
    }

    public static class AnimHandler implements IMessageHandler<Anim, IMessage> {
        @Override
        public IMessage onMessage(Anim m, MessageContext ctx) {
            DeepSea.proxy.enterAnimation();
            return null;
        }
    }
}
