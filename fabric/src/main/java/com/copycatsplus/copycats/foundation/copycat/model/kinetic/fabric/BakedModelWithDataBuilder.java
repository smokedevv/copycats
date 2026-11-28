package com.copycatsplus.copycats.foundation.copycat.model.kinetic.fabric;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.foundation.model.data.ModelData;
import com.simibubi.create.foundation.render.SbbVertexConsumer;
import net.createmod.catnip.render.ShadedBlockSbbBuilder;
import net.createmod.catnip.render.SuperByteBuffer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Bakes a copycat model into a Catnip {@link SuperByteBuffer}, which is what the copycat block entity
 * renderers draw.
 * <p>
 * The baking goes through Create's Fabric fork's {@code ModelBlockRenderer} extension, which threads the
 * copycat's {@link ModelData} (material, occlusion and connected texture data) into the vanilla
 * tessellation path. Without it the model would be tessellated with empty data and produce no quads.
 */
public final class BakedModelWithDataBuilder {
    private final BakedModel model;
    private BlockAndTintGetter renderWorld;
    private BlockState referenceState = Blocks.AIR.defaultBlockState();
    private PoseStack poseStack = new PoseStack();
    private BlockPos renderPos = BlockPos.ZERO;
    private ModelData data = ModelData.EMPTY;

    public BakedModelWithDataBuilder(BakedModel model) {
        this.model = model;
    }

    public BakedModelWithDataBuilder withRenderPos(BlockPos renderPos) {
        this.renderPos = renderPos;
        return this;
    }

    public BakedModelWithDataBuilder withRenderWorld(BlockAndTintGetter renderWorld) {
        this.renderWorld = renderWorld;
        return this;
    }

    public BakedModelWithDataBuilder withReferenceState(BlockState referenceState) {
        this.referenceState = referenceState;
        return this;
    }

    public BakedModelWithDataBuilder withPoseStack(PoseStack poseStack) {
        this.poseStack = poseStack;
        return this;
    }

    public BakedModelWithDataBuilder withData(ModelData data) {
        this.data = data;
        return this;
    }

    public SuperByteBuffer build() {
        BlockRenderDispatcher dispatcher = Minecraft.getInstance().getBlockRenderer();
        RandomSource random = RandomSource.createNewThreadLocalInstance();

        ShadedBlockSbbBuilder sbb = ShadedBlockSbbBuilder.create();
        SbbVertexConsumer consumer = new SbbVertexConsumer(sbb);
        consumer.begin();
        try {
            poseStack.pushPose();
            dispatcher.getModelRenderer().tesselateBlock(renderWorld, model, referenceState, renderPos, poseStack, consumer,
                    false, random, 42L, OverlayTexture.NO_OVERLAY, data, null);
            poseStack.popPose();
        } finally {
            consumer.release();
        }
        return sbb.end();
    }
}
