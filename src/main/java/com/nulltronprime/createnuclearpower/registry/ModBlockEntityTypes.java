package com.nulltronprime.createnuclearpower.registry;

import com.nulltronprime.createnuclearpower.CreateNuclearPower;
import com.nulltronprime.createnuclearpower.block.CreativeGasTankBlockEntity;
import com.nulltronprime.createnuclearpower.block.GasPipeBlockEntity;
import com.nulltronprime.createnuclearpower.block.GasTankBlockEntity;
import com.nulltronprime.createnuclearpower.block.GasPumpBlockEntity;
import com.nulltronprime.createnuclearpower.block.ReactionChamberBlockEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Supplier;

public class ModBlockEntityTypes {

    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITY_TYPES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, CreateNuclearPower.MOD_ID);

    public static final Supplier<BlockEntityType<GasTankBlockEntity>> GAS_TANK =
            BLOCK_ENTITY_TYPES.register("gas_tank",
                    () -> BlockEntityType.Builder.of(GasTankBlockEntity::new,
                            ModBlocks.GAS_TANK.get()).build(null));

    public static final Supplier<BlockEntityType<GasPipeBlockEntity>> GAS_PIPE =
            BLOCK_ENTITY_TYPES.register("gas_pipe",
                    () -> BlockEntityType.Builder.of(GasPipeBlockEntity::new,
                            ModBlocks.GAS_PIPE.get()).build(null));

    public static final Supplier<BlockEntityType<GasPumpBlockEntity>> GAS_PUMP =
            BLOCK_ENTITY_TYPES.register("gas_pump",
                    () -> BlockEntityType.Builder.of(GasPumpBlockEntity::new,
                            ModBlocks.GAS_PUMP.get()).build(null));

    public static final Supplier<BlockEntityType<CreativeGasTankBlockEntity>> CREATIVE_GAS_TANK =
            BLOCK_ENTITY_TYPES.register("creative_gas_tank",
                    () -> BlockEntityType.Builder.of(CreativeGasTankBlockEntity::new,
                            ModBlocks.CREATIVE_GAS_TANK.get()).build(null));

    public static final Supplier<BlockEntityType<ReactionChamberBlockEntity>> REACTION_CHAMBER =
            BLOCK_ENTITY_TYPES.register("reaction_chamber",
                    () -> BlockEntityType.Builder.of(ReactionChamberBlockEntity::new,
                            ModBlocks.REACTION_CHAMBER.get()).build(null));
}
