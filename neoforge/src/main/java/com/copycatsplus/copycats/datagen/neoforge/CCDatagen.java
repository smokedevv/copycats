package com.copycatsplus.copycats.datagen.neoforge;

import com.copycatsplus.copycats.Copycats;
import com.copycatsplus.copycats.foundation.tooltip.CopycatCharacteristics;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.simibubi.create.foundation.data.CreateRegistrate;
import com.simibubi.create.foundation.utility.FilesHelper;
import com.tterrag.registrate.providers.ProviderType;

import java.util.Map;
import java.util.function.BiConsumer;

/**
 * The data generation that only the upstream Registrate can do.
 * <p>
 * The Create Fabric fork ships a reduced Registrate whose {@code addDataGenerator} is a no-op, so
 * none of the blockstates, models, lang entries, loot tables and tags are generated on Fabric. The
 * Fabric module vendors the generated files instead and only generates the recipes, which carry the
 * Fabric resource conditions.
 */
public class CCDatagen {

    private static final CreateRegistrate REGISTRATE = Copycats.getRegistrate();

    protected static void addExtraRegistrateData() {
        CCTagGen.addGenerators();

        REGISTRATE.addDataGenerator(ProviderType.LANG, provider -> {
            BiConsumer<String, String> langConsumer = provider::add;

            provideDefaultLang("interface", langConsumer);
            provideDefaultLang("tags", langConsumer);
            provideDefaultLang("tooltips", langConsumer);
            provideCharacteristicsLang(langConsumer);
        });
    }

    private static void provideDefaultLang(String fileName, BiConsumer<String, String> consumer) {
        String path = "assets/copycats/lang/default/" + fileName + ".json";
        JsonElement jsonElement = FilesHelper.loadJsonResource(path);
        if (jsonElement == null) {
            throw new IllegalStateException(String.format("Could not find default lang file: %s", path));
        }
        JsonObject jsonObject = jsonElement.getAsJsonObject();
        for (Map.Entry<String, JsonElement> entry : jsonObject.entrySet()) {
            String key = entry.getKey();
            String value = entry.getValue().getAsString();
            consumer.accept(key, value);
        }
    }

    private static void provideCharacteristicsLang(BiConsumer<String, String> consumer) {
        for (CopycatCharacteristics characteristic : CopycatCharacteristics.all()) {
            consumer.accept(characteristic.getTitleKey(), characteristic.getTitle());
            consumer.accept(characteristic.getDescriptionKey(), characteristic.getDescription());
        }
    }
}
