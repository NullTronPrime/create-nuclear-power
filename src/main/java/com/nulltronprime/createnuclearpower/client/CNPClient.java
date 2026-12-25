package com.nulltronprime.createnuclearpower.client;

import com.nulltronprime.createnuclearpower.CreateNuclearPower;
import com.nulltronprime.createnuclearpower.registry.ModBlocks;
import com.simibubi.create.content.fluids.PipeAttachmentModel;
import com.simibubi.create.content.fluids.tank.FluidTankModel;
import com.simibubi.create.foundation.block.connected.AllCTTypes;
import com.simibubi.create.foundation.block.connected.CTSpriteShiftEntry;
import com.simibubi.create.foundation.block.connected.CTSpriteShifter;
import com.simibubi.create.foundation.model.ModelSwapper;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.event.ModelEvent;

import java.lang.reflect.Constructor;
import java.util.List;
import java.util.Map;

public class CNPClient {

    public static void onRegisterAdditional(ModelEvent.RegisterAdditional event) {
        event.register(new ModelResourceLocation(CNPModels.BLAZE_HEAT_SUPER_NUCLEAR.modelLocation(), "standalone"));
        event.register(new ModelResourceLocation(CNPModels.BLAZE_HEAT_SUPER_NUCLEAR_ACTIVE.modelLocation(), "standalone"));
        event.register(new ModelResourceLocation(CNPModels.GAS_PUMP_COG.modelLocation(), "standalone"));
        event.register(new ModelResourceLocation(CNPModels.CENTRIFUGE_ROTOR.modelLocation(), "standalone"));
    }

    public static void onModelBake(ModelEvent.ModifyBakingResult event) {
        copyNuclearBlazeModel(event.getModels());

        applyFluidTankModel(event.getModels(), ModBlocks.GAS_TANK.get(),
                "block/nuclear_fluid_tank");
        applyFluidTankModel(event.getModels(), ModBlocks.REACTION_CHAMBER.get(),
                "block/reaction_chamber_glass");

        List<ModelResourceLocation> pipeLocations = ModelSwapper.getAllBlockStateModelLocations(
                ModBlocks.GAS_PIPE.get());
        ModelSwapper.swapModels(event.getModels(), pipeLocations, PipeAttachmentModel::withAO);
    }

    private static void applyFluidTankModel(Map<ModelResourceLocation, BakedModel> models,
                                             net.minecraft.world.level.block.Block block, String textureBase) {
        List<ModelResourceLocation> locations = ModelSwapper.getAllBlockStateModelLocations(block);
        var shift = getCT(textureBase, textureBase + "_connected");
        var topShift = getCT(textureBase + "_top", textureBase + "_top_connected");
        var innerShift = getCT(textureBase + "_inner", textureBase + "_inner_connected");
        ModelSwapper.swapModels(models, locations, original -> {
            try {
                Constructor<FluidTankModel> ctor = FluidTankModel.class.getDeclaredConstructor(
                        BakedModel.class, CTSpriteShiftEntry.class, CTSpriteShiftEntry.class, CTSpriteShiftEntry.class);
                ctor.setAccessible(true);
                return ctor.newInstance(original, shift, topShift, innerShift);
            } catch (Exception e) {
                CreateNuclearPower.LOGGER.error("Failed to create FluidTankModel for " + textureBase, e);
                return original;
            }
        });
    }

    private static void copyNuclearBlazeModel(Map<ModelResourceLocation, BakedModel> models) {
        for (Map.Entry<ModelResourceLocation, BakedModel> entry : models.entrySet()) {
            ModelResourceLocation loc = entry.getKey();
            if (!"create".equals(loc.id().getNamespace())) continue;
            if (!loc.id().getPath().endsWith("blaze_burner")) continue;
            String variant = loc.variant();
            if (variant.contains("blaze=seething")) {
                String nuclearVariant = variant.replace("blaze=seething", "blaze=nuclear");
                ModelResourceLocation nuclearLoc = new ModelResourceLocation(loc.id(), nuclearVariant);
                if (!models.containsKey(nuclearLoc)) {
                    BakedModel seethingModel = entry.getValue();
                    if (seethingModel != null) {
                        models.put(nuclearLoc, seethingModel);
                    }
                }
            }
        }
    }

    private static CTSpriteShiftEntry getCT(String base, String connected) {
        return CTSpriteShifter.getCT(AllCTTypes.RECTANGLE,
                ResourceLocation.fromNamespaceAndPath(CreateNuclearPower.MOD_ID, base),
                ResourceLocation.fromNamespaceAndPath(CreateNuclearPower.MOD_ID, connected));
    }
}
