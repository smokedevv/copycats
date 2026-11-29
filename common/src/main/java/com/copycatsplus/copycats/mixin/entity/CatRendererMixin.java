package com.copycatsplus.copycats.mixin.entity;

import com.copycatsplus.copycats.foundation.copycat.CopycatCatTextures;
import com.copycatsplus.copycats.foundation.copycat.ICopycatCat;
import net.minecraft.client.renderer.entity.CatRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.animal.Cat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Draws a copycat cat with the texture of the material it carries instead of the fixed texture of
 * the copycat variant.
 */
@Mixin(CatRenderer.class)
public class CatRendererMixin {

    @Inject(
            at = @At("RETURN"),
            method = "getTextureLocation(Lnet/minecraft/world/entity/animal/Cat;)Lnet/minecraft/resources/ResourceLocation;",
            cancellable = true
    )
    private void copycats$getCopycatTexture(Cat cat, CallbackInfoReturnable<ResourceLocation> cir) {
        if (!(cat instanceof ICopycatCat copycatCat)) {
            return;
        }
        if (copycatCat.getCopycatMaterial().isEmpty()) {
            return;
        }
        ResourceLocation texture = CopycatCatTextures.getTexture(copycatCat.getCopycatMaterial().get());
        if (texture != null) {
            cir.setReturnValue(texture);
        }
    }
}
