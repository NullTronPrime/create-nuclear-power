package com.nulltronprime.createnuclearpower.reaction;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.ItemStack;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ReactionChamberRecipes extends SimpleJsonResourceReloadListener {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Gson GSON = new Gson();

    public static final ReactionChamberRecipes INSTANCE = new ReactionChamberRecipes();

    private static volatile List<ReactionChamberRecipe> recipes = List.of();
    private static volatile Map<ResourceLocation, String> sources = Map.of();

    private ReactionChamberRecipes() {
        super(GSON, "reaction_chamber");
    }

    public static List<ReactionChamberRecipe> getRecipes() {
        return recipes;
    }

    public static Map<ResourceLocation, String> getSources() {
        return sources;
    }

    public static void receive(Map<ResourceLocation, String> received) {
        Map<ResourceLocation, JsonElement> parsed = new HashMap<>();
        received.forEach((id, source) -> parsed.put(id, JsonParser.parseString(source)));
        load(parsed);
    }

    public static boolean isItemInput(ItemStack stack) {
        if (stack.isEmpty())
            return false;
        for (ReactionChamberRecipe recipe : recipes) {
            for (ReactionChamberRecipe.ItemInput input : recipe.getItemInputs()) {
                if (input.ingredient().test(stack))
                    return true;
            }
        }
        return false;
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> object, ResourceManager resourceManager,
                         ProfilerFiller profiler) {
        load(object);
    }

    private static void load(Map<ResourceLocation, JsonElement> object) {
        Map<ResourceLocation, String> loadedSources = new HashMap<>();
        List<ReactionChamberRecipe> loaded = new ArrayList<>();
        object.forEach((id, json) -> {
            try {
                loaded.add(ReactionChamberRecipe.fromJson(id, json.getAsJsonObject()));
                loadedSources.put(id, json.toString());
            } catch (Exception exception) {
                LOGGER.error("Could not parse reaction chamber recipe {}", id, exception);
            }
        });
        loaded.sort(Comparator.comparing(ReactionChamberRecipe::getId));
        recipes = List.copyOf(loaded);
        sources = Map.copyOf(loadedSources);
        LOGGER.info("Loaded {} reaction chamber recipes", recipes.size());
    }
}
