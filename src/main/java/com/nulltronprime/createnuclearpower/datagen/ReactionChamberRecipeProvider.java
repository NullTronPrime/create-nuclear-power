package com.nulltronprime.createnuclearpower.datagen;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.nulltronprime.createnuclearpower.CreateNuclearPower;
import net.minecraft.data.CachedOutput;
import net.minecraft.data.DataProvider;
import net.minecraft.data.PackOutput;

import java.nio.file.Path;
import java.util.concurrent.CompletableFuture;

public class ReactionChamberRecipeProvider implements DataProvider {

    private final PackOutput output;

    public ReactionChamberRecipeProvider(PackOutput output) {
        this.output = output;
    }

    @Override
    public CompletableFuture<?> run(CachedOutput cache) {
        JsonObject json = new JsonObject();

        JsonObject itemInput = new JsonObject();
        itemInput.addProperty("item", "create_nuclear_power:uranium_tetrafluoride_powder");
        json.add("item", itemInput);

        JsonArray gasInputs = new JsonArray();
        JsonObject fluorine = new JsonObject();
        fluorine.addProperty("fluid", "create_nuclear_power:fluorine_gas");
        fluorine.addProperty("amount", 1000);
        gasInputs.add(fluorine);
        json.add("gases", gasInputs);

        JsonObject results = new JsonObject();
        JsonArray gasOutputs = new JsonArray();
        JsonObject uraniumHexafluoride = new JsonObject();
        uraniumHexafluoride.addProperty("fluid", "create_nuclear_power:uranium_hexafluoride_gas");
        uraniumHexafluoride.addProperty("amount", 1000);
        gasOutputs.add(uraniumHexafluoride);
        results.add("gases", gasOutputs);
        json.add("results", results);

        json.addProperty("time", 100);

        Path path = output.getOutputFolder(PackOutput.Target.DATA_PACK)
                .resolve(CreateNuclearPower.MOD_ID)
                .resolve("reaction_chamber")
                .resolve("uranium_hexafluoride.json");
        return DataProvider.saveStable(cache, json, path);
    }

    @Override
    public String getName() {
        return "Reaction Chamber Recipes";
    }
}
