package com.nulltronprime.createnuclearpower.block;

import com.simibubi.create.content.fluids.PipeConnection;
import net.minecraft.core.Direction;
import net.neoforged.neoforge.fluids.FluidStack;

public class NuclearPipeConnection extends PipeConnection {

    private static final int AMOUNT_MULTIPLIER = 16;

    public NuclearPipeConnection(Direction side) {
        super(side);
    }

    @Override
    public FluidStack provideOutboundFlow() {
        FluidStack stack = super.provideOutboundFlow();
        if (!stack.isEmpty() && stack.getAmount() > 0) {
            stack.setAmount(stack.getAmount() * AMOUNT_MULTIPLIER);
        }
        return stack;
    }
}
