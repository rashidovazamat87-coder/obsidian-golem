package uz.azamat.cannonmod2;

import io.netty.buffer.ByteBuf;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;

public class AimMessage implements IMessage {
    private int cannonId;
    private float yaw;
    private float pitch;
    private boolean lock;
    private boolean fire;

    public AimMessage() {
    }

    AimMessage(int cannonId, float yaw, float pitch, boolean lock, boolean fire) {
        this.cannonId = cannonId;
        this.yaw = yaw;
        this.pitch = pitch;
        this.lock = lock;
        this.fire = fire;
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeInt(cannonId);
        buf.writeFloat(yaw);
        buf.writeFloat(pitch);
        buf.writeBoolean(lock);
        buf.writeBoolean(fire);
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        cannonId = buf.readInt();
        yaw = buf.readFloat();
        pitch = buf.readFloat();
        lock = buf.readBoolean();
        fire = buf.readBoolean();
    }

    public static class Handler implements IMessageHandler<AimMessage, IMessage> {
        @Override
        public IMessage onMessage(AimMessage message, MessageContext ctx) {
            EntityPlayerMP player = ctx.getServerHandler().player;
            player.getServerWorld().addScheduledTask(() -> {
                Entity entity = player.world.getEntityByID(message.cannonId);
                if (entity instanceof EntityCannon) {
                    ((EntityCannon) entity).aim(player, message.yaw, message.pitch, message.lock, message.fire);
                }
            });
            return null;
        }
    }
}
