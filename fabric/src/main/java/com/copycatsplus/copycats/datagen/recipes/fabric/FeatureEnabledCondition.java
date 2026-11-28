package com.copycatsplus.copycats.datagen.recipes.fabric;

import com.copycatsplus.copycats.Copycats;
import com.copycatsplus.copycats.config.FeatureToggle;
import com.google.gson.JsonObject;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.fabricmc.fabric.api.resource.conditions.v1.ResourceCondition;
import net.fabricmc.fabric.api.resource.conditions.v1.ResourceConditionType;
import net.fabricmc.fabric.api.resource.conditions.v1.ResourceConditions;
import net.minecraft.resources.ResourceLocation;

public class FeatureEnabledCondition implements ResourceCondition {
    public static final ResourceLocation ID = Copycats.asResource("feature_enabled");
    public static final MapCodec<FeatureEnabledCondition> CODEC = RecordCodecBuilder.mapCodec(instance ->
            instance.group(
                    ResourceLocation.CODEC.fieldOf("feature").forGetter(c -> c.feature),
                    Codec.BOOL.fieldOf("invert").forGetter(c -> c.invert)
            ).apply(instance, FeatureEnabledCondition::new)
    );
    public static final ResourceConditionType<FeatureEnabledCondition> TYPE = ResourceConditionType.create(ID, CODEC);

    private final ResourceLocation feature;
    private final boolean invert;

    public FeatureEnabledCondition(ResourceLocation feature, boolean invert) {
        this.feature = feature;
        this.invert = invert;
    }

    public FeatureEnabledCondition(ResourceLocation feature) {
        this(feature, false);
    }

    @Override
    public ResourceConditionType<?> getType() {
        return TYPE;
    }

    /**
     * Serializes the condition the way Fabric API's resource conditions expect it, so that it can be
     * written into the "fabric:load_conditions" array of a resource.
     * <p>
     * The condition type is written by the {@link ResourceCondition#CODEC} of Fabric API, which uses
     * the "condition" discriminator instead of the "type" one the NeoForge conditions use.
     */
    public JsonObject toJson() {
        return ResourceCondition.CODEC.encodeStart(JsonOps.INSTANCE, this).getOrThrow().getAsJsonObject();
    }

    @Override
    public boolean test(@org.jetbrains.annotations.Nullable net.minecraft.core.HolderLookup.Provider registryLookup) {
        return FeatureToggle.isEnabled(feature) != invert;
    }

    public static void register() {
        ResourceConditions.register(TYPE);
    }
}
