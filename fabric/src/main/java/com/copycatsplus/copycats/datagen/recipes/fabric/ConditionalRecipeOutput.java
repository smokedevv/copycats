package com.copycatsplus.copycats.datagen.recipes.fabric;

import com.copycatsplus.copycats.datagen.recipes.gen.CopycatsRecipeProvider;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import net.minecraft.advancements.Advancement;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.DataProvider;
import net.minecraft.data.PackOutput;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.Recipe;

import java.util.List;

/**
 * Writes a recipe that is only available when the given features are enabled.
 * <p>
 * Fabric API checks the "fabric:load_conditions" of a resource before it is loaded, so the
 * conditions are written into the recipe json itself. This is the counterpart of the
 * "neoforge:conditions" the NeoForge loader uses.
 * <p>
 * The vanilla recipe provider writes the recipe json straight from the recipe codec, which leaves no
 * room for additional keys, so the recipe is encoded and written here instead.
 */
public class ConditionalRecipeOutput implements RecipeOutput {

    public static final String LOAD_CONDITIONS_KEY = "fabric:load_conditions";

    private final RecipeOutput inner;
    private final List<FeatureEnabledCondition> conditions;

    public ConditionalRecipeOutput(RecipeOutput inner, List<FeatureEnabledCondition> conditions) {
        this.inner = inner;
        this.conditions = conditions;
    }

    @Override
    public void accept(ResourceLocation id, Recipe<?> recipe, AdvancementHolder advancement) {
        CopycatsRecipeProvider provider = CopycatsRecipeProvider.getCurrent();
        HolderLookup.Provider registries = provider.getRegistries();

        JsonArray loadConditions = new JsonArray();
        for (FeatureEnabledCondition condition : conditions) {
            loadConditions.add(condition.toJson());
        }

        JsonElement encoded = Recipe.CODEC.encodeStart(registries.createSerializationContext(JsonOps.INSTANCE), recipe)
                .getOrThrow();
        JsonObject json = encoded.getAsJsonObject();
        json.add(LOAD_CONDITIONS_KEY, loadConditions.deepCopy());

        PackOutput.PathProvider recipePath = provider.getPackOutput().createRegistryElementsPathProvider(Registries.RECIPE);
        provider.addPendingWrite(DataProvider.saveStable(provider.getCache(), json, recipePath.json(id)));

        if (advancement != null) {
            // The advancement of a recipe that is not loaded would stay in the recipe book and could
            // never be unlocked, so it carries the same conditions as the recipe itself. This is the
            // counterpart of the "neoforge:conditions" NeoForge writes into the advancement.
            JsonElement advancementJson = Advancement.CODEC
                    .encodeStart(registries.createSerializationContext(JsonOps.INSTANCE), advancement.value())
                    .getOrThrow();
            JsonObject advancementObject = advancementJson.getAsJsonObject();
            advancementObject.add(LOAD_CONDITIONS_KEY, loadConditions.deepCopy());

            PackOutput.PathProvider advancementPath = provider.getPackOutput().createRegistryElementsPathProvider(Registries.ADVANCEMENT);
            provider.addPendingWrite(DataProvider.saveStable(provider.getCache(), advancementObject, advancementPath.json(advancement.id())));
        }
    }

    @Override
    public Advancement.Builder advancement() {
        return inner.advancement();
    }
}
