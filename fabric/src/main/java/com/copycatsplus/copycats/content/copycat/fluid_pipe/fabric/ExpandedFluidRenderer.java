package com.copycatsplus.copycats.content.copycat.fluid_pipe.fabric;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.simibubi.create.foundation.fluid.FluidRenderer;
import com.simibubi.create.foundation.transfer.fluid.FluidStack;
import dev.engine_room.flywheel.lib.transform.TransformStack;
import net.createmod.catnip.math.AngleHelper;
import net.createmod.catnip.render.FluidRenderHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;

@SuppressWarnings("UnstableApiUsage")
public class ExpandedFluidRenderer {
    public static VertexConsumer getFluidBuilder(MultiBufferSource buffer) {
        return FluidRenderHelper.getFluidBuilder(buffer);
    }

    public static void renderFluidStream(FluidStack fluidStack, Direction direction, float radius, float progress, float centerOffset,
                                         boolean inbound, MultiBufferSource buffer, PoseStack ms, int light) {
        renderFluidStream(fluidStack, direction, radius, progress, centerOffset, inbound, getFluidBuilder(buffer), ms, light);
    }

    public static void renderFluidStream(FluidStack fluidStack, Direction direction, float radius, float progress, float centerOffset,
                                         boolean inbound, VertexConsumer builder, PoseStack ms, int light) {
        var fluid = fluidStack.getFluid();
        var clientFluid = com.simibubi.create.foundation.client.extensions.IClientFluidTypeExtensions.of(fluid);
        var fluidType = fluid.getFluidType();

        TextureAtlasSprite flowTexture = Minecraft.getInstance()
                .getTextureAtlas(net.minecraft.world.inventory.InventoryMenu.BLOCK_ATLAS)
                .apply(clientFluid.getFlowingTexture(fluidStack));
        TextureAtlasSprite stillTexture = Minecraft.getInstance()
                .getTextureAtlas(net.minecraft.world.inventory.InventoryMenu.BLOCK_ATLAS)
                .apply(clientFluid.getStillTexture(fluidStack));

        int color = clientFluid.getTintColor(fluidStack);
        int blockLightIn = (light >> 4) & 0xF;
        int luminosity = Math.max(blockLightIn, fluidType.getLightLevel(fluidStack));
        light = (light & 0xF00000) | luminosity << 4;

        if (inbound)
            direction = direction.getOpposite();

        var msr = TransformStack.of(ms);
        ms.pushPose();
        msr.center()
                .rotateYDegrees(AngleHelper.horizontalAngle(direction))
                .rotateXDegrees(direction == Direction.UP ? 180 : direction == Direction.DOWN ? 0 : 270)
                .uncenter();
        ms.translate(.5, 0, .5);

        float h = radius;
        float hMin = -radius;
        float hMax = radius;
        float y = inbound ? 1 : (.5f + centerOffset);
        float yMin = y - Mth.clamp(progress * (.5f + centerOffset), 0, 1);
        float yMax = y;

        for (int i = 0; i < 4; i++) {
            ms.pushPose();
            FluidRenderer.renderFlowingTiledFace(Direction.SOUTH, hMin, yMin, hMax, yMax, h, builder, ms, light, color, flowTexture);
            ms.popPose();
            msr.rotateYDegrees(90);
        }

        if (progress != 1)
            FluidRenderHelper.renderStillTiledFace(Direction.DOWN, hMin, hMin, hMax, hMax, yMin, builder, ms, light, color, stillTexture);

        ms.popPose();
    }
}
