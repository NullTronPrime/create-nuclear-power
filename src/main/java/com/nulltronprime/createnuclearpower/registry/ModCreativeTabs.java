package com.nulltronprime.createnuclearpower.registry;

import com.nulltronprime.createnuclearpower.CreateNuclearPower;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModCreativeTabs {

    public static final DeferredRegister<CreativeModeTab> CREATIVE_MODE_TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, CreateNuclearPower.MOD_ID);

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> EXAMPLE_TAB =
            CREATIVE_MODE_TABS.register("example_tab", () ->
                    CreativeModeTab.builder()
                            .title(Component.translatable("itemGroup." + CreateNuclearPower.MOD_ID + ".example_tab"))
                            .withTabsBefore(CreativeModeTabs.COMBAT)
                            .icon(() -> ModItems.EXAMPLE_GEM.get().getDefaultInstance())
                            .displayItems((parameters, output) -> {
                                output.accept(ModItems.EXAMPLE_GEM.get());
                                output.accept(ModItems.EXAMPLE_RAW_ORE.get());
                                output.accept(ModItems.EXAMPLE_SWORD.get());
                                output.accept(ModItems.EXAMPLE_ORE_ITEM.get());
                                output.accept(ModItems.EXAMPLE_BLOCK_ITEM.get());
                                output.accept(ModItems.GAS_TANK_ITEM.get());
                                output.accept(ModItems.CREATIVE_GAS_TANK_ITEM.get());
                                output.accept(ModItems.GAS_PIPE_ITEM.get());
                                output.accept(ModItems.GAS_PUMP_ITEM.get());
                                output.accept(ModItems.ANDESITE_CENTRIFUGE_ITEM.get());
                                output.accept(ModItems.REACTION_CHAMBER_ITEM.get());
                                output.accept(ModItems.PRECISION_BURNER_ITEM.get());
                                output.accept(ModItems.RELIEF_VALVE_ITEM.get());
                                output.accept(ModItems.TEST_HEATER_ITEM.get());
                                output.accept(ModItems.CENTRIFUGE_BASE_ITEM.get());
                                output.accept(ModItems.CENTRIFUGE_CYLINDER_ITEM.get());
                                output.accept(ModItems.CENTRIFUGE_MANIFOLD_ITEM.get());
                                output.accept(ModItems.FLUORINE_GAS_BUCKET.get());
                                output.accept(ModItems.HYDROGEN_GAS_BUCKET.get());
                                output.accept(ModItems.NITROGEN_GAS_BUCKET.get());
                                output.accept(ModItems.NITROGEN_DIOXIDE_GAS_BUCKET.get());
                                output.accept(ModItems.URANIUM_HEXAFLUORIDE_GAS_BUCKET.get());
                                output.accept(ModItems.HELIUM_GAS_BUCKET.get());
                                output.accept(ModItems.AMMONIA_GAS_BUCKET.get());
                                output.accept(ModItems.NITROGEN_MONOXIDE_GAS_BUCKET.get());
                                output.accept(ModItems.OXYGEN_GAS_BUCKET.get());
                                output.accept(ModItems.HYDROGEN_FLUORIDE_GAS_BUCKET.get());
                                output.accept(ModItems.SULFUR_DIOXIDE_GAS_BUCKET.get());
                                output.accept(ModItems.SULFUR_TRIOXIDE_GAS_BUCKET.get());
                                output.accept(ModItems.SULFURIC_ACID_BUCKET.get());
                                output.accept(ModItems.NITRIC_ACID_BUCKET.get());
                                output.accept(ModItems.DISTILLED_WATER_BUCKET.get());
                                output.accept(ModItems.ZIRCONIUM_SILICATE_DUST.get());
                                output.accept(ModItems.CADMIUM_DUST.get());
                                output.accept(ModItems.CALCIUM_FLUORIDE_DUST.get());
                                output.accept(ModItems.CALCIUM_SULFATE_DUST.get());
                                output.accept(ModItems.CRUSHED_INDIUM.get());
                                output.accept(ModItems.LITHIUM_NITRATE.get());
                                output.accept(ModItems.URANIUM_DIOXIDE_POWDER.get());
                                output.accept(ModItems.URANIUM_TETRAFLUORIDE_POWDER.get());
                                output.accept(ModItems.URANIUM_TRIOXIDE_POWDER.get());
                                output.accept(ModItems.URANYL_NITRATE.get());
                            })
                            .build()
            );
}
