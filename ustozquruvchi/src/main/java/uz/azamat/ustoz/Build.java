package uz.azamat.ustoz;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.neoforged.fml.loading.FMLPaths;

import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import java.util.Set;

/** The one design the player is working on. */
public final class Build {
    /** Only these have to match; power, water and the like are ignored. */
    private static final Set<String> CHECKED = Set.of("facing", "axis", "half", "face", "type",
            "horizontal_facing", "horizontal_axis", "vertical_direction", "axis_along_first",
            "layers", "positive_layers", "negative_layers", "side", "open",
            "top_northeast", "top_northwest", "top_southeast", "top_southwest",
            "bottom_northeast", "bottom_northwest", "bottom_southeast", "bottom_southwest");

    static Projects.Project project;
    static BlockPos anchor = BlockPos.ZERO;
    static Rotation rotation = Rotation.NONE;
    static boolean locked;
    static boolean wholeDesign;
    static int step;

    static void start(Projects.Project chosen, BlockPos at) {
        project = chosen;
        anchor = at;
        rotation = Rotation.NONE;
        locked = false;
        step = 0;
        save();
    }

    static BlockPos pos(Step s) {
        return anchor.offset(StructureTemplate.transform(s.pos(), Mirror.NONE, rotation, BlockPos.ZERO));
    }

    @SuppressWarnings("deprecation")
    static BlockState wanted(Step s) {
        return s.state().rotate(rotation);
    }

    static Step current() {
        return project == null ? null : project.steps().get(step);
    }

    static void move(int by) {
        if (project == null) return;
        step = Math.max(0, Math.min(project.steps().size() - 1, step + by));
        save();
    }

    static boolean matches(Step s, BlockState actual) {
        BlockState want = wanted(s);
        if (!actual.is(want.getBlock())) return false;
        for (Property<?> property : want.getProperties()) {
            if (CHECKED.contains(property.getName()) && !actual.getValue(property).equals(want.getValue(property)))
                return false;
        }
        return true;
    }

    static boolean done(Minecraft client, Step s) {
        BlockPos pos = pos(s);
        return client.level.isLoaded(pos) && matches(s, client.level.getBlockState(pos));
    }

    static void tick(Minecraft client) {
        if (!locked || project == null || client.level == null) return;
        int before = step;
        for (int i = 0; i < 64 && step < project.steps().size() - 1 && done(client, current()); i++) step++;
        if (step != before) save();
    }

    private static Path file() {
        return FMLPaths.CONFIGDIR.get().resolve("ustozquruvchi.properties");
    }

    static void save() {
        Properties p = new Properties();
        if (project != null && locked) {
            p.setProperty("project", project.id());
            p.setProperty("anchor", Long.toString(anchor.asLong()));
            p.setProperty("rotation", rotation.name());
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
            project = Projects.load(p.getProperty("project"));
            anchor = BlockPos.of(Long.parseLong(p.getProperty("anchor")));
            rotation = Rotation.valueOf(p.getProperty("rotation"));
            step = Math.max(0, Math.min(project.steps().size() - 1, Integer.parseInt(p.getProperty("step"))));
            locked = true;
        } catch (Exception e) {
            e.printStackTrace();
            project = null;
        }
    }
}
