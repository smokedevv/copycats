package com.copycatsplus.copycats.foundation.copycat;

import com.copycatsplus.copycats.mixin.texture.SpriteContentsAccessor;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Builds the texture of a copycat cat out of the texture of the material the cat carries.
 * <p>
 * The material is laid onto the cat the same way a copycat block lays it onto its faces: every face
 * of the cat model gets the texture of the matching side of the material block, one texel of the cat
 * is one sixteenth of the material texture (the same scale blocks use), and the texture is turned so
 * that "up" on the material is "up" in the world on every side face. That keeps planks, logs, bricks
 * and every other directional texture straight on the cat instead of stretched or turned sideways.
 * <p>
 * The greys of the artwork are kept as the shading of the material, which keeps the stripes and the
 * face of the copy cat readable.
 */
public final class CopycatCatTextures {

    private static final int CAT_TEXTURE_WIDTH = 64;
    private static final int CAT_TEXTURE_HEIGHT = 32;
    /**
     * A block face is 16 texels wide, so 16 texels of the cat cover the whole material texture.
     */
    private static final int BLOCK_TEXELS = 16;
    /**
     * Upper bound for the resolution multiplier, so huge resource pack textures do not create huge
     * cat textures.
     */
    private static final int MAX_SCALE = 8;

    private static final ResourceLocation COPYCAT_CAT_TEXTURE =
            ResourceLocation.fromNamespaceAndPath("copycats", "textures/entity/cat/copy_cat.png");
    private static final Map<BlockState, GeneratedTexture> CACHE = new HashMap<>();

    /**
     * The darkest grey of the artwork is drawn with this brightness of the material.
     */
    private static final double MIN_SHADE = 0.8;
    /**
     * The lightest grey of the artwork is drawn with this brightness of the material.
     */
    private static final double MAX_SHADE = 1.0;

    /**
     * Faces of the vanilla cat model (see {@code OcelotModel#createBodyMesh}) on the 64x32 sheet.
     */
    private static final List<Face> FACES = buildFaces();

    private static int generatedTextures = 0;

    private CopycatCatTextures() {
    }

    /**
     * Releases all generated cat textures and clears the cache (called on resource reload / disconnect).
     */
    public static void clearCache() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft != null && minecraft.getTextureManager() != null) {
            for (GeneratedTexture cached : CACHE.values()) {
                if (cached.id != null) {
                    minecraft.getTextureManager().release(cached.id);
                }
            }
        }
        CACHE.clear();
    }

    /**
     * @param material the material the cat carries
     * @return the texture to draw the cat with, or null if the material has no readable texture
     */
    public static ResourceLocation getTexture(BlockState material) {
        Minecraft minecraft = Minecraft.getInstance();
        TextureAtlasSprite particle = minecraft.getModelManager().getBlockModelShaper().getParticleIcon(material);

        GeneratedTexture cached = CACHE.get(material);
        if (cached != null) {
            // A resource reload stitches new sprites, the texture has to be built again then.
            if (cached.particle == particle) {
                if (cached.id == null) {
                    return null;
                }
                if (minecraft.getTextureManager().getTexture(cached.id, null) == cached.texture) {
                    return cached.id;
                }
            }
            if (cached.id != null) {
                minecraft.getTextureManager().release(cached.id);
            }
            CACHE.remove(material);
        }

        NativeImage art = null;
        List<NativeImage> owned = new ArrayList<>();
        NativeImage composed = null;
        boolean transferredToTexture = false;
        try {
            art = read(COPYCAT_CAT_TEXTURE);
            if (art == null) {
                CACHE.put(material, new GeneratedTexture(null, null, particle));
                return null;
            }

            Map<Direction, MaterialFace> sides = new EnumMap<>(Direction.class);
            MaterialFace fallback = materialFace(particle, -1, owned);
            if (fallback == null) {
                CACHE.put(material, new GeneratedTexture(null, null, particle));
                return null;
            }
            BakedModel model = minecraft.getModelManager().getBlockModelShaper().getBlockModel(material);
            for (Direction direction : Direction.values()) {
                MaterialFace face = sideOf(minecraft, model, material, direction, owned);
                sides.put(direction, face != null ? face : fallback);
            }

            int scale = 1;
            for (MaterialFace face : sides.values()) {
                scale = Math.max(scale, Math.round(face.width / (float) BLOCK_TEXELS));
            }
            scale = Math.min(scale, MAX_SCALE);

            composed = compose(art, sides, fallback, scale);
            DynamicTexture texture = new DynamicTexture(composed);
            transferredToTexture = true;

            ResourceLocation spriteId = particle.contents().name();
            ResourceLocation id = ResourceLocation.fromNamespaceAndPath("copycats", "dynamic/cat/" + sanitize(spriteId) + "_" + generatedTextures++);
            minecraft.getTextureManager().register(id, texture);
            CACHE.put(material, new GeneratedTexture(id, texture, particle));
            return id;
        } catch (RuntimeException e) {
            CACHE.put(material, new GeneratedTexture(null, null, particle));
            return null;
        } finally {
            close(art);
            owned.forEach(CopycatCatTextures::close);
            if (!transferredToTexture) {
                close(composed);
            }
        }
    }

    // region material

    /**
     * The texture of one side of the material block, taken from the very quads the block is drawn with.
     */
    private static MaterialFace sideOf(Minecraft minecraft, BakedModel model, BlockState material, Direction direction, List<NativeImage> owned) {
        try {
            RandomSource random = RandomSource.create(42L);
            List<BakedQuad> quads = model.getQuads(material, direction, random);
            BakedQuad quad = quads.isEmpty() ? null : quads.get(0);
            if (quad == null) {
                random = RandomSource.create(42L);
                for (BakedQuad unculled : model.getQuads(material, null, random)) {
                    if (unculled.getDirection() == direction) {
                        quad = unculled;
                        break;
                    }
                }
            }
            if (quad == null) {
                return null;
            }
            int tint = -1;
            if (quad.isTinted()) {
                tint = minecraft.getBlockColors().getColor(material, null, null, quad.getTintIndex());
            }
            return materialFace(quad.getSprite(), tint, owned);
        } catch (RuntimeException e) {
            return null;
        }
    }

    /**
     * The first frame of the sprite, with the very same pixels the game draws the blocks with.
     */
    private static MaterialFace materialFace(TextureAtlasSprite sprite, int tint, List<NativeImage> owned) {
        NativeImage image = null;
        NativeImage[] byMipLevel = ((SpriteContentsAccessor) sprite.contents()).copycats$getByMipLevel();
        if (byMipLevel != null && byMipLevel.length > 0 && byMipLevel[0] != null) {
            image = byMipLevel[0];
        } else {
            image = read(textureFile(sprite.contents().name()));
            if (image != null) {
                owned.add(image);
            }
        }
        if (image == null) {
            return null;
        }
        // Animated textures keep every frame in one image, the frame size is the size of the sprite.
        int width = Math.min(sprite.contents().width(), image.getWidth());
        int height = Math.min(sprite.contents().height(), image.getHeight());
        if (width <= 0 || height <= 0) {
            return null;
        }
        return new MaterialFace(image, width, height, tint, averageColor(image, width, height));
    }

    /**
     * The average of the opaque pixels, used where the material is see-through (leaves, glass...).
     */
    private static int averageColor(NativeImage image, int width, int height) {
        long red = 0, green = 0, blue = 0, count = 0;
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int pixel = image.getPixelRGBA(x, y);
                if (alpha(pixel) < 128) {
                    continue;
                }
                red += red(pixel);
                green += green(pixel);
                blue += blue(pixel);
                count++;
            }
        }
        if (count == 0) {
            return abgr(128, 128, 128);
        }
        return abgr((int) (red / count), (int) (green / count), (int) (blue / count));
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

    // endregion

    // region composing

    /**
     * Lays the material onto every face of the cat and shades it with the greys of the artwork.
     */
    private static NativeImage compose(NativeImage art, Map<Direction, MaterialFace> sides, MaterialFace fallback, int scale) {
        double[] shade = buildShadeMap(art);
        Face[] faceAt = new Face[CAT_TEXTURE_WIDTH * CAT_TEXTURE_HEIGHT];
        for (Face face : FACES) {
            for (int y = face.y; y < face.y + face.height; y++) {
                for (int x = face.x; x < face.x + face.width; x++) {
                    if (x < CAT_TEXTURE_WIDTH && y < CAT_TEXTURE_HEIGHT) {
                        faceAt[y * CAT_TEXTURE_WIDTH + x] = face;
                    }
                }
            }
        }

        int width = CAT_TEXTURE_WIDTH * scale;
        int height = CAT_TEXTURE_HEIGHT * scale;
        NativeImage result = new NativeImage(width, height, false);

        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int catIndex = (y / scale) * CAT_TEXTURE_WIDTH + (x / scale);
                Face face = faceAt[catIndex];

                MaterialFace material;
                double u;
                double v;
                if (face == null) {
                    // Not part of the model, never drawn.
                    material = fallback;
                    u = (x + 0.5) / scale;
                    v = (y + 0.5) / scale;
                } else {
                    material = sides.get(face.side);
                    // The point of the model this texel lies on, in block pixels.
                    double s = (x - face.x * scale + 0.5) / scale;
                    double t = (y - face.y * scale + 0.5) / scale;
                    double px = face.origin[0] + face.alongU[0] * s + face.alongV[0] * t;
                    double py = face.origin[1] + face.alongU[1] * s + face.alongV[1] * t;
                    double pz = face.origin[2] + face.alongU[2] * s + face.alongV[2] * t;
                    // The same UV a block model element gets from its position (BlockElement#uvsByFace).
                    switch (face.side) {
                        case DOWN -> {
                            u = px;
                            v = BLOCK_TEXELS - pz;
                        }
                        case UP -> {
                            u = px;
                            v = pz;
                        }
                        case NORTH -> {
                            u = BLOCK_TEXELS - px;
                            v = BLOCK_TEXELS - py;
                        }
                        case SOUTH -> {
                            u = px;
                            v = BLOCK_TEXELS - py;
                        }
                        case WEST -> {
                            u = pz;
                            v = BLOCK_TEXELS - py;
                        }
                        default -> {
                            u = BLOCK_TEXELS - pz;
                            v = BLOCK_TEXELS - py;
                        }
                    }
                }

                // A tiny nudge keeps texels that sit exactly on a pixel edge on the same side every time.
                double wrappedU = floorMod(u + 0.001, BLOCK_TEXELS);
                double wrappedV = floorMod(v + 0.001, BLOCK_TEXELS);
                int materialX = Math.min(material.width - 1, (int) (wrappedU * material.width / BLOCK_TEXELS));
                int materialY = Math.min(material.height - 1, (int) (wrappedV * material.height / BLOCK_TEXELS));
                int pixel = material.image.getPixelRGBA(materialX, materialY);
                if (alpha(pixel) < 128) {
                    pixel = material.average;
                }

                int red = red(pixel);
                int green = green(pixel);
                int blue = blue(pixel);
                if (material.tint != -1) {
                    red = red * ((material.tint >> 16) & 0xFF) / 255;
                    green = green * ((material.tint >> 8) & 0xFF) / 255;
                    blue = blue * (material.tint & 0xFF) / 255;
                }

                double shadeValue = shade[catIndex];
                result.setPixelRGBA(x, y, abgr(scale(red, shadeValue), scale(green, shadeValue), scale(blue, shadeValue)));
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

        int artWidth = art.getWidth();
        int artHeight = art.getHeight();
        for (int y = 0; y < CAT_TEXTURE_HEIGHT; y++) {
            for (int x = 0; x < CAT_TEXTURE_WIDTH; x++) {
                int artX = Math.min(artWidth - 1, x * artWidth / CAT_TEXTURE_WIDTH);
                int artY = Math.min(artHeight - 1, y * artHeight / CAT_TEXTURE_HEIGHT);
                int rgba = art.getPixelRGBA(artX, artY);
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
        if (tail == 0) {
            java.util.Arrays.fill(shade, MAX_SHADE);
            return;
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

    // endregion

    // region cat model

    private static List<Face> buildFaces() {
        List<Face> faces = new ArrayList<>();
        // The parts and boxes of OcelotModel#createBodyMesh, in the standing pose.
        // head
        addBox(faces, 0, 0, 0, 15, -9, 0, -2.5, -2, -3, 5, 4, 5);
        // nose
        addBox(faces, 0, 24, 0, 15, -9, 0, -1.5, 0, -4, 3, 2, 2);
        // ears
        addBox(faces, 0, 10, 0, 15, -9, 0, -2, -3, 0, 1, 1, 2);
        addBox(faces, 6, 10, 0, 15, -9, 0, 1, -3, 0, 1, 1, 2);
        // body, turned forward by 90 degrees so it lies along the cat
        addBox(faces, 20, 0, 0, 12, -10, Math.PI / 2, -2, 3, -8, 4, 16, 6);
        // tail, taken as hanging straight
        addBox(faces, 0, 15, 0, 15, 8, 0, -0.5, 0, 0, 1, 8, 1);
        addBox(faces, 4, 15, 0, 20, 14, 0, -0.5, 0, 0, 1, 8, 1);
        // hind legs (both legs share the texture, the left one is used)
        addBox(faces, 8, 13, 1.1, 18, 5, 0, -1, 0, 1, 2, 6, 2);
        // front legs
        addBox(faces, 40, 0, 1.2, 14.1, -5, 0, -1, 0, 0, 2, 10, 2);
        return faces;
    }

    /**
     * Adds the six faces of a model box laid out with the standard box UV of {@code ModelPart.Cube}.
     * <p>
     * Every face remembers where it sits in space, so the material can be read off it the same way a
     * block model element reads its texture off its position: the texture lines up across the edges
     * of the faces and "up" on the material is "up" in the world.
     * <p>
     * Space is measured in block pixels as if the cat stood inside a block facing north: the middle of
     * the cat is at x = 8, the ground at y = 0 and the body runs from z = 0 to z = 16.
     *
     * @param u       texture offset of the box
     * @param v       texture offset of the box
     * @param partX   pivot of the model part
     * @param partY   pivot of the model part
     * @param partZ   pivot of the model part
     * @param xRot    rotation of the model part around X
     * @param x0      corner of the box inside the part
     * @param y0      corner of the box inside the part
     * @param z0      corner of the box inside the part
     * @param w       size of the box
     * @param h       size of the box
     * @param d       size of the box
     */
    private static void addBox(List<Face> faces, int u, int v,
                               double partX, double partY, double partZ, double xRot,
                               double x0, double y0, double z0, int w, int h, int d) {
        Part part = new Part(partX, partY, partZ, xRot);
        double x1 = x0 + w;
        double y1 = y0 + h;
        double z1 = z0 + d;
        // rectangles and the way their texture runs over the box, as set up by ModelPart.Polygon
        faces.add(part.face(u + d, v, w, d, new double[]{x0, y0, z1}, new double[]{1, 0, 0}, new double[]{0, 0, -1}, new double[]{0, -1, 0}));
        faces.add(part.face(u + d + w, v, w, d, new double[]{x0, y1, z1}, new double[]{1, 0, 0}, new double[]{0, 0, -1}, new double[]{0, 1, 0}));
        faces.add(part.face(u, v + d, d, h, new double[]{x0, y0, z1}, new double[]{0, 0, -1}, new double[]{0, 1, 0}, new double[]{-1, 0, 0}));
        faces.add(part.face(u + d, v + d, w, h, new double[]{x0, y0, z0}, new double[]{1, 0, 0}, new double[]{0, 1, 0}, new double[]{0, 0, -1}));
        faces.add(part.face(u + d + w, v + d, d, h, new double[]{x1, y0, z0}, new double[]{0, 0, 1}, new double[]{0, 1, 0}, new double[]{1, 0, 0}));
        faces.add(part.face(u + d + w + d, v + d, w, h, new double[]{x1, y0, z1}, new double[]{-1, 0, 0}, new double[]{0, 1, 0}, new double[]{0, 0, 1}));
    }

    private record Part(double x, double y, double z, double xRot) {

        /**
         * Places a face of a box of this part into block space.
         */
        Face face(int textureX, int textureY, int width, int height, double[] corner, double[] alongU, double[] alongV, double[] normal) {
            double[] origin = toBlock(add(rotate(corner), new double[]{x, y, z}));
            double[] worldU = flip(rotate(alongU));
            double[] worldV = flip(rotate(alongV));
            double[] worldNormal = flip(rotate(normal));
            return new Face(textureX, textureY, width, height, direction(worldNormal), origin, worldU, worldV);
        }

        private double[] rotate(double[] vector) {
            double cos = Math.cos(xRot);
            double sin = Math.sin(xRot);
            return new double[]{vector[0], vector[1] * cos - vector[2] * sin, vector[1] * sin + vector[2] * cos};
        }

        private static double[] add(double[] a, double[] b) {
            return new double[]{a[0] + b[0], a[1] + b[1], a[2] + b[2]};
        }

        /**
         * Entity models are drawn upside down and mirrored on X.
         */
        private static double[] flip(double[] vector) {
            return new double[]{-vector[0], -vector[1], vector[2]};
        }

        private static double[] toBlock(double[] point) {
            return new double[]{8 - point[0], 24 - point[1], point[2] + 7};
        }

        private static Direction direction(double[] normal) {
            double ax = Math.abs(normal[0]);
            double ay = Math.abs(normal[1]);
            double az = Math.abs(normal[2]);
            if (ay >= ax && ay >= az) {
                return normal[1] > 0 ? Direction.UP : Direction.DOWN;
            }
            if (ax >= az) {
                return normal[0] > 0 ? Direction.EAST : Direction.WEST;
            }
            return normal[2] > 0 ? Direction.SOUTH : Direction.NORTH;
        }
    }

    // endregion

    // region pixels (NativeImage stores pixels as ABGR)

    private static int alpha(int abgr) {
        return (abgr >>> 24) & 0xFF;
    }

    private static int red(int abgr) {
        return abgr & 0xFF;
    }

    private static int green(int abgr) {
        return (abgr >>> 8) & 0xFF;
    }

    private static int blue(int abgr) {
        return (abgr >>> 16) & 0xFF;
    }

    private static int abgr(int red, int green, int blue) {
        return 0xFF000000 | (blue << 16) | (green << 8) | red;
    }

    private static double luminance(int abgr) {
        return (0.2126 * red(abgr) + 0.7152 * green(abgr) + 0.0722 * blue(abgr)) / 255.0;
    }

    private static int scale(int channel, double shade) {
        int value = (int) Math.round(channel * shade);
        return Math.max(0, Math.min(255, value));
    }

    // endregion

    private static String sanitize(ResourceLocation id) {
        return (id.getNamespace() + "_" + id.getPath()).replaceAll("[^a-z0-9_]", "_");
    }

    private static void close(NativeImage image) {
        if (image != null) {
            image.close();
        }
    }

    private static double floorMod(double value, double modulus) {
        double result = value % modulus;
        return result < 0 ? result + modulus : result;
    }

    /**
     * A face of the cat model: its rectangle on the cat texture, the side of the material it shows,
     * and where it lies in block space (the corner of the rectangle and the steps along its texture).
     */
    private record Face(int x, int y, int width, int height, Direction side, double[] origin, double[] alongU, double[] alongV) {
    }

    private record MaterialFace(NativeImage image, int width, int height, int tint, int average) {
    }

    private record GeneratedTexture(ResourceLocation id, DynamicTexture texture, TextureAtlasSprite particle) {
    }
}
