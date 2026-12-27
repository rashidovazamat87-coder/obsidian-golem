package uz.azamat.cannonmod2;

import io.netty.buffer.ByteBuf;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;

public class FireMessage implements IMessage {
    private int cannonId;

    public FireMessage() {
    }

    FireMessage(int cannonId) {
        this.cannonId = cannonId;
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeInt(cannonId);
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        cannonId = buf.readInt();
    }

    public static class Handler implements IMessageHandler<FireMessage, IMessage> {
        @Override
        public IMessage onMessage(FireMessage message, MessageContext ctx) {
            EntityPlayerMP player = ctx.getServerHandler().player;
            player.getServerWorld().addScheduledTask(() -> {
                Entity entity = player.world.getEntityByID(message.cannonId);
                if (entity instanceof EntityCannon) {
                    ((EntityCannon) entity).fireFromAim(player);
                }
            });
            return null;
        }
    }
}
