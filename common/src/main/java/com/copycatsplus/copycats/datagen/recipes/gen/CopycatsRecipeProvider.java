package com.copycatsplus.copycats.datagen.recipes.gen;

import com.copycatsplus.copycats.Copycats;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.CachedOutput;
import net.minecraft.data.PackOutput;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.data.recipes.RecipeProvider;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

import static com.copycatsplus.copycats.datagen.recipes.gen.GeneratedRecipeBuilder.GeneratedRecipe;

public abstract class CopycatsRecipeProvider extends RecipeProvider {

    protected static final List<GeneratedRecipe> all = new ArrayList<>();

    /**
     * The provider that is currently generating. The loaders write their recipes through the
     * {@link RecipeOutput} they are handed, but some of them (Fabric) have to write the recipes
     * themselves to be able to attach the resource conditions to them. They need the output folder,
     * the cache and the registries of the running provider to do so.
     */
    private static CopycatsRecipeProvider current;

    private final PackOutput packOutput;
    private final List<CompletableFuture<?>> pendingWrites = new ArrayList<>();

    private CachedOutput cache;
    private HolderLookup.Provider registries;

    public CopycatsRecipeProvider(PackOutput output, CompletableFuture<HolderLookup.Provider> registries) {
        super(output, registries);
        this.packOutput = output;
    }

    public static GeneratedRecipe register(GeneratedRecipe recipe) {
        all.add(recipe);
        return recipe;
    }

    public static CopycatsRecipeProvider getCurrent() {
        return current;
    }

    @Override
    public void buildRecipes(@NotNull RecipeOutput output) {
        all.forEach(recipe -> recipe.register(output));
        Copycats.LOGGER.info("{} registered {} recipe{}", getName(), all.size(), all.size() == 1 ? "" : "s");
    }

    /**
     * Captures the cache and the registries of the running data generation, so that the loaders can
     * write additional files (like the recipes carrying resource conditions) next to the ones the
     * vanilla recipe provider writes.
     */
    @Override
    public CompletableFuture<?> run(CachedOutput cache, HolderLookup.Provider registries) {
        this.cache = cache;
        this.registries = registries;
        current = this;

        CompletableFuture<?> result = super.run(cache, registries);
        // The recipes are built synchronously, so every write is registered by now.
        return CompletableFuture.allOf(result, CompletableFuture.allOf(pendingWrites.toArray(new CompletableFuture<?>[0])));
    }

    public PackOutput getPackOutput() {
        return packOutput;
    }

    public CachedOutput getCache() {
        return cache;
    }

    public HolderLookup.Provider getRegistries() {
        return registries;
    }

    public void addPendingWrite(CompletableFuture<?> write) {
        pendingWrites.add(write);
    }
}
