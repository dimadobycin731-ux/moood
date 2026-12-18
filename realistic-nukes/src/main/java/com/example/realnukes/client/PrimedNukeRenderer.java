package com.example.realnukes.client;

import com.example.realnukes.entity.PrimedNukeEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;

/** Draws the armed bomb as its block; flashes white during the last 10 seconds, like primed TNT. */
public class PrimedNukeRenderer extends EntityRenderer<PrimedNukeEntity> {
    private final BlockRenderDispatcher blockRenderer;

    public PrimedNukeRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        this.shadowRadius = 0.6F;
        this.blockRenderer = ctx.getBlockRenderDispatcher();
    }

    @Override
    public void render(PrimedNukeEntity bomb, float entityYaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        if (bomb.isDetonated()) {
            return;   // after the flash there is nothing left to draw
        }
        pose.pushPose();
        pose.translate(0.0D, 0.5D, 0.0D);
        int fuse = bomb.getFuse();
        float left = fuse - partial + 1.0F;
        if (left < 10.0F) {
            float f = 1.0F - left / 10.0F;
            f = Math.max(0.0F, Math.min(1.0F, f));
            float scale = 1.0F + f * f * f * 0.3F;
            pose.scale(scale, scale, scale);
        }
        pose.mulPose(Axis.YP.rotationDegrees(-90.0F));
        pose.translate(-0.5D, -0.5D, 0.5D);
        pose.mulPose(Axis.YP.rotationDegrees(90.0F));
        boolean flash = fuse < 200 && (fuse / 5) % 2 == 0;
        int overlay = flash ? OverlayTexture.pack(OverlayTexture.u(1.0F), 10) : OverlayTexture.NO_OVERLAY;
        blockRenderer.renderSingleBlock(bomb.getBlockState(), pose, buffers, light, overlay);
        pose.popPose();
        super.render(bomb, entityYaw, partial, pose, buffers, light);
    }

    @Override
    public ResourceLocation getTextureLocation(PrimedNukeEntity bomb) {
        return TextureAtlas.LOCATION_BLOCKS;
    }
}
