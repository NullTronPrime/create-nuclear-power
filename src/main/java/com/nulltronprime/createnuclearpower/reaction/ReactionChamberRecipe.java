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

public final class ReactionChamberRecipe {

    private final ResourceLocation id;
    private final Ingredient itemInput;
    private final int itemInputCount;
    private final List<FluidStack> fluidInputs;
    private final List<FluidStack> fluidOutputs;
    private final ItemStack itemOutput;
    private final int processingTime;
    private final float halfSaturationMb;

    public ReactionChamberRecipe(ResourceLocation id, Ingredient itemInput, int itemInputCount,
                                 List<FluidStack> fluidInputs, List<FluidStack> fluidOutputs,
                                 ItemStack itemOutput, int processingTime, float halfSaturationMb) {
        this.id = id;
        this.itemInput = itemInput;
        this.itemInputCount = itemInputCount;
        this.fluidInputs = List.copyOf(fluidInputs);
        this.fluidOutputs = List.copyOf(fluidOutputs);
        this.itemOutput = itemOutput;
        this.processingTime = Math.max(1, processingTime);
        this.halfSaturationMb = Math.max(1f, halfSaturationMb);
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

        List<FluidStack> fluidInputs = parseFluidFields(json);
        if (itemInput == null && fluidInputs.isEmpty())
            throw new JsonParseException("Reaction needs at least one item or fluid input");

        JsonObject results = json.has("results")
                ? GsonHelper.getAsJsonObject(json, "results")
                : new JsonObject();
        List<FluidStack> fluidOutputs = parseFluidFields(results);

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
        float halfSaturation = json.has("half_saturation")
                ? GsonHelper.getAsFloat(json, "half_saturation")
                : 1000f;
        return new ReactionChamberRecipe(id, itemInput, itemInputCount, fluidInputs, fluidOutputs,
                itemOutput, time, halfSaturation);
    }

    private static List<FluidStack> parseFluidFields(JsonObject object) {
        List<FluidStack> fluids = new ArrayList<>();
        addFluidField(fluids, object, "fluids");
        addFluidField(fluids, object, "gases");
        addFluidField(fluids, object, "liquids");
        return fluids;
    }

    private static void addFluidField(List<FluidStack> fluids, JsonObject object, String field) {
        if (!object.has(field))
            return;
        JsonArray array = object.getAsJsonArray(field);
        for (JsonElement element : array) {
            JsonObject fluidObject = element.getAsJsonObject();
            ResourceLocation fluidId = ResourceLocation.parse(GsonHelper.getAsString(fluidObject, "fluid"));
            Fluid fluid = BuiltInRegistries.FLUID.get(fluidId);
            if (fluid == null)
                throw new JsonParseException("Unknown fluid: " + fluidId);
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
            fluids.add(stack);
        }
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

    public List<FluidStack> getFluidInputs() {
        return fluidInputs;
    }

    public List<FluidStack> getFluidOutputs() {
        return fluidOutputs;
    }

    public ItemStack getItemOutput() {
        return itemOutput;
    }

    public int getProcessingTime() {
        return processingTime;
    }

    public float getHalfSaturationMb() {
        return halfSaturationMb;
    }
}
