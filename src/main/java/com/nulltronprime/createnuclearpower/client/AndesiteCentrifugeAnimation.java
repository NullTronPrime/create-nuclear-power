package com.nulltronprime.createnuclearpower.client;

import com.nulltronprime.createnuclearpower.block.AndesiteCentrifugeBlock;
import com.nulltronprime.createnuclearpower.block.AndesiteCentrifugeBlockEntity;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;
import net.createmod.catnip.animation.AnimationTickHolder;
import net.minecraft.core.Direction;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;

public class AndesiteCentrifugeAnimation extends AnimationController<AndesiteCentrifugeBlockEntity> {

    private static final RawAnimation RUNNING = RawAnimation.begin().thenLoop("running");
    private static final double LOOP_TICKS = 200;
    private static final double SHAFT_DEGREES_PER_LOOP = 3600;
    private static final double DEGREES_PER_TICK_AND_RPM = 0.3;

    public AndesiteCentrifugeAnimation(AndesiteCentrifugeBlockEntity centrifuge) {
        super(centrifuge, "running", 0, state -> state.setAndContinue(RUNNING));
    }

    @Override
    protected double adjustTick(double tick) {
        return shouldResetTick ? super.adjustTick(tick) : loopPosition();
    }

    private double loopPosition() {
        Direction inward = animatable.getBlockState().getValue(AndesiteCentrifugeBlock.HORIZONTAL_FACING).getClockWise();
        double time = AnimationTickHolder.getRenderTime(animatable.getLevel());
        double offset = KineticBlockEntityRenderer.getRotationOffsetForPosition(animatable, animatable.getBlockPos(), inward.getAxis());
        double degrees = (time * animatable.getSpeed() * DEGREES_PER_TICK_AND_RPM + offset) * inward.getAxisDirection().getStep();
        double turned = degrees % SHAFT_DEGREES_PER_LOOP;
        if (turned < 0)
            turned += SHAFT_DEGREES_PER_LOOP;
        return turned / SHAFT_DEGREES_PER_LOOP * LOOP_TICKS;
    }
}
