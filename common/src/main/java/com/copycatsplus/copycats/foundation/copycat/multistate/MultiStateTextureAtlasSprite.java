package com.copycatsplus.copycats.foundation.copycat.multistate;

import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import org.jetbrains.annotations.ApiStatus;

/**
 * A hack to pass the currently rendering property to the block color provider.
 */
@ApiStatus.Internal
public class MultiStateTextureAtlasSprite extends TextureAtlasSprite {
    private final String property;

    public MultiStateTextureAtlasSprite(String property, TextureAtlasSprite wrapped) {
        super(wrapped.atlasLocation(), wrapped.contents(), computeAtlasWidth(wrapped), computeAtlasHeight(wrapped), wrapped.getX(), wrapped.getY());
        this.property = property;
    }

    private static int computeAtlasWidth(TextureAtlasSprite wrapped) {
        float du = wrapped.getU1() - wrapped.getU0();
        return du > 0f ? Math.max(1, Math.round(wrapped.contents().width() / du)) : Math.max(1, wrapped.contents().width());
    }

    private static int computeAtlasHeight(TextureAtlasSprite wrapped) {
        float dv = wrapped.getV1() - wrapped.getV0();
        return dv > 0f ? Math.max(1, Math.round(wrapped.contents().height() / dv)) : Math.max(1, wrapped.contents().height());
    }

    public String getProperty() {
        return property;
    }
}
