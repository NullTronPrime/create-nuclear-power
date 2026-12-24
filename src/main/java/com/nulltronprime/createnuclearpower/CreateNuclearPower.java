package com.nulltronprime.createnuclearpower;

import com.nulltronprime.createnuclearpower.block.CreativeGasTankBlockEntity;
import com.nulltronprime.createnuclearpower.block.GasTankBlockEntity;
import com.nulltronprime.createnuclearpower.block.ReactionChamberBlockEntity;
import com.nulltronprime.createnuclearpower.client.CNPClient;
import com.nulltronprime.createnuclearpower.client.CNPModels;
import com.nulltronprime.createnuclearpower.client.GasPumpRenderer;
import com.nulltronprime.createnuclearpower.client.ReactionChamberRenderer;
import com.nulltronprime.createnuclearpower.registry.ModBlockEntityTypes;
import com.nulltronprime.createnuclearpower.registry.ModBlocks;
import com.nulltronprime.createnuclearpower.registry.ModCreativeTabs;
import com.nulltronprime.createnuclearpower.registry.ModFluidTypes;
import com.nulltronprime.createnuclearpower.registry.ModFluids;
import com.nulltronprime.createnuclearpower.registry.ModItems;
import com.mojang.logging.LogUtils;
import com.simibubi.create.content.kinetics.base.SingleAxisRotatingVisual;
import dev.engine_room.flywheel.lib.visualization.SimpleBlockEntityVisualizer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import org.slf4j.Logger;

@Mod(CreateNuclearPower.MOD_ID)
public class CreateNuclearPower {

    public static final String MOD_ID = "create_nuclear_power";
    public static final Logger LOGGER = LogUtils.getLogger();

    public CreateNuclearPower(IEventBus modEventBus, ModContainer modContainer) {
        ModBlocks.BLOCKS.register(modEventBus);
        ModItems.ITEMS.register(modEventBus);
        ModFluidTypes.FLUID_TYPES.register(modEventBus);
        ModFluids.FLUIDS.register(modEventBus);
        ModBlockEntityTypes.BLOCK_ENTITY_TYPES.register(modEventBus);
        ModCreativeTabs.CREATIVE_MODE_TABS.register(modEventBus);

        modEventBus.addListener(this::commonSetup);
        modEventBus.addListener(this::clientSetup);
        modEventBus.addListener(this::registerBERs);
        modEventBus.addListener(this::registerCapabilities);
        modEventBus.addListener(ModelEvent.RegisterAdditional.class, CNPClient::onRegisterAdditional);
        modEventBus.addListener(ModelEvent.ModifyBakingResult.class, CNPClient::onModelBake);

        modContainer.registerConfig(ModConfig.Type.COMMON, CNPConfig.SPEC);
    }

    private void commonSetup(final FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            com.simibubi.create.api.stress.BlockStressValues.IMPACTS.register(
                    ModBlocks.GAS_PUMP.get(), () -> 4.0);
        });
        LOGGER.info("{} common setup complete.", MOD_ID);
    }

    private void clientSetup(final FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
			SimpleBlockEntityVisualizer.builder(ModBlockEntityTypes.GAS_PUMP.get())
					.factory(SingleAxisRotatingVisual.ofZ(CNPModels.GAS_PUMP_COG))
					.skipVanillaRender($ -> true)
					.apply();
		});
        LOGGER.info("{} client setup complete.", MOD_ID);
    }

    private void registerBERs(final EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModBlockEntityTypes.GAS_TANK.get(),
                com.nulltronprime.createnuclearpower.client.GasTankRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntityTypes.CREATIVE_GAS_TANK.get(),
                com.nulltronprime.createnuclearpower.client.GasTankRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntityTypes.GAS_PUMP.get(),
                GasPumpRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntityTypes.REACTION_CHAMBER.get(),
                ReactionChamberRenderer::new);
    }

    private void registerCapabilities(final RegisterCapabilitiesEvent event) {
        GasTankBlockEntity.registerCapabilities(event);
        CreativeGasTankBlockEntity.registerCapabilities(event);
        ReactionChamberBlockEntity.registerCapabilities(event);
    }
}
