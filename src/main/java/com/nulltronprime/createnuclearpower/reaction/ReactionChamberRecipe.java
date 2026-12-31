package com.nulltronprime.createnuclearpower.reaction;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.mojang.serialization.JsonOps;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public final class ReactionChamberRecipe {

    private final ResourceLocation id;
    private final List<ItemInput> itemInputs;
    private final List<FluidInput> fluidInputs;
    private final List<FluidStack> fluidOutputs;
    private final List<ItemStack> itemOutputs;
    private final int processingTime;
    private final double activationEnergyKj;
    private final double reactionEnthalpyKjPerBatch;
    private final double reactionEntropyJPerBatchK;
    private final boolean hasThermodynamicData;
    private final boolean requiresExternalWork;

    public ReactionChamberRecipe(ResourceLocation id, List<ItemInput> itemInputs,
                                 List<FluidInput> fluidInputs, List<FluidStack> fluidOutputs,
                                 List<ItemStack> itemOutputs, int processingTime) {
        this(id, itemInputs, fluidInputs, fluidOutputs, itemOutputs, processingTime,
                ReactionKinetics.DEFAULT_ACTIVATION_ENERGY_KJ);
    }

    public ReactionChamberRecipe(ResourceLocation id, List<ItemInput> itemInputs,
                                 List<FluidInput> fluidInputs, List<FluidStack> fluidOutputs,
                                 List<ItemStack> itemOutputs, int processingTime,
                                 double activationEnergyKj) {
        this(id, itemInputs, fluidInputs, fluidOutputs, itemOutputs, processingTime,
                activationEnergyKj, Double.NaN, Double.NaN, false);
    }

    public ReactionChamberRecipe(ResourceLocation id, List<ItemInput> itemInputs,
                                 List<FluidInput> fluidInputs, List<FluidStack> fluidOutputs,
                                 List<ItemStack> itemOutputs, int processingTime,
                                 double activationEnergyKj, double reactionEnthalpyKjPerBatch,
                                 double reactionEntropyJPerBatchK) {
        this(id, itemInputs, fluidInputs, fluidOutputs, itemOutputs, processingTime,
                activationEnergyKj, reactionEnthalpyKjPerBatch, reactionEntropyJPerBatchK, false);
    }

    public ReactionChamberRecipe(ResourceLocation id, List<ItemInput> itemInputs,
                                 List<FluidInput> fluidInputs, List<FluidStack> fluidOutputs,
                                 List<ItemStack> itemOutputs, int processingTime,
                                 double activationEnergyKj, double reactionEnthalpyKjPerBatch,
                                 double reactionEntropyJPerBatchK, boolean requiresExternalWork) {
        this.id = id;
        this.itemInputs = List.copyOf(itemInputs);
        this.fluidInputs = List.copyOf(fluidInputs);
        this.fluidOutputs = List.copyOf(fluidOutputs);
        this.itemOutputs = List.copyOf(itemOutputs);
        this.processingTime = Math.max(1, processingTime);
        if (!Double.isFinite(activationEnergyKj))
            throw new IllegalArgumentException("Activation energy must be finite");
        this.activationEnergyKj = activationEnergyKj;
        boolean hasThermodynamics = Double.isFinite(reactionEnthalpyKjPerBatch)
                || Double.isFinite(reactionEntropyJPerBatchK);
        if (hasThermodynamics && !(Double.isFinite(reactionEnthalpyKjPerBatch)
                && Double.isFinite(reactionEntropyJPerBatchK)))
            throw new IllegalArgumentException("Reaction enthalpy and entropy must be supplied together");
        this.hasThermodynamicData = hasThermodynamics;
        this.reactionEnthalpyKjPerBatch = hasThermodynamics ? reactionEnthalpyKjPerBatch : 0.0;
        this.reactionEntropyJPerBatchK = hasThermodynamics ? reactionEntropyJPerBatchK : 0.0;
        this.requiresExternalWork = requiresExternalWork;
    }

    public static ReactionChamberRecipe fromJson(ResourceLocation id, JsonObject json) {
        List<ItemInput> itemInputs = parseItemInputs(json);
        List<FluidInput> fluidInputs = parseFluidInputs(json);
        if (itemInputs.isEmpty() && fluidInputs.isEmpty())
            throw new JsonParseException("Reaction needs at least one item or fluid input");

        JsonObject results = json.has("results")
                ? GsonHelper.getAsJsonObject(json, "results")
                : new JsonObject();
        List<FluidStack> fluidOutputs = parseFluidFields(results);
        List<ItemStack> itemOutputs = parseItemOutputs(results);

        int time = GsonHelper.getAsInt(json, "time", 100);
        double activationEnergyKj = json.has("activationEnergyKj")
                ? GsonHelper.getAsDouble(json, "activationEnergyKj")
                : ReactionKinetics.DEFAULT_ACTIVATION_ENERGY_KJ;
        boolean hasEnthalpy = json.has("reactionEnthalpyKj");
        boolean hasEntropy = json.has("reactionEntropyJPerK");
        if (hasEnthalpy != hasEntropy)
            throw new JsonParseException("reactionEnthalpyKj and reactionEntropyJPerK must be supplied together");
        double reactionEnthalpyKj = hasEnthalpy
                ? GsonHelper.getAsDouble(json, "reactionEnthalpyKj") : Double.NaN;
        double reactionEntropyJPerK = hasEntropy
                ? GsonHelper.getAsDouble(json, "reactionEntropyJPerK") : Double.NaN;
        boolean requiresExternalWork = GsonHelper.getAsBoolean(json, "externalWork", false);
        return new ReactionChamberRecipe(id, itemInputs, fluidInputs, fluidOutputs, itemOutputs, time,
                activationEnergyKj, reactionEnthalpyKj, reactionEntropyJPerK, requiresExternalWork);
    }

    private static List<ItemInput> parseItemInputs(JsonObject json) {
        List<ItemInput> inputs = new ArrayList<>();

        if (json.has("items")) {
            JsonArray array = GsonHelper.getAsJsonArray(json, "items");
            for (JsonElement element : array) {
                JsonObject itemObject = element.getAsJsonObject();
                int count = itemObject.has("count") ? GsonHelper.getAsInt(itemObject, "count") : 1;
                float order = itemObject.has("order") ? GsonHelper.getAsFloat(itemObject, "order") : 1f;
                if (count <= 0)
                    throw new JsonParseException("Item count must be positive");
                if (!Float.isFinite(order) || order < 0f)
                    throw new JsonParseException("Item reaction order must be finite and non-negative");

                JsonObject ingredientObject = new JsonObject();
                for (Map.Entry<String, JsonElement> entry : itemObject.entrySet()) {
                    if (!entry.getKey().equals("count") && !entry.getKey().equals("order"))
                        ingredientObject.add(entry.getKey(), entry.getValue());
                }
                Ingredient ingredient = Ingredient.CODEC.parse(JsonOps.INSTANCE, ingredientObject)
                        .getOrThrow(JsonParseException::new);
                inputs.add(new ItemInput(ingredient, count, order));
            }
        }

        if (json.has("item") && !json.get("item").isJsonNull()) {
            Ingredient ingredient = Ingredient.CODEC.parse(JsonOps.INSTANCE, json.get("item"))
                    .getOrThrow(JsonParseException::new);
            int count = GsonHelper.getAsInt(json, "item_count", 1);
            if (count <= 0)
                throw new JsonParseException("item_count must be positive");
            float order = json.has("item_order") ? GsonHelper.getAsFloat(json, "item_order") : 1f;
            if (!Float.isFinite(order) || order < 0f)
                throw new JsonParseException("item_order must be finite and non-negative");
            inputs.add(new ItemInput(ingredient, count, order));
        }

        return inputs;
    }

    private static List<FluidStack> parseFluidFields(JsonObject object) {
        List<FluidStack> fluids = new ArrayList<>();
        addFluidField(fluids, object, "fluids");
        addFluidField(fluids, object, "gases");
        addFluidField(fluids, object, "liquids");
        return fluids;
    }

    private static List<FluidInput> parseFluidInputs(JsonObject object) {
        List<FluidInput> fluids = new ArrayList<>();
        addFluidInputField(fluids, object, "fluids");
        addFluidInputField(fluids, object, "gases");
        addFluidInputField(fluids, object, "liquids");
        return fluids;
    }

    private static void addFluidField(List<FluidStack> fluids, JsonObject object, String field) {
        if (!object.has(field))
            return;
        JsonArray array = object.getAsJsonArray(field);
        for (JsonElement element : array) {
            fluids.add(parseFluidStack(element.getAsJsonObject()));
        }
    }

    private static void addFluidInputField(List<FluidInput> fluids, JsonObject object, String field) {
        if (!object.has(field))
            return;
        JsonArray array = object.getAsJsonArray(field);
        for (JsonElement element : array) {
            JsonObject fluidObject = element.getAsJsonObject();
            float order = fluidObject.has("order")
                    ? GsonHelper.getAsFloat(fluidObject, "order")
                    : 1f;
            if (!Float.isFinite(order) || order < 0f)
                throw new JsonParseException("Fluid reaction order must be finite and non-negative");
            fluids.add(new FluidInput(parseFluidStack(fluidObject), order));
        }
    }

    private static FluidStack parseFluidStack(JsonObject fluidObject) {
        ResourceLocation fluidId = ResourceLocation.parse(GsonHelper.getAsString(fluidObject, "fluid"));
        Fluid fluid = BuiltInRegistries.FLUID.getOptional(fluidId)
                .orElseThrow(() -> new JsonParseException("Unknown fluid: " + fluidId));
        int amount = GsonHelper.getAsInt(fluidObject, "amount");
        if (amount <= 0)
            throw new JsonParseException("Fluid amount must be positive: " + fluidId);

        FluidStack stack = new FluidStack(fluid, amount);
        if (fluidObject.has("components")) {
            DataComponentPatch patch = DataComponentPatch.CODEC
                    .parse(JsonOps.INSTANCE, fluidObject.get("components"))
                    .getOrThrow(JsonParseException::new);
            stack.applyComponents(patch);
        }
        if (fluidObject.has("nbt") || fluidObject.has("custom_data")) {
            JsonElement nbtElement = fluidObject.has("nbt")
                    ? fluidObject.get("nbt")
                    : fluidObject.get("custom_data");
            CompoundTag tag = CompoundTag.CODEC.parse(JsonOps.INSTANCE, nbtElement)
                    .getOrThrow(JsonParseException::new);
            stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        }
        return stack;
    }

    private static List<ItemStack> parseItemOutputs(JsonObject results) {
        List<ItemStack> outputs = new ArrayList<>();

        if (results.has("items")) {
            JsonArray array = GsonHelper.getAsJsonArray(results, "items");
            for (JsonElement element : array) {
                JsonObject itemObject = element.getAsJsonObject();
                String itemId = GsonHelper.getAsString(itemObject, "item");
                int count = GsonHelper.getAsInt(itemObject, "count", 1);
                outputs.add(parseItemOutput(itemId, count));
            }
        }

        if (results.has("item") && !results.get("item").isJsonNull()) {
            JsonElement itemElement = results.get("item");
            String itemId;
            int count = 1;
            if (itemElement.isJsonPrimitive()) {
                itemId = itemElement.getAsString();
            } else {
                JsonObject itemObject = itemElement.getAsJsonObject();
                itemId = GsonHelper.getAsString(itemObject, "item");
                count = GsonHelper.getAsInt(itemObject, "count", 1);
            }
            outputs.add(parseItemOutput(itemId, count));
        }

        return outputs;
    }

    private static ItemStack parseItemOutput(String itemId, int count) {
        if (count <= 0)
            throw new JsonParseException("Item output count must be positive");
        Item item = BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(itemId))
                .orElseThrow(() -> new JsonParseException("Unknown item output: " + itemId));
        return new ItemStack(item, count);
    }

    public ResourceLocation getId() {
        return id;
    }

    public List<ItemInput> getItemInputs() {
        return itemInputs;
    }

    public List<FluidInput> getFluidInputs() {
        return fluidInputs;
    }

    public List<FluidStack> getFluidOutputs() {
        return fluidOutputs;
    }

    public List<ItemStack> getItemOutputs() {
        return itemOutputs;
    }

    public int getProcessingTime() {
        return processingTime;
    }

    public double getActivationEnergyKj() {
        return activationEnergyKj;
    }

    public boolean hasThermodynamicData() {
        return hasThermodynamicData;
    }

    public double getReactionEnthalpyKjPerBatch() {
        return reactionEnthalpyKjPerBatch;
    }

    public double getReactionEntropyJPerBatchK() {
        return reactionEntropyJPerBatchK;
    }

    public boolean requiresExternalWork() {
        return requiresExternalWork;
    }

    public String getTranslationKey() {
        return "create_nuclear_power.reaction_chamber.recipe." + id.getPath();
    }

    public record ItemInput(Ingredient ingredient, int count, float order) {
        public ItemInput {
            if (ingredient == null)
                throw new IllegalArgumentException("Item input ingredient must not be null");
            if (count <= 0)
                throw new IllegalArgumentException("Item input count must be positive");
            if (!Float.isFinite(order) || order < 0f)
                throw new IllegalArgumentException("Item reaction order must be finite and non-negative");
        }
    }

    public record FluidInput(FluidStack fluid, float order) {
        public FluidInput {
            if (fluid == null || fluid.isEmpty())
                throw new IllegalArgumentException("Fluid input must not be empty");
            if (!Float.isFinite(order) || order < 0f)
                throw new IllegalArgumentException("Reaction order must be finite and non-negative");
            fluid = fluid.copy();
        }
    }
}
