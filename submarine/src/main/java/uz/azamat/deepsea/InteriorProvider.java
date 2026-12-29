package uz.azamat.deepsea;

import java.util.Collections;
import java.util.List;
import net.minecraft.entity.EnumCreatureType;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Biomes;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.DimensionType;
import net.minecraft.world.World;
import net.minecraft.world.WorldProvider;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.BiomeProviderSingle;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.gen.IChunkGenerator;

/** An empty, dark world that holds the rooms of every submarine. */
public class InteriorProvider extends WorldProvider {
    @Override
    public DimensionType getDimensionType() { return DeepSea.DIM_TYPE; }

    @Override
    protected void init() {
        biomeProvider = new BiomeProviderSingle(Biomes.VOID);
        hasSkyLight = false;
    }

    @Override
    protected void generateLightBrightnessTable() {
        for (int i = 0; i <= 15; i++) {
            float f = 1F - i / 15F;
            lightBrightnessTable[i] = (1F - f) / (f * 3F + 1F) * 0.75F + 0.25F;
        }
    }

    @Override
    public float calculateCelestialAngle(long time, float partial) { return 0.5F; }

    @Override
    public boolean isSurfaceWorld() { return false; }

    @Override
    public boolean canRespawnHere() { return false; }

    @Override
    public int getRespawnDimension(EntityPlayerMP player) { return 0; }

    @Override
    public Vec3d getFogColor(float angle, float partial) { return new Vec3d(0.02, 0.06, 0.12); }

    @Override
    public IChunkGenerator createChunkGenerator() {
        final World w = world;
        return new IChunkGenerator() {
            @Override
            public Chunk generateChunk(int x, int z) {
                Chunk c = new Chunk(w, x, z);
                c.generateSkylightMap();
                return c;
            }

            @Override
            public void populate(int x, int z) {
            }

            @Override
            public boolean generateStructures(Chunk chunk, int x, int z) { return false; }

            @Override
            public List<Biome.SpawnListEntry> getPossibleCreatures(EnumCreatureType type, BlockPos pos) {
                return Collections.emptyList();
            }

            @Override
            public BlockPos getNearestStructurePos(World world, String name, BlockPos pos, boolean unexplored) { return null; }

            @Override
            public void recreateStructures(Chunk chunk, int x, int z) {
            }

            @Override
            public boolean isInsideStructure(World world, String name, BlockPos pos) { return false; }
        };
    }
}
