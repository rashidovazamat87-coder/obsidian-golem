package uz.azamat.ustoz;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.fml.loading.FMLPaths;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;

public final class Projects {
    /** missing = block ids in the file that are not installed in this game. */
    public record Project(String id, List<Step> steps, Set<String> missing) {}

    static final String EXAMPLE = "Sinov: kichik uycha";
    private static final int LIMIT = 30000;

    static Path folder() {
        return FMLPaths.GAMEDIR.get().resolve("schematics");
    }

    static List<String> list() {
        List<String> out = new ArrayList<>();
        out.add(EXAMPLE);
        try {
            Files.createDirectories(folder());
            try (Stream<Path> files = Files.list(folder())) {
                files.map(p -> p.getFileName().toString())
                        .filter(n -> n.toLowerCase().endsWith(".nbt"))
                        .sorted().forEach(out::add);
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
        return out;
    }

    static Project load(String id) throws IOException {
        if (id.equals(EXAMPLE)) return example();
        CompoundTag root = NbtIo.readCompressed(folder().resolve(id), NbtAccounter.create(64L * 1024 * 1024));
        ListTag palette = root.contains("palettes")
                ? root.getList("palettes", Tag.TAG_LIST).getList(0)
                : root.getList("palette", Tag.TAG_COMPOUND);
        ListTag blocks = root.getList("blocks", Tag.TAG_COMPOUND);
        if (palette.isEmpty() || blocks.isEmpty()) throw new IOException("Faylda blok yo'q");
        if (blocks.size() > 200000) throw new IOException("Sxema juda katta");

        Set<String> missing = new TreeSet<>();
        List<BlockState> states = new ArrayList<>();
        for (int i = 0; i < palette.size(); i++) {
            CompoundTag entry = palette.getCompound(i);
            ResourceLocation name = ResourceLocation.tryParse(entry.getString("Name"));
            if (name == null || !BuiltInRegistries.BLOCK.containsKey(name)) {
                missing.add(entry.getString("Name"));
                states.add(Blocks.AIR.defaultBlockState());
            } else {
                states.add(NbtUtils.readBlockState(BuiltInRegistries.BLOCK.asLookup(), entry));
            }
        }

        List<Step> steps = new ArrayList<>();
        for (int i = 0; i < blocks.size(); i++) {
            CompoundTag block = blocks.getCompound(i);
            ListTag pos = block.getList("pos", Tag.TAG_INT);
            int index = block.getInt("state");
            if (index < 0 || index >= states.size()) continue;
            BlockState state = states.get(index);
            if (state.isAir() || state.is(Blocks.STRUCTURE_VOID)) continue;
            steps.add(new Step(new BlockPos(pos.getInt(0), pos.getInt(1), pos.getInt(2)), state,
                    materials(block.getCompound("nbt"))));
        }
        if (steps.isEmpty()) throw new IOException("Bu o'yinda bor blok topilmadi");
        if (steps.size() > LIMIT) throw new IOException("Sxema juda katta: " + steps.size() + " blok");
        sort(steps);
        return new Project(id, steps, missing);
    }

    /** Create keeps one "Material"; Copycats+ multi blocks keep one per part in "material_data". */
    private static List<String> materials(CompoundTag nbt) {
        List<String> out = new ArrayList<>();
        add(out, nbt.getCompound("Material"));
        CompoundTag parts = nbt.getCompound("material_data");
        for (String key : parts.getAllKeys()) {
            CompoundTag part = parts.getCompound(key);
            // Unused parts still have an entry with the blank base skin
            add(out, part.getCompound("material"));
        }
        return out;
    }

    private static void add(List<String> out, CompoundTag material) {
        String name = material.getString("Name");
        if (!name.isEmpty() && !name.equals("create:copycat_base")) out.add(name);
    }

    /** Bottom layer first, then row by row. */
    private static void sort(List<Step> steps) {
        steps.sort(Comparator.<Step>comparingInt(s -> s.pos().getY())
                .thenComparingInt(s -> s.pos().getZ())
                .thenComparingInt(s -> s.pos().getX()));
    }

    private static Project example() {
        List<Step> s = new ArrayList<>();
        for (int x = 0; x < 3; x++)
            for (int z = 0; z < 3; z++)
                s.add(new Step(new BlockPos(x, 0, z), Blocks.OAK_PLANKS.defaultBlockState()));
        for (int x = 0; x < 3; x += 2)
            for (int z = 0; z < 3; z += 2)
                s.add(new Step(new BlockPos(x, 1, z), Blocks.OAK_LOG.defaultBlockState()));
        for (int x = 0; x < 3; x++) {
            s.add(new Step(new BlockPos(x, 2, 0), Blocks.OAK_STAIRS.defaultBlockState()
                    .setValue(StairBlock.FACING, Direction.SOUTH)));
            s.add(new Step(new BlockPos(x, 2, 2), Blocks.OAK_STAIRS.defaultBlockState()
                    .setValue(StairBlock.FACING, Direction.NORTH)));
            s.add(new Step(new BlockPos(x, 2, 1), Blocks.OAK_PLANKS.defaultBlockState()));
        }
        sort(s);
        return new Project(EXAMPLE, s, Set.of());
    }
}
