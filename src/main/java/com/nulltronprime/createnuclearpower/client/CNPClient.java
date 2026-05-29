package com.nulltronprime.createnuclearpower.client;

import com.nulltronprime.createnuclearpower.CreateNuclearPower;
import com.nulltronprime.createnuclearpower.registry.ModBlocks;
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

public class CNPClient {

    public static void onModelBake(ModelEvent.ModifyBakingResult event) {
        List<ModelResourceLocation> locations = ModelSwapper.getAllBlockStateModelLocations(
                ModBlocks.NUCLEAR_FLUID_TANK.get());

        var tankShift = getCT("block/nuclear_fluid_tank", "block/nuclear_fluid_tank_connected");
        var topShift = getCT("block/nuclear_fluid_tank_top", "block/nuclear_fluid_tank_top_connected");
        var innerShift = getCT("block/nuclear_fluid_tank_inner", "block/nuclear_fluid_tank_inner_connected");

        ModelSwapper.swapModels(event.getModels(), locations, original -> {
            try {
                Constructor<FluidTankModel> ctor = FluidTankModel.class.getDeclaredConstructor(
                        BakedModel.class, CTSpriteShiftEntry.class, CTSpriteShiftEntry.class, CTSpriteShiftEntry.class);
                ctor.setAccessible(true);
                return ctor.newInstance(original, tankShift, topShift, innerShift);
            } catch (Exception e) {
                CreateNuclearPower.LOGGER.error("Failed to create FluidTankModel", e);
                return original;
            }
        });
    }

    private static CTSpriteShiftEntry getCT(String base, String connected) {
        return CTSpriteShifter.getCT(AllCTTypes.RECTANGLE,
                ResourceLocation.fromNamespaceAndPath(CreateNuclearPower.MOD_ID, base),
                ResourceLocation.fromNamespaceAndPath(CreateNuclearPower.MOD_ID, connected));
    }
}
