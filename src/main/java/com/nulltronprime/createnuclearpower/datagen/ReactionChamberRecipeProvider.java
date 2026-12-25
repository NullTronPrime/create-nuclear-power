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
        return CompletableFuture.allOf(
                save(cache, "uranium_hexafluoride", uraniumHexafluoride()),
                save(cache, "nitrogen_dioxide", nitrogenDioxide()),
                save(cache, "sulfur_trioxide", sulfurTrioxide())
        );
    }

    private JsonObject uraniumHexafluoride() {
        JsonObject json = new JsonObject();

        JsonObject itemInput = new JsonObject();
        itemInput.addProperty("item", "create_nuclear_power:uranium_tetrafluoride_powder");
        json.add("item", itemInput);

        JsonArray gasInputs = new JsonArray();
        addGas(gasInputs, "create_nuclear_power:fluorine_gas", 1000);
        json.add("gases", gasInputs);

        JsonObject results = new JsonObject();
        JsonArray gasOutputs = new JsonArray();
        addGas(gasOutputs, "create_nuclear_power:uranium_hexafluoride_gas", 1000);
        results.add("gases", gasOutputs);
        json.add("results", results);
        json.addProperty("time", 20);
        json.addProperty("half_saturation", 1000);
        return json;
    }

    private JsonObject nitrogenDioxide() {
        JsonObject json = new JsonObject();
        JsonArray gasInputs = new JsonArray();
        addGas(gasInputs, "create_nuclear_power:nitrogen_monoxide_gas", 1000);
        addGas(gasInputs, "create_nuclear_power:oxygen_gas", 500);
        json.add("gases", gasInputs);

        JsonObject results = new JsonObject();
        JsonArray gasOutputs = new JsonArray();
        addGas(gasOutputs, "create_nuclear_power:nitrogen_dioxide_gas", 1000);
        results.add("gases", gasOutputs);
        json.add("results", results);
        json.addProperty("time", 1);
        json.addProperty("half_saturation", 1000);
        return json;
    }

    private JsonObject sulfurTrioxide() {
        JsonObject json = new JsonObject();
        JsonArray gasInputs = new JsonArray();
        addGas(gasInputs, "create_nuclear_power:sulfur_dioxide_gas", 1000);
        addGas(gasInputs, "create_nuclear_power:oxygen_gas", 500);
        json.add("gases", gasInputs);

        JsonObject results = new JsonObject();
        JsonArray gasOutputs = new JsonArray();
        addGas(gasOutputs, "create_nuclear_power:sulfur_trioxide_gas", 1000);
        results.add("gases", gasOutputs);
        json.add("results", results);
        json.addProperty("time", 1);
        json.addProperty("half_saturation", 1000);
        return json;
    }

    private static void addGas(JsonArray array, String fluid, int amount) {
        JsonObject gas = new JsonObject();
        gas.addProperty("fluid", fluid);
        gas.addProperty("amount", amount);
        array.add(gas);
    }

    private CompletableFuture<?> save(CachedOutput cache, String name, JsonObject json) {
        Path path = output.getOutputFolder(PackOutput.Target.DATA_PACK)
                .resolve(CreateNuclearPower.MOD_ID)
                .resolve("reaction_chamber")
                .resolve(name + ".json");
        return DataProvider.saveStable(cache, json, path);
    }

    @Override
    public String getName() {
        return "Reaction Chamber Recipes";
    }
}
