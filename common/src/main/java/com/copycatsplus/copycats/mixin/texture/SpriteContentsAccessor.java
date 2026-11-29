package com.copycatsplus.copycats.mixin.texture;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.renderer.texture.SpriteContents;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * Gives access to the image of a sprite of the block atlas.
 * <p>
 * The atlas keeps the image of every sprite it stitched, so a copycat can draw a material out of the
 * very same pixels the game draws the blocks of that material with.
 */
@Mixin(SpriteContents.class)
public interface SpriteContentsAccessor {

    @Accessor("byMipLevel")
    NativeImage[] copycats$getByMipLevel();
}
