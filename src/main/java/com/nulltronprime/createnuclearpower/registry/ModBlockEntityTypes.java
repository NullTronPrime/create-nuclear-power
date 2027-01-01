package com.nulltronprime.createnuclearpower.registry;

import com.nulltronprime.createnuclearpower.CreateNuclearPower;
import com.nulltronprime.createnuclearpower.block.CentrifugeBaseBlockEntity;
import com.nulltronprime.createnuclearpower.block.CentrifugeCylinderBlockEntity;
import com.nulltronprime.createnuclearpower.block.CentrifugeManifoldBlockEntity;
import com.nulltronprime.createnuclearpower.block.CreativeGasTankBlockEntity;
import com.nulltronprime.createnuclearpower.block.GasPipeBlockEntity;
import com.nulltronprime.createnuclearpower.block.AndesiteCentrifugeBlockEntity;
import com.nulltronprime.createnuclearpower.block.GasTankBlockEntity;
import com.nulltronprime.createnuclearpower.block.GasPumpBlockEntity;
import com.nulltronprime.createnuclearpower.block.ReactionChamberBlockEntity;
import com.nulltronprime.createnuclearpower.block.PrecisionBurnerBlockEntity;
import com.nulltronprime.createnuclearpower.block.ReliefValveBlockEntity;
import com.nulltronprime.createnuclearpower.block.TestHeaterBlockEntity;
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

    public static final Supplier<BlockEntityType<AndesiteCentrifugeBlockEntity>> ANDESITE_CENTRIFUGE =
            BLOCK_ENTITY_TYPES.register("andesite_centrifuge",
                    () -> BlockEntityType.Builder.of(AndesiteCentrifugeBlockEntity::new,
                            ModBlocks.ANDESITE_CENTRIFUGE.get()).build(null));

    public static final Supplier<BlockEntityType<CreativeGasTankBlockEntity>> CREATIVE_GAS_TANK =
            BLOCK_ENTITY_TYPES.register("creative_gas_tank",
                    () -> BlockEntityType.Builder.of(CreativeGasTankBlockEntity::new,
                            ModBlocks.CREATIVE_GAS_TANK.get()).build(null));

    public static final Supplier<BlockEntityType<ReactionChamberBlockEntity>> REACTION_CHAMBER =
            BLOCK_ENTITY_TYPES.register("reaction_chamber",
                    () -> BlockEntityType.Builder.of(ReactionChamberBlockEntity::new,
                            ModBlocks.REACTION_CHAMBER.get()).build(null));

    public static final Supplier<BlockEntityType<TestHeaterBlockEntity>> TEST_HEATER =
            BLOCK_ENTITY_TYPES.register("test_heater",
                    () -> BlockEntityType.Builder.of(TestHeaterBlockEntity::new,
                            ModBlocks.TEST_HEATER.get()).build(null));

    public static final Supplier<BlockEntityType<PrecisionBurnerBlockEntity>> PRECISION_BURNER =
            BLOCK_ENTITY_TYPES.register("precision_burner",
                    () -> BlockEntityType.Builder.of(PrecisionBurnerBlockEntity::new,
                            ModBlocks.PRECISION_BURNER.get()).build(null));

    public static final Supplier<BlockEntityType<ReliefValveBlockEntity>> RELIEF_VALVE =
            BLOCK_ENTITY_TYPES.register("relief_valve",
                    () -> BlockEntityType.Builder.of(ReliefValveBlockEntity::new,
                            ModBlocks.RELIEF_VALVE.get()).build(null));

    public static final Supplier<BlockEntityType<CentrifugeBaseBlockEntity>> CENTRIFUGE_BASE =
            BLOCK_ENTITY_TYPES.register("centrifuge_base",
                    () -> BlockEntityType.Builder.of(CentrifugeBaseBlockEntity::new,
                            ModBlocks.CENTRIFUGE_BASE.get()).build(null));

    public static final Supplier<BlockEntityType<CentrifugeCylinderBlockEntity>> CENTRIFUGE_CYLINDER =
            BLOCK_ENTITY_TYPES.register("centrifuge_cylinder",
                    () -> BlockEntityType.Builder.of(CentrifugeCylinderBlockEntity::new,
                            ModBlocks.CENTRIFUGE_CYLINDER.get()).build(null));

    public static final Supplier<BlockEntityType<CentrifugeManifoldBlockEntity>> CENTRIFUGE_MANIFOLD =
            BLOCK_ENTITY_TYPES.register("centrifuge_manifold",
                    () -> BlockEntityType.Builder.of(CentrifugeManifoldBlockEntity::new,
                            ModBlocks.CENTRIFUGE_MANIFOLD.get()).build(null));
}
