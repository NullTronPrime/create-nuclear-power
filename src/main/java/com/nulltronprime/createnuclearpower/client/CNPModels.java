package com.nulltronprime.createnuclearpower.client;

import com.nulltronprime.createnuclearpower.CreateNuclearPower;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.minecraft.resources.ResourceLocation;

public class CNPModels {
    public static final PartialModel BLAZE_HEAT_SUPER_NUCLEAR = PartialModel.of(
        ResourceLocation.fromNamespaceAndPath(CreateNuclearPower.MOD_ID,
            "block/blaze_burner/blaze/super_nuclear"));
    public static final PartialModel BLAZE_HEAT_SUPER_NUCLEAR_ACTIVE = PartialModel.of(
        ResourceLocation.fromNamespaceAndPath(CreateNuclearPower.MOD_ID,
            "block/blaze_burner/blaze/super_nuclear_active"));
    public static final PartialModel GAS_PUMP_COG = PartialModel.of(
        ResourceLocation.fromNamespaceAndPath(CreateNuclearPower.MOD_ID,
            "block/gas_pump/cog"));
    public static final PartialModel CENTRIFUGE_ROTOR = PartialModel.of(
        ResourceLocation.fromNamespaceAndPath(CreateNuclearPower.MOD_ID,
            "block/centrifuge_rotor"));
}
