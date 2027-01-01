package uz.azamat.ustoz;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;

import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/** The one design the player is working on. */
public final class Build {
    static Projects.Project project;
    static BlockPos anchor;
    static Direction forward = Direction.NORTH;
    static boolean locked;
    static int step;

    static BlockPos pos(Step s) {
        return anchor.relative(forward.getClockWise(), s.x()).relative(forward, s.z()).above(s.y());
    }

    static Step current() {
        return project == null || step >= project.steps().size() ? null : project.steps().get(step);
    }

    static void move(int by) {
        if (project == null) return;
        step = Math.max(0, Math.min(project.steps().size() - 1, step + by));
        save();
    }

    /** The block this step wants, or null when that mod is not installed. */
    static BlockState wanted(Step s) {
        Block block = BuiltInRegistries.BLOCK.getOptional(new ResourceLocation(s.block())).orElse(null);
        if (block == null) return null;
        BlockState state = block.defaultBlockState();
        if (s.props().isEmpty()) return state;
        for (String pair : s.props().split(",")) {
            String[] kv = pair.split("=");
            Property<?> property = block.getStateDefinition().getProperty(kv[0]);
            if (property != null) state = set(state, property, resolve(kv[1]));
        }
        return state;
    }

    private static String resolve(String token) {
        return switch (token) {
            case "F" -> forward.getSerializedName();
            case "B" -> forward.getOpposite().getSerializedName();
            case "R" -> forward.getClockWise().getSerializedName();
            case "L" -> forward.getCounterClockWise().getSerializedName();
            case "along" -> forward.getAxis().getSerializedName();
            case "across" -> forward.getClockWise().getAxis().getSerializedName();
            default -> token;
        };
    }

    private static <T extends Comparable<T>> BlockState set(BlockState state, Property<T> property, String value) {
        return property.getValue(value).map(v -> state.setValue(property, v)).orElse(state);
    }

    /** Right block and right direction; powered and other states are ignored. */
    static boolean matches(Step s, BlockState actual) {
        BlockState want = wanted(s);
        if (want == null || !actual.is(want.getBlock())) return false;
        if (s.props().isEmpty()) return true;
        for (String pair : s.props().split(",")) {
            Property<?> property = want.getBlock().getStateDefinition().getProperty(pair.split("=")[0]);
            if (property != null && !actual.getValue(property).equals(want.getValue(property))) return false;
        }
        return true;
    }

    static void tick(Minecraft client) {
        if (!locked || client.level == null) return;
        Step s = current();
        while (s != null && s.isBlock() && matches(s, client.level.getBlockState(pos(s)))
                && step < project.steps().size() - 1) {
            step++;
            s = current();
            save();
        }
    }

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("ustozquruvchi.properties");
    }

    static void save() {
        Properties p = new Properties();
        if (project != null && locked) {
            p.setProperty("project", Integer.toString(Projects.ALL.indexOf(project)));
            p.setProperty("anchor", Long.toString(anchor.asLong()));
            p.setProperty("forward", forward.getSerializedName());
            p.setProperty("step", Integer.toString(step));
        }
        try (Writer out = Files.newBufferedWriter(file())) {
            p.store(out, "Ustoz Quruvchi");
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    static void load() {
        if (!Files.exists(file())) return;
        try (Reader in = Files.newBufferedReader(file())) {
            Properties p = new Properties();
            p.load(in);
            if (!p.containsKey("project")) return;
            project = Projects.ALL.get(Integer.parseInt(p.getProperty("project")));
            anchor = BlockPos.of(Long.parseLong(p.getProperty("anchor")));
            forward = Direction.byName(p.getProperty("forward"));
            step = Integer.parseInt(p.getProperty("step"));
            locked = true;
        } catch (Exception e) {
            e.printStackTrace();
            project = null;
        }
    }
}
