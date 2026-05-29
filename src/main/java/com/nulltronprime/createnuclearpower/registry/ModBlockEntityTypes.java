package com.nulltronprime.createnuclearpower.registry;

import com.nulltronprime.createnuclearpower.CreateNuclearPower;
import com.nulltronprime.createnuclearpower.block.NuclearFluidTankBlockEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Supplier;

public class ModBlockEntityTypes {

    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITY_TYPES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, CreateNuclearPower.MOD_ID);

    public static final Supplier<BlockEntityType<NuclearFluidTankBlockEntity>> NUCLEAR_FLUID_TANK =
            BLOCK_ENTITY_TYPES.register("nuclear_fluid_tank",
                    () -> BlockEntityType.Builder.of(NuclearFluidTankBlockEntity::new,
                            ModBlocks.NUCLEAR_FLUID_TANK.get()).build(null));
}
