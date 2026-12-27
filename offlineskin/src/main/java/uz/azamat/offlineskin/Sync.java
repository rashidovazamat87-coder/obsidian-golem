package uz.azamat.offlineskin;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.PlayerEvent;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class Sync {
    /** Skins the host knows about, by player name. */
    static final Map<String, SkinMessage> SERVER_SKINS = new ConcurrentHashMap<>();
    /** Skins this client received, by player name. */
    static final Map<String, SkinMessage> CLIENT_SKINS = new ConcurrentHashMap<>();

    public static class ServerHandler implements IMessageHandler<SkinMessage, IMessage> {
        @Override
        public IMessage onMessage(final SkinMessage message, MessageContext ctx) {
            final EntityPlayerMP player = ctx.getServerHandler().player;
            player.getServerWorld().addScheduledTask(() -> {
                // The name comes from the connection, so nobody can change another player's skin.
                String name = player.getName();
                boolean valid = SkinMessage.isValidSkin(message.png);
                SkinMessage skin = new SkinMessage(name, message.slim, valid ? message.png : new byte[0]);
                for (SkinMessage other : SERVER_SKINS.values()) {
                    if (!other.name.equals(name)) {
                        OfflineSkin.network.sendTo(other, player);
                    }
                }
                if (valid) {
                    SERVER_SKINS.put(name, skin);
                } else {
                    SERVER_SKINS.remove(name);
                }
                OfflineSkin.network.sendToAll(skin);
            });
            return null;
        }
    }

    public static class ClientHandler implements IMessageHandler<SkinMessage, IMessage> {
        @Override
        public IMessage onMessage(SkinMessage message, MessageContext ctx) {
            CLIENT_SKINS.put(message.name, message);
            return null;
        }
    }

    @SubscribeEvent
    public void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        SERVER_SKINS.remove(event.player.getName());
    }
}
