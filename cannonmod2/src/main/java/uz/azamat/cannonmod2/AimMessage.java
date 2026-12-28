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

    public AimMessage() {
    }

    AimMessage(int cannonId, float yaw, float pitch, boolean lock) {
        this.cannonId = cannonId;
        this.yaw = yaw;
        this.pitch = pitch;
        this.lock = lock;
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeInt(cannonId);
        buf.writeFloat(yaw);
        buf.writeFloat(pitch);
        buf.writeBoolean(lock);
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        cannonId = buf.readInt();
        yaw = buf.readFloat();
        pitch = buf.readFloat();
        lock = buf.readBoolean();
    }

    public static class Handler implements IMessageHandler<AimMessage, IMessage> {
        @Override
        public IMessage onMessage(AimMessage message, MessageContext ctx) {
            EntityPlayerMP player = ctx.getServerHandler().player;
            player.getServerWorld().addScheduledTask(() -> {
                Entity entity = player.world.getEntityByID(message.cannonId);
                if (entity instanceof EntityCannon) {
                    ((EntityCannon) entity).aim(player, message.yaw, message.pitch, message.lock);
                }
            });
            return null;
        }
    }
}
