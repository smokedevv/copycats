package com.copycatsplus.copycats.foundation.copycat;

import com.copycatsplus.copycats.mixin.texture.SpriteContentsAccessor;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.world.level.block.state.BlockState;

import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Builds the texture of a copycat cat out of the texture of the material the cat carries.
 * <p>
 * The cat texture is a 64x32 sheet that draws the cat as a set of panels. The material is drawn over
 * that sheet the same way a copycat block draws the texture of its material over the faces of the
 * block: the shape of the cat comes from its model and the material covers every face of it, so the
 * cat does not turn transparent where the artwork has holes in it.
 * <p>
 * The texture of the material is taken out of the block atlas, which means the cat is drawn with the
 * very same pixels the game draws the blocks of that material with.
 * <p>
 * The greys of the artwork are kept as the shading of the material, which keeps the stripes and the
 * face of the copy cat readable.
 */
public final class CopycatCatTextures {

    private static final int CAT_TEXTURE_WIDTH = 64;
    private static final int CAT_TEXTURE_HEIGHT = 32;
    private static final ResourceLocation COPYCAT_CAT_TEXTURE =
            ResourceLocation.fromNamespaceAndPath("copycats", "textures/entity/cat/copy_cat.png");
    private static final Map<String, GeneratedTexture> CACHE = new HashMap<>();

    /**
     * The darkest grey of the artwork is drawn with this brightness of the material.
     */
    private static final double MIN_SHADE = 0.55;
    /**
     * The lightest grey of the artwork is drawn with this brightness of the material.
     */
    private static final double MAX_SHADE = 1.0;

    private static int generatedTextures = 0;

    private CopycatCatTextures() {
    }

    /**
     * @param material the material the cat carries
     * @return the texture to draw the cat with, or null if the material has no readable texture
     */
    public static ResourceLocation getTexture(BlockState material) {
        Minecraft minecraft = Minecraft.getInstance();
        TextureAtlasSprite sprite = minecraft.getModelManager().getBlockModelShaper().getParticleIcon(material);
        ResourceLocation spriteId = sprite.contents().name();

        GeneratedTexture cached = CACHE.get(spriteId.toString());
        if (cached != null && minecraft.getTextureManager().getTexture(cached.id) == cached.texture) {
            return cached.id;
        }

        NativeImage art = read(COPYCAT_CAT_TEXTURE);
        NativeImage materialImage = spriteImage(sprite);
        if (art == null || materialImage == null) {
            close(art);
            return null;
        }

        NativeImage composed = compose(art, materialImage);
        close(art);

        DynamicTexture texture = new DynamicTexture(CAT_TEXTURE_WIDTH, CAT_TEXTURE_HEIGHT, false);
        // The dynamic texture takes over the image, it closes it when the texture is released.
        texture.setPixels(composed);
        texture.upload();

        ResourceLocation id = ResourceLocation.fromNamespaceAndPath("copycats", "dynamic/cat/" + sanitize(spriteId) + "_" + generatedTextures++);
        minecraft.getTextureManager().register(id, texture);
        CACHE.put(spriteId.toString(), new GeneratedTexture(id, texture));
        return id;
    }

    /**
     * The image of the sprite of the atlas, which holds the very same pixels the blocks of the
     * material are drawn with.
     */
    private static NativeImage spriteImage(TextureAtlasSprite sprite) {
        NativeImage[] byMipLevel = ((SpriteContentsAccessor) sprite.contents()).copycats$getByMipLevel();
        if (byMipLevel != null && byMipLevel.length > 0 && byMipLevel[0] != null) {
            return byMipLevel[0];
        }
        return read(textureFile(sprite.contents().name()));
    }

    /**
     * The material texture is a plain file on disk, the same file the block atlas is stitched from.
     * Its sprite is named {@code namespace:block/name}, which is the file
     * {@code assets/namespace/textures/block/name.png}.
     */
    private static ResourceLocation textureFile(ResourceLocation spriteId) {
        return ResourceLocation.fromNamespaceAndPath(spriteId.getNamespace(), "textures/" + spriteId.getPath() + ".png");
    }

    private static NativeImage read(ResourceLocation id) {
        try {
            Optional<Resource> resource = Minecraft.getInstance().getResourceManager().getResource(id);
            if (resource.isEmpty()) {
                return null;
            }
            try (InputStream stream = resource.get().open()) {
                return NativeImage.read(stream);
            }
        } catch (IOException e) {
            return null;
        }
    }

    /**
     * Draws the material over the artwork of the cat.
     * <p>
     * The greys of the artwork are the shading of the material. The artwork has holes in it, which
     * are filled with the shading of the artwork around them, so the material covers the whole cat
     * instead of leaving holes in its belly.
     */
    private static NativeImage compose(NativeImage art, NativeImage material) {
        double[] shade = buildShadeMap(art);
        NativeImage result = new NativeImage(CAT_TEXTURE_WIDTH, CAT_TEXTURE_HEIGHT, false);
        int materialWidth = material.getWidth();
        int materialHeight = material.getHeight();

        for (int y = 0; y < CAT_TEXTURE_HEIGHT; y++) {
            for (int x = 0; x < CAT_TEXTURE_WIDTH; x++) {
                double shadeValue = shade[y * CAT_TEXTURE_WIDTH + x];
                int materialX = x * materialWidth / CAT_TEXTURE_WIDTH;
                int materialY = y * materialHeight / CAT_TEXTURE_HEIGHT;
                int materialPixel = material.getPixelRGBA(materialX, materialY);

                int red = scale((materialPixel >>> 16) & 0xFF, shadeValue);
                int green = scale((materialPixel >>> 8) & 0xFF, shadeValue);
                int blue = scale(materialPixel & 0xFF, shadeValue);
                result.setPixelRGBA(x, y, 0xFF000000 | (red << 16) | (green << 8) | blue);
            }
        }
        return result;
    }

    /**
     * Turns the greys of the artwork into the brightness the material is drawn with.
     * <p>
     * The holes of the artwork are filled with the brightness of the artwork closest to them.
     */
    private static double[] buildShadeMap(NativeImage art) {
        int size = CAT_TEXTURE_WIDTH * CAT_TEXTURE_HEIGHT;
        double[] luminance = new double[size];
        boolean[] solid = new boolean[size];
        double minLuminance = 1.0;
        double maxLuminance = 0.0;

        for (int y = 0; y < CAT_TEXTURE_HEIGHT; y++) {
            for (int x = 0; x < CAT_TEXTURE_WIDTH; x++) {
                int rgba = art.getPixelRGBA(x, y);
                if (alpha(rgba) == 0) {
                    continue;
                }
                int index = y * CAT_TEXTURE_WIDTH + x;
                luminance[index] = luminance(rgba);
                solid[index] = true;
                minLuminance = Math.min(minLuminance, luminance[index]);
                maxLuminance = Math.max(maxLuminance, luminance[index]);
            }
        }

        double span = Math.max(maxLuminance - minLuminance, 0.0001);
        double[] shade = new double[size];
        for (int index = 0; index < size; index++) {
            if (solid[index]) {
                shade[index] = MIN_SHADE + (MAX_SHADE - MIN_SHADE) * (luminance[index] - minLuminance) / span;
            }
        }

        fillHoles(shade, solid);
        return shade;
    }

    /**
     * Fills every hole of the artwork with the brightness of the artwork closest to it.
     */
    private static void fillHoles(double[] shade, boolean[] solid) {
        int size = shade.length;
        boolean[] filled = new boolean[size];
        int[] queue = new int[size];
        int head = 0;
        int tail = 0;

        for (int index = 0; index < size; index++) {
            if (solid[index]) {
                filled[index] = true;
                queue[tail++] = index;
            }
        }

        while (head < tail) {
            int index = queue[head++];
            int x = index % CAT_TEXTURE_WIDTH;
            int y = index / CAT_TEXTURE_WIDTH;
            double shadeValue = shade[index];

            if (x > 0 && !filled[index - 1]) {
                filled[index - 1] = true;
                shade[index - 1] = shadeValue;
                queue[tail++] = index - 1;
            }
            if (x < CAT_TEXTURE_WIDTH - 1 && !filled[index + 1]) {
                filled[index + 1] = true;
                shade[index + 1] = shadeValue;
                queue[tail++] = index + 1;
            }
            if (y > 0 && !filled[index - CAT_TEXTURE_WIDTH]) {
                filled[index - CAT_TEXTURE_WIDTH] = true;
                shade[index - CAT_TEXTURE_WIDTH] = shadeValue;
                queue[tail++] = index - CAT_TEXTURE_WIDTH;
            }
            if (y < CAT_TEXTURE_HEIGHT - 1 && !filled[index + CAT_TEXTURE_WIDTH]) {
                filled[index + CAT_TEXTURE_WIDTH] = true;
                shade[index + CAT_TEXTURE_WIDTH] = shadeValue;
                queue[tail++] = index + CAT_TEXTURE_WIDTH;
            }
        }
    }

    private static int alpha(int rgba) {
        return (rgba >>> 24) & 0xFF;
    }

    private static double luminance(int rgba) {
        int red = (rgba >>> 16) & 0xFF;
        int green = (rgba >>> 8) & 0xFF;
        int blue = rgba & 0xFF;
        return (0.2126 * red + 0.7152 * green + 0.0722 * blue) / 255.0;
    }

    private static int scale(int channel, double shade) {
        int value = (int) Math.round(channel * shade);
        return Math.max(0, Math.min(255, value));
    }

    private static String sanitize(ResourceLocation id) {
        return (id.getNamespace() + "_" + id.getPath()).replaceAll("[^a-z0-9_]", "_");
    }

    private static void close(NativeImage image) {
        if (image != null) {
            image.close();
        }
    }

    private record GeneratedTexture(ResourceLocation id, DynamicTexture texture) {
    }
}
