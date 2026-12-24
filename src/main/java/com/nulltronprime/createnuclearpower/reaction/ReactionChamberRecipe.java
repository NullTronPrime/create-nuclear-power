package com.nulltronprime.createnuclearpower.reaction;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.mojang.serialization.JsonOps;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.ArrayList;
import java.util.List;

public final class ReactionChamberRecipe {

    private final ResourceLocation id;
    private final Ingredient itemInput;
    private final int itemInputCount;
    private final List<FluidStack> gasInputs;
    private final List<FluidStack> gasOutputs;
    private final ItemStack itemOutput;
    private final int processingTime;

    public ReactionChamberRecipe(ResourceLocation id, Ingredient itemInput, int itemInputCount,
                                 List<FluidStack> gasInputs, List<FluidStack> gasOutputs,
                                 ItemStack itemOutput, int processingTime) {
        this.id = id;
        this.itemInput = itemInput;
        this.itemInputCount = itemInputCount;
        this.gasInputs = List.copyOf(gasInputs);
        this.gasOutputs = List.copyOf(gasOutputs);
        this.itemOutput = itemOutput;
        this.processingTime = Math.max(1, processingTime);
    }

    public static ReactionChamberRecipe fromJson(ResourceLocation id, JsonObject json) {
        Ingredient itemInput = null;
        int itemInputCount = 1;
        if (json.has("item") && !json.get("item").isJsonNull()) {
            itemInput = Ingredient.CODEC.parse(JsonOps.INSTANCE, json.get("item"))
                    .getOrThrow(JsonParseException::new);
            itemInputCount = GsonHelper.getAsInt(json, "item_count", 1);
            if (itemInputCount <= 0)
                throw new JsonParseException("item_count must be positive");
        }

        List<FluidStack> gasInputs = json.has("gases")
                ? parseFluids(json.getAsJsonArray("gases"))
                : List.of();

        if (itemInput == null && gasInputs.isEmpty())
            throw new JsonParseException("Reaction needs at least one item or gas input");

        JsonObject results = json.has("results")
                ? GsonHelper.getAsJsonObject(json, "results")
                : new JsonObject();
        List<FluidStack> gasOutputs = results.has("gases")
                ? parseFluids(results.getAsJsonArray("gases"))
                : List.of();

        ItemStack itemOutput = ItemStack.EMPTY;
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
            Item item = BuiltInRegistries.ITEM.get(ResourceLocation.parse(itemId));
            if (item == null)
                throw new JsonParseException("Unknown item output: " + itemId);
            if (count <= 0)
                throw new JsonParseException("Item output count must be positive");
            itemOutput = new ItemStack(item, count);
        }

        int time = GsonHelper.getAsInt(json, "time", 100);
        return new ReactionChamberRecipe(id, itemInput, itemInputCount, gasInputs, gasOutputs,
                itemOutput, time);
    }

    private static List<FluidStack> parseFluids(JsonArray array) {
        List<FluidStack> fluids = new ArrayList<>();
        for (JsonElement element : array) {
            JsonObject object = element.getAsJsonObject();
            ResourceLocation fluidId = ResourceLocation.parse(GsonHelper.getAsString(object, "fluid"));
            Fluid fluid = BuiltInRegistries.FLUID.get(fluidId);
            if (fluid == null)
                throw new JsonParseException("Unknown fluid: " + fluidId);
            int amount = GsonHelper.getAsInt(object, "amount");
            if (amount <= 0)
                throw new JsonParseException("Fluid amount must be positive: " + fluidId);
            fluids.add(new FluidStack(fluid, amount));
        }
        return fluids;
    }

    public ResourceLocation getId() {
        return id;
    }

    public Ingredient getItemInput() {
        return itemInput;
    }

    public int getItemInputCount() {
        return itemInputCount;
    }

    public List<FluidStack> getGasInputs() {
        return gasInputs;
    }

    public List<FluidStack> getGasOutputs() {
        return gasOutputs;
    }

    public ItemStack getItemOutput() {
        return itemOutput;
    }

    public int getProcessingTime() {
        return processingTime;
    }
}
