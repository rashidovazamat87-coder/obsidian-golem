package uz.azamat.ustoz;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.BlockIgnoreProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

/** Places the whole design at once, with block data and glue. Own world, creative mode only. */
public final class Auto {
    static String build(Minecraft client) {
        MinecraftServer server = client.getSingleplayerServer();
        if (server == null) return "Faqat o'zingizning dunyoda ishlaydi";
        if (client.player == null || !client.player.isCreative()) return "Creative rejimga o'ting";

        Projects.Project project = Build.project;
        BlockPos anchor = Build.anchor;
        var rotation = Build.rotation;
        var dimension = client.level.dimension();
        var blocks = project.steps().stream()
                .map(s -> new Step(Build.pos(s), Build.wanted(s))).toList();

        server.execute(() -> {
            ServerLevel level = server.getLevel(dimension);
            if (level == null) return;
            try {
                if (project.id().equals(Projects.EXAMPLE)) {
                    for (Step s : blocks) {
                        BlockState state = s.state();
                        level.setBlock(s.pos(), state, Block.UPDATE_CLIENTS);
                    }
                } else {
                    CompoundTag root = NbtIo.readCompressed(Projects.folder().resolve(project.id()),
                            NbtAccounter.create(64L * 1024 * 1024));
                    StructureTemplate template = new StructureTemplate();
                    template.load(level.holderLookup(Registries.BLOCK), root);
                    StructurePlaceSettings settings = new StructurePlaceSettings()
                            .setRotation(rotation)
                            .setKnownShape(true)
                            .addProcessor(BlockIgnoreProcessor.STRUCTURE_AND_AIR);
                    template.placeInWorld(level, anchor, anchor, settings, level.getRandom(), Block.UPDATE_CLIENTS);
                }
                say(client, "Qurildi!");
            } catch (Exception e) {
                e.printStackTrace();
                say(client, "Qurib bo'lmadi: " + e.getMessage());
            }
        });
        return null;
    }

    private static void say(Minecraft client, String text) {
        client.execute(() -> {
            if (client.player != null) client.player.displayClientMessage(Component.literal(text), false);
        });
    }
}
