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
                save(cache, "uranium_hexafluoride", withActivationEnergy(uraniumHexafluoride(), 40.0)),
                save(cache, "nitrogen_dioxide", withActivationEnergy(nitrogenDioxide(), -4.0)),
                save(cache, "sulfur_trioxide", withActivationEnergy(sulfurTrioxide(), 90.0)),
                save(cache, "sulfuric_acid", withActivationEnergy(sulfuricAcid(), 25.0)),
                save(cache, "nitric_acid", withActivationEnergy(nitricAcid(), 30.0)),
                save(cache, "nitrogen_monoxide", withActivationEnergy(nitrogenMonoxide(), 80.0)),
                save(cache, "fluorine_electrolysis", withActivationEnergy(fluorineElectrolysis(), 120.0)),
                save(cache, "hydrogen_fluoride_from_fluorite", withActivationEnergy(hydrogenFluorideFromFluorite(), 60.0)),
                save(cache, "uranium_dioxide", withActivationEnergy(uraniumDioxide(), 70.0)),
                save(cache, "uranium_tetrafluoride", withActivationEnergy(uraniumTetrafluoride(), 60.0)),
                save(cache, "uranyl_nitrate", withActivationEnergy(uranylNitrate(), 40.0)),
                save(cache, "uranium_trioxide", withActivationEnergy(uraniumTrioxide(), 120.0)),
                save(cache, "water_from_hydrogen", withActivationEnergy(waterFromHydrogen(), 60.0)),
                save(cache, "sulfur_trioxide_from_nitrogen_dioxide", withActivationEnergy(sulfurTrioxideFromNitrogenDioxide(), 50.0)),
                save(cache, "ammonia_synthesis", withActivationEnergy(ammoniaSynthesis(), 90.0)),
                save(cache, "nitrogen_monoxide_from_elements", withActivationEnergy(nitrogenMonoxideFromElements(), 150.0)),
                save(cache, "sulfur_dioxide_from_sulfur_trioxide", withActivationEnergy(sulfurDioxideFromSulfurTrioxide(), 70.0))
        );
    }

    private JsonObject uraniumHexafluoride() {
        JsonObject json = new JsonObject();
        json.add("items", itemInputs(itemInput("create_nuclear_power:uranium_tetrafluoride_powder", 1, 1)));

        JsonArray gasInputs = new JsonArray();
        addFluid(gasInputs, "create_nuclear_power:fluorine_gas", 1000, 1);
        json.add("gases", gasInputs);

        JsonObject results = new JsonObject();
        JsonArray gasOutputs = new JsonArray();
        addFluid(gasOutputs, "create_nuclear_power:uranium_hexafluoride_gas", 1000);
        results.add("gases", gasOutputs);
        json.add("results", results);
        json.addProperty("time", reactionTime(20));
        return json;
    }

    private JsonObject nitrogenDioxide() {
        JsonObject json = new JsonObject();
        JsonArray gasInputs = new JsonArray();
        addFluid(gasInputs, "create_nuclear_power:nitrogen_monoxide_gas", 1000, 2);
        addFluid(gasInputs, "create_nuclear_power:oxygen_gas", 500, 1);
        json.add("gases", gasInputs);

        JsonObject results = new JsonObject();
        JsonArray gasOutputs = new JsonArray();
        addFluid(gasOutputs, "create_nuclear_power:nitrogen_dioxide_gas", 1000);
        results.add("gases", gasOutputs);
        json.add("results", results);
        json.addProperty("time", reactionTime(1));
        return json;
    }

    private JsonObject sulfurTrioxide() {
        JsonObject json = new JsonObject();
        JsonArray gasInputs = new JsonArray();
        addFluid(gasInputs, "create_nuclear_power:sulfur_dioxide_gas", 1000, 2);
        addFluid(gasInputs, "create_nuclear_power:oxygen_gas", 500, 1);
        json.add("gases", gasInputs);

        JsonObject results = new JsonObject();
        JsonArray gasOutputs = new JsonArray();
        addFluid(gasOutputs, "create_nuclear_power:sulfur_trioxide_gas", 1000);
        results.add("gases", gasOutputs);
        json.add("results", results);
        json.addProperty("time", reactionTime(1));
        return json;
    }

    private JsonObject sulfuricAcid() {
        JsonObject json = new JsonObject();
        JsonArray fluidInputs = new JsonArray();
        addFluid(fluidInputs, "create_nuclear_power:sulfur_trioxide_gas", 500, 1);
        addFluid(fluidInputs, "minecraft:water", 500, 1);
        json.add("fluids", fluidInputs);

        JsonObject results = new JsonObject();
        JsonArray fluidOutputs = new JsonArray();
        addFluid(fluidOutputs, "create_nuclear_power:sulfuric_acid", 500);
        results.add("fluids", fluidOutputs);
        json.add("results", results);
        json.addProperty("time", reactionTime(10));
        return json;
    }

    private JsonObject nitricAcid() {
        JsonObject json = new JsonObject();
        JsonArray fluidInputs = new JsonArray();
        addFluid(fluidInputs, "create_nuclear_power:nitrogen_dioxide_gas", 1500, 1);
        addFluid(fluidInputs, "minecraft:water", 500, 1);
        json.add("fluids", fluidInputs);

        JsonObject results = new JsonObject();
        JsonArray fluidOutputs = new JsonArray();
        addFluid(fluidOutputs, "create_nuclear_power:nitric_acid", 1000);
        addFluid(fluidOutputs, "create_nuclear_power:nitrogen_monoxide_gas", 500);
        results.add("fluids", fluidOutputs);
        json.add("results", results);
        json.addProperty("time", reactionTime(10));
        return json;
    }

    private JsonObject nitrogenMonoxide() {
        JsonObject json = new JsonObject();
        JsonArray fluidInputs = new JsonArray();
        addFluid(fluidInputs, "create_nuclear_power:ammonia_gas", 2000, 1);
        addFluid(fluidInputs, "create_nuclear_power:oxygen_gas", 2500, 1);
        json.add("fluids", fluidInputs);

        JsonObject results = new JsonObject();
        JsonArray fluidOutputs = new JsonArray();
        addFluid(fluidOutputs, "create_nuclear_power:nitrogen_monoxide_gas", 2000);
        addFluid(fluidOutputs, "minecraft:water", 3000);
        results.add("fluids", fluidOutputs);
        json.add("results", results);
        json.addProperty("time", reactionTime(40));
        return json;
    }

    private JsonObject fluorineElectrolysis() {
        JsonObject json = new JsonObject();
        JsonArray fluidInputs = new JsonArray();
        addFluid(fluidInputs, "create_nuclear_power:hydrogen_fluoride_gas", 1000, 1);
        json.add("fluids", fluidInputs);

        JsonObject results = new JsonObject();
        JsonArray fluidOutputs = new JsonArray();
        addFluid(fluidOutputs, "create_nuclear_power:hydrogen_gas", 500);
        addFluid(fluidOutputs, "create_nuclear_power:fluorine_gas", 500);
        results.add("fluids", fluidOutputs);
        json.add("results", results);
        json.addProperty("time", reactionTime(60));
        return json;
    }

    private JsonObject hydrogenFluorideFromFluorite() {
        JsonObject json = new JsonObject();
        json.add("items", itemInputs(itemInput("create_nuclear_power:calcium_fluoride_dust", 1, 1)));

        JsonArray fluidInputs = new JsonArray();
        addFluid(fluidInputs, "create_nuclear_power:sulfuric_acid", 500, 1);
        json.add("fluids", fluidInputs);

        JsonObject results = new JsonObject();
        results.add("items", itemOutputs(itemOutput("create_nuclear_power:calcium_sulfate_dust", 1)));
        JsonArray fluidOutputs = new JsonArray();
        addFluid(fluidOutputs, "create_nuclear_power:hydrogen_fluoride_gas", 1000);
        results.add("fluids", fluidOutputs);
        json.add("results", results);
        json.addProperty("time", reactionTime(20));
        return json;
    }

    private JsonObject uraniumDioxide() {
        JsonObject json = new JsonObject();
        json.add("items", itemInputs(itemInput("create_nuclear_power:uranium_trioxide_powder", 1, 1)));

        JsonArray fluidInputs = new JsonArray();
        addFluid(fluidInputs, "create_nuclear_power:hydrogen_gas", 500, 1);
        json.add("fluids", fluidInputs);

        JsonObject results = new JsonObject();
        results.add("items", itemOutputs(itemOutput("create_nuclear_power:uranium_dioxide_powder", 1)));
        JsonArray fluidOutputs = new JsonArray();
        addFluid(fluidOutputs, "minecraft:water", 500);
        results.add("fluids", fluidOutputs);
        json.add("results", results);
        json.addProperty("time", reactionTime(20));
        return json;
    }

    private JsonObject uraniumTetrafluoride() {
        JsonObject json = new JsonObject();
        json.add("items", itemInputs(itemInput("create_nuclear_power:uranium_dioxide_powder", 1, 1)));

        JsonArray fluidInputs = new JsonArray();
        addFluid(fluidInputs, "create_nuclear_power:hydrogen_fluoride_gas", 2000, 1);
        json.add("fluids", fluidInputs);

        JsonObject results = new JsonObject();
        results.add("items", itemOutputs(itemOutput("create_nuclear_power:uranium_tetrafluoride_powder", 1)));
        JsonArray fluidOutputs = new JsonArray();
        addFluid(fluidOutputs, "minecraft:water", 1000);
        results.add("fluids", fluidOutputs);
        json.add("results", results);
        json.addProperty("time", reactionTime(20));
        return json;
    }

    private JsonObject uranylNitrate() {
        JsonObject json = new JsonObject();
        json.add("items", itemInputs(itemInput("create_nuclear_power:uranium_trioxide_powder", 1, 1)));

        JsonArray fluidInputs = new JsonArray();
        addFluid(fluidInputs, "create_nuclear_power:nitric_acid", 1000, 1);
        json.add("fluids", fluidInputs);

        JsonObject results = new JsonObject();
        results.add("items", itemOutputs(itemOutput("create_nuclear_power:uranyl_nitrate", 1)));
        JsonArray fluidOutputs = new JsonArray();
        addFluid(fluidOutputs, "minecraft:water", 500);
        results.add("fluids", fluidOutputs);
        json.add("results", results);
        json.addProperty("time", reactionTime(20));
        return json;
    }

    private JsonObject uraniumTrioxide() {
        JsonObject json = new JsonObject();
        json.add("items", itemInputs(itemInput("create_nuclear_power:uranyl_nitrate", 2, 1)));

        JsonObject results = new JsonObject();
        results.add("items", itemOutputs(itemOutput("create_nuclear_power:uranium_trioxide_powder", 2)));
        JsonArray fluidOutputs = new JsonArray();
        addFluid(fluidOutputs, "create_nuclear_power:nitrogen_dioxide_gas", 2000);
        addFluid(fluidOutputs, "create_nuclear_power:oxygen_gas", 500);
        results.add("fluids", fluidOutputs);
        json.add("results", results);
        json.addProperty("time", reactionTime(40));
        return json;
    }

    private JsonObject waterFromHydrogen() {
        JsonObject json = new JsonObject();
        JsonArray fluidInputs = new JsonArray();
        addFluid(fluidInputs, "create_nuclear_power:hydrogen_gas", 1000, 2);
        addFluid(fluidInputs, "create_nuclear_power:oxygen_gas", 500, 1);
        json.add("fluids", fluidInputs);

        JsonObject results = new JsonObject();
        JsonArray fluidOutputs = new JsonArray();
        addFluid(fluidOutputs, "minecraft:water", 1000);
        results.add("fluids", fluidOutputs);
        json.add("results", results);
        json.addProperty("time", reactionTime(1));
        return json;
    }

    private JsonObject sulfurTrioxideFromNitrogenDioxide() {
        JsonObject json = new JsonObject();
        JsonArray fluidInputs = new JsonArray();
        addFluid(fluidInputs, "create_nuclear_power:nitrogen_dioxide_gas", 500, 1);
        addFluid(fluidInputs, "create_nuclear_power:sulfur_dioxide_gas", 500, 1);
        json.add("fluids", fluidInputs);

        JsonObject results = new JsonObject();
        JsonArray fluidOutputs = new JsonArray();
        addFluid(fluidOutputs, "create_nuclear_power:nitrogen_monoxide_gas", 500);
        addFluid(fluidOutputs, "create_nuclear_power:sulfur_trioxide_gas", 500);
        results.add("fluids", fluidOutputs);
        json.add("results", results);
        json.addProperty("time", reactionTime(20));
        return json;
    }

    private JsonObject ammoniaSynthesis() {
        JsonObject json = new JsonObject();
        JsonArray fluidInputs = new JsonArray();
        addFluid(fluidInputs, "create_nuclear_power:nitrogen_gas", 500, 1);
        addFluid(fluidInputs, "create_nuclear_power:hydrogen_gas", 1500, 1);
        json.add("fluids", fluidInputs);

        JsonObject results = new JsonObject();
        JsonArray fluidOutputs = new JsonArray();
        addFluid(fluidOutputs, "create_nuclear_power:ammonia_gas", 1000);
        results.add("fluids", fluidOutputs);
        json.add("results", results);
        json.addProperty("time", reactionTime(60));
        return json;
    }

    private JsonObject nitrogenMonoxideFromElements() {
        JsonObject json = new JsonObject();
        JsonArray fluidInputs = new JsonArray();
        addFluid(fluidInputs, "create_nuclear_power:nitrogen_gas", 500, 1);
        addFluid(fluidInputs, "create_nuclear_power:oxygen_gas", 500, 1);
        json.add("fluids", fluidInputs);

        JsonObject results = new JsonObject();
        JsonArray fluidOutputs = new JsonArray();
        addFluid(fluidOutputs, "create_nuclear_power:nitrogen_monoxide_gas", 1000);
        results.add("fluids", fluidOutputs);
        json.add("results", results);
        json.addProperty("time", reactionTime(60));
        return json;
    }

    private JsonObject sulfurDioxideFromSulfurTrioxide() {
        JsonObject json = new JsonObject();
        JsonArray fluidInputs = new JsonArray();
        addFluid(fluidInputs, "create_nuclear_power:sulfur_trioxide_gas", 500, 1);
        addFluid(fluidInputs, "create_nuclear_power:hydrogen_gas", 500, 1);
        json.add("fluids", fluidInputs);

        JsonObject results = new JsonObject();
        JsonArray fluidOutputs = new JsonArray();
        addFluid(fluidOutputs, "create_nuclear_power:sulfur_dioxide_gas", 500);
        addFluid(fluidOutputs, "minecraft:water", 500);
        results.add("fluids", fluidOutputs);
        json.add("results", results);
        json.addProperty("time", reactionTime(20));
        return json;
    }

    private static int reactionTime(int baseTicks) {
        return Math.max(100, baseTicks * 10);
    }

    private static JsonObject itemInput(String item, int count, float order) {
        JsonObject json = new JsonObject();
        json.addProperty("item", item);
        json.addProperty("count", count);
        json.addProperty("order", order);
        return json;
    }

    private static JsonArray itemInputs(JsonObject... inputs) {
        JsonArray array = new JsonArray();
        for (JsonObject input : inputs)
            array.add(input);
        return array;
    }

    private static JsonObject itemOutput(String item, int count) {
        JsonObject json = new JsonObject();
        json.addProperty("item", item);
        json.addProperty("count", count);
        return json;
    }

    private static JsonArray itemOutputs(JsonObject... outputs) {
        JsonArray array = new JsonArray();
        for (JsonObject output : outputs)
            array.add(output);
        return array;
    }

    private static void addFluid(JsonArray array, String fluid, int amount) {
        JsonObject gas = new JsonObject();
        gas.addProperty("fluid", fluid);
        gas.addProperty("amount", amount);
        array.add(gas);
    }

    private static void addFluid(JsonArray array, String fluid, int amount, float order) {
        JsonObject gas = new JsonObject();
        gas.addProperty("fluid", fluid);
        gas.addProperty("amount", amount);
        gas.addProperty("order", order);
        array.add(gas);
    }

    private static JsonObject withActivationEnergy(JsonObject json, double activationEnergyKj) {
        json.addProperty("activationEnergyKj", activationEnergyKj);
        return json;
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
