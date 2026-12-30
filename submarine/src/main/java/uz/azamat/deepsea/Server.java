package uz.azamat.deepsea;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.MobEffects;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.potion.PotionEffect;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.ForgeChunkManager;
import net.minecraftforge.common.util.ITeleporter;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

/** Getting in and out, taking a helm, and keeping the submarine loaded while people are inside. */
public class Server {
    private static class Task {
        int ticks;
        final Runnable run;

        Task(int ticks, Runnable run) {
            this.ticks = ticks;
            this.run = run;
        }
    }

    private static final Map<UUID, Task> TASKS = new HashMap<>();
    private static final Map<Integer, ForgeChunkManager.Ticket> TICKETS = new HashMap<>();

    static int slotAt(double x) { return Math.floorDiv((int) Math.floor(x), Interior.SPACING); }

    private static ITeleporter to(double x, double y, double z, float yaw) {
        return (world, entity, ignored) -> {
            entity.setLocationAndAngles(x, y, z, yaw, 0);
            entity.motionX = entity.motionY = entity.motionZ = 0;
            entity.fallDistance = 0;
        };
    }

    private static void move(EntityPlayerMP p, int dim, double x, double y, double z, float yaw) {
        if (p.isRiding()) p.dismountRidingEntity();
        if (p.dimension != dim) p.changeDimension(dim, to(x, y, z, yaw));
        p.connection.setPlayerLocation(x, y, z, yaw, 0);
        p.fallDistance = 0;
    }

    static void enter(EntityPlayerMP p, EntitySubmarine sub) {
        if (TASKS.containsKey(p.getUniqueID())) return;
        int slot = sub.slot;
        sub.openHatch();
        SubData.get(p.world).record(sub);
        DeepSea.NET.sendTo(new Net.Anim(), p);
        TASKS.put(p.getUniqueID(), new Task(30, () -> {
            MinecraftServer server = p.getServer();
            WorldServer inside = server.getWorld(DeepSea.DIM);
            SubData data = SubData.get(p.world);
            NBTTagCompound c = data.sub(slot);
            if (!c.getBoolean("built")) {
                Interior.build(inside, slot);
                c.setBoolean("built", true);
                data.markDirty();
            }
            // at the top of the ladder, so the player climbs down into the room
            move(p, DeepSea.DIM, slot * Interior.SPACING + 1.5, 67.2, 12.5, -90);
        }));
    }

    /** Finds the submarine of a slot, loading its chunk. */
    private static EntitySubmarine find(MinecraftServer server, int slot) {
        NBTTagCompound c = SubData.get(server.getWorld(0)).sub(slot);
        if (!c.hasUniqueId("id")) return null;
        WorldServer w = server.getWorld(c.getInteger("dim"));
        w.getChunkFromBlockCoords(new BlockPos(c.getDouble("x"), c.getDouble("y"), c.getDouble("z")));
        Entity e = w.getEntityFromUuid(c.getUniqueId("id"));
        return e instanceof EntitySubmarine && !e.isDead ? (EntitySubmarine) e : null;
    }

    static void leave(EntityPlayerMP p) {
        int slot = slotAt(p.posX);
        MinecraftServer server = p.getServer();
        EntitySubmarine sub = find(server, slot);
        NBTTagCompound c = SubData.get(p.world).sub(slot);
        double x = sub != null ? sub.posX : c.getDouble("x"), z = sub != null ? sub.posZ : c.getDouble("z");
        double y = (sub != null ? sub.posY : c.getDouble("y")) + 3.2;
        if (sub != null) sub.openHatch();
        p.addPotionEffect(new PotionEffect(MobEffects.WATER_BREATHING, 600, 0, false, false));
        move(p, c.getInteger("dim"), x, y, z, p.rotationYaw);
    }

    static void takeHelm(EntityPlayerMP p, int seat) {
        int slot = slotAt(p.posX);
        MinecraftServer server = p.getServer();
        EntitySubmarine sub = find(server, slot);
        if (sub == null) {
            p.sendStatusMessage(new TextComponentString("Kema topilmadi. Lyuk orqali chiqing."), true);
            return;
        }
        if (sub.seatTaken(seat)) {
            p.sendStatusMessage(new TextComponentString("Bu rul band, ikkinchisiga o'ting."), true);
            return;
        }
        sub.reserve(seat, p);
        move(p, sub.world.provider.getDimension(), sub.posX, sub.posY + 1, sub.posZ, sub.rotationYaw);
        UUID id = sub.getUniqueID();
        WorldServer w = (WorldServer) sub.world;
        // give the client a moment to load the world before it sits down
        TASKS.put(p.getUniqueID(), new Task(15, () -> {
            Entity e = w.getEntityFromUuid(id);
            if (e instanceof EntitySubmarine) p.startRiding(e, true);
        }));
    }

    /** Back into the control room, from the helm menu. */
    static void backInside(EntityPlayerMP p) {
        Entity e = p.getRidingEntity();
        if (!(e instanceof EntitySubmarine)) return;
        int slot = ((EntitySubmarine) e).slot;
        SubData.get(p.world).record((EntitySubmarine) e);
        int seat = ((EntitySubmarine) e).seatOf(p);
        move(p, DeepSea.DIM, slot * Interior.SPACING + (seat == 1 ? 6.5 : 2.5), 65, 22.5, 0);
    }

    @SubscribeEvent
    public void tick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        for (Iterator<Task> it = TASKS.values().iterator(); it.hasNext(); ) {
            Task t = it.next();
            if (--t.ticks <= 0) {
                it.remove();
                t.run.run();
                break; // a task may start another one
            }
        }
    }

    /** Keeps one chunk per occupied submarine loaded. */
    static void hold(EntitySubmarine sub, boolean occupied) {
        ForgeChunkManager.Ticket t = TICKETS.get(sub.slot);
        if (t != null && t.world != sub.world) t = null;
        if (occupied && t == null) {
            t = ForgeChunkManager.requestTicket(DeepSea.instance, sub.world, ForgeChunkManager.Type.NORMAL);
            if (t == null) return;
            TICKETS.put(sub.slot, t);
        }
        if (t == null) return;
        if (occupied) {
            ForgeChunkManager.forceChunk(t, new ChunkPos(sub.chunkCoordX, sub.chunkCoordZ));
        } else {
            ForgeChunkManager.releaseTicket(t);
            TICKETS.remove(sub.slot);
        }
    }

    static boolean anyoneInside(MinecraftServer server, int slot) {
        for (EntityPlayer p : server.getPlayerList().getPlayers()) {
            if (p.dimension == DeepSea.DIM && slotAt(p.posX) == slot) return true;
        }
        return false;
    }

    /** Otherwise the game would carry the submarine away with a player who leaves while steering. */
    @SubscribeEvent
    public void logout(net.minecraftforge.fml.common.gameevent.PlayerEvent.PlayerLoggedOutEvent e) {
        if (e.player.getRidingEntity() instanceof EntitySubmarine) e.player.dismountRidingEntity();
        TASKS.remove(e.player.getUniqueID());
    }

    static void reset() {
        TASKS.clear();
        TICKETS.clear();
    }

    @SubscribeEvent
    public void unload(net.minecraftforge.event.world.WorldEvent.Unload e) {
        if (!e.getWorld().isRemote && e.getWorld().provider.getDimension() == 0) reset();
    }
}
