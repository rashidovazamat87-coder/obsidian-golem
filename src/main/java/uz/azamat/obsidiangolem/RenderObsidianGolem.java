package uz.azamat.obsidiangolem;

import net.minecraft.client.renderer.entity.RenderIronGolem;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.monster.EntityIronGolem;
import net.minecraft.util.ResourceLocation;

public class RenderObsidianGolem extends RenderIronGolem {
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(ObsidianGolemMod.MODID, "textures/entity/obsidian_golem.png");

    public RenderObsidianGolem(RenderManager manager) {
        super(manager);
    }

    @Override
    protected ResourceLocation getEntityTexture(EntityIronGolem entity) {
        return TEXTURE;
    }
}
