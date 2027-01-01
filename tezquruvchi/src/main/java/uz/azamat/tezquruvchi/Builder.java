package uz.azamat.tezquruvchi;

import com.simibubi.create.content.kinetics.motor.CreativeMotorBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollValueBehaviour;
import edn.stratodonut.drivebywire.wire.ShipWireNetworkManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import org.joml.Vector3dc;
import org.valkyrienskies.core.api.ships.ServerShip;
import org.valkyrienskies.mod.common.assembly.ShipAssembler;
import org.valkyrienskies.mod.common.VSGameUtilsKt;

import java.util.*;

public final class Builder {
    private static final List<Job> JOBS = new ArrayList<>();

    private static final class Job {
        ServerPlayer player;
        ServerLevel level;
        CarPlan plan;
        ServerShip ship;
        BlockPos offset;
        int wait = 40, next = 0, stage = 0;
    }

    static void clear() {
        JOBS.clear();
    }

    static void say(ServerPlayer player, String text) {
        player.displayClientMessage(Component.literal("[Tez Quruvchi] " + text), false);
    }

    static void start(ServerPlayer player) {
        if (JOBS.stream().anyMatch(j -> j.player.getUUID().equals(player.getUUID()))) {
            say(player, "Oldingi mashina hali qurilyapti.");
            return;
        }
        ServerLevel level = player.serverLevel();
        if (VSGameUtilsKt.getShipObjectManagingPos(level, player.blockPosition()) != null
                || VSGameUtilsKt.getShipMountedTo(player) != null) {
            say(player, "Yerda turib boshlang.");
            return;
        }
        Direction forward = player.getDirection();
        // 2 blocks of air under the drivetrain so the wheels have room
        BlockPos origin = player.blockPosition().relative(forward, 4).above(2);
        try {
            CarPlan plan = new CarPlan(origin, forward);
            List<CarPlan.Part> all = new ArrayList<>(plan.floor);
            all.addAll(plan.parts);
            for (CarPlan.Part part : all) {
                if (!level.getBlockState(part.pos()).isAir() || level.isOutsideBuildHeight(part.pos())) {
                    say(player, "Joy yetmaydi. Ochiq, tekis joyda oldinga qarab bosing.");
                    return;
                }
            }
            if (!player.isCreative() && !takeItems(player, all)) return;

            for (CarPlan.Part part : plan.floor) level.setBlock(part.pos(), part.state(), Block.UPDATE_ALL);
            Set<BlockPos> positions = new HashSet<>();
            plan.floor.forEach(p -> positions.add(p.pos()));

            ShipAssembler.AssembleContext context = ShipAssembler.assembleToShipFull(level, positions, 1.0);
            Job job = new Job();
            job.player = player;
            job.level = level;
            job.plan = plan;
            job.ship = context.getShip();
            // Frozen while building, so that it cannot tip over
            job.ship.setStatic(true);
            Vector3dc from = context.getFromCenter(), to = context.getToCenter();
            job.offset = new BlockPos((int) Math.round(to.x() - from.x()), (int) Math.round(to.y() - from.y()),
                    (int) Math.round(to.z() - from.z()));
            JOBS.add(job);
            say(player, "Pol tayyor va fizika oldi. Qurilmoqda... Kema nomi: " + job.ship.getSlug());
        } catch (Throwable e) {
            e.printStackTrace();
            say(player, "Xato: " + e.getMessage());
        }
    }

    private static boolean takeItems(ServerPlayer player, List<CarPlan.Part> parts) {
        Map<Item, Integer> need = new LinkedHashMap<>();
        parts.forEach(p -> need.merge(p.state().getBlock().asItem(), 1, Integer::sum));
        List<String> missing = new ArrayList<>();
        need.forEach((item, count) -> {
            int have = player.getInventory().countItem(item);
            if (have < count) missing.add((count - have) + " x " + new ItemStack(item).getHoverName().getString());
        });
        if (!missing.isEmpty()) {
            say(player, "Yetmayapti: " + String.join(", ", missing));
            return false;
        }
        need.forEach((item, count) -> player.getInventory().clearOrCountMatchingItems(
                stack -> stack.is(item), count, player.inventoryMenu.getCraftSlots()));
        return true;
    }

    static void tick() {
        Iterator<Job> it = JOBS.iterator();
        while (it.hasNext()) {
            Job job = it.next();
            if (--job.wait > 0) continue;
            try {
                if (step(job)) it.remove();
            } catch (Throwable e) {
                e.printStackTrace();
                say(job.player, "Qurishda xato: " + e + ". O'chirish: /vs delete " + job.ship.getSlug());
                it.remove();
            }
        }
    }

    private static boolean step(Job job) {
        ServerLevel level = job.level;
        CarPlan plan = job.plan;
        if (job.stage == 0) {
            if (job.next == 0 && level.getBlockState(plan.floor.get(0).pos().offset(job.offset)).isAir())
                throw new IllegalStateException("pol kemada topilmadi");
            CarPlan.Part part = plan.parts.get(job.next++);
            BlockPos pos = part.pos().offset(job.offset);
            level.setBlock(pos, part.state(), Block.UPDATE_ALL);
            if (part.pos().equals(plan.motor)) setMotorSpeed(level.getBlockEntity(pos));
            effect(job, part.pos(), pos);
            job.wait = 4;
            if (job.next == plan.parts.size()) {
                job.stage = 1;
                job.wait = 30;
            }
            return false;
        }
        if (job.stage == 1) {
            BlockPos seat = plan.seat.offset(job.offset);
            wire(level, seat, plan.leftClutch.offset(job.offset), Driving.LEFT);
            wire(level, seat, plan.rightClutch.offset(job.offset), Driving.RIGHT);
            wire(level, seat, plan.reverse.offset(job.offset), Driving.REVERSE);
            Cars.get(level).add(job.ship.getId(), seat);
            job.stage = 2;
            job.wait = 20;
            return false;
        }
        job.ship.setStatic(false);
        say(job.player, "Tayyor! O'rindiqqa o'tiring: W oldinga, S orqaga, A chapga, D o'ngga.");
        return true;
    }

    private static void wire(ServerLevel level, BlockPos from, BlockPos to, String channel) {
        ShipWireNetworkManager.CONNECTION_RESULT result =
                ShipWireNetworkManager.createConnection(level, from, to, Direction.UP, channel);
        if (!result.isSuccess()) throw new IllegalStateException("sim ulanmadi: " + result.getDescription());
    }

    private static void setMotorSpeed(BlockEntity be) {
        if (be instanceof CreativeMotorBlockEntity motor) {
            ScrollValueBehaviour speed = motor.getBehaviour(ScrollValueBehaviour.TYPE);
            if (speed != null) speed.setValue(CarPlan.MOTOR_SPEED);
        }
    }

    /** Sparks where the block appears in the world (the ship itself lives far away in the shipyard). */
    private static void effect(Job job, BlockPos worldPos, BlockPos shipPos) {
        job.level.sendParticles(ParticleTypes.HAPPY_VILLAGER, worldPos.getX() + 0.5, worldPos.getY() + 0.5,
                worldPos.getZ() + 0.5, 6, 0.3, 0.3, 0.3, 0);
        job.level.playSound(null, worldPos, SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 1, 1);
    }
}
