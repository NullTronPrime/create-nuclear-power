package com.nulltronprime.createnuclearpower.mixin;

import com.simibubi.create.content.processing.burner.BlazeBurnerBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BlazeBurnerBlock.HeatLevel.class)
public class HeatLevelMixin {

    @Inject(method = "<clinit>", at = @At("TAIL"))
    private static void cnp$addNuclear(CallbackInfo ci) {
        try {
            java.lang.reflect.Field unsafeField = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
            unsafeField.setAccessible(true);
            sun.misc.Unsafe unsafe = (sun.misc.Unsafe) unsafeField.get(null);

            BlazeBurnerBlock.HeatLevel nuclear = (BlazeBurnerBlock.HeatLevel) unsafe.allocateInstance(BlazeBurnerBlock.HeatLevel.class);

            long nameOffset = unsafe.objectFieldOffset(java.lang.Enum.class.getDeclaredField("name"));
            unsafe.putObject(nuclear, nameOffset, "NUCLEAR");

            long ordinalOffset = unsafe.objectFieldOffset(java.lang.Enum.class.getDeclaredField("ordinal"));
            unsafe.putInt(nuclear, ordinalOffset, 5);

            java.lang.reflect.Field valuesField = BlazeBurnerBlock.HeatLevel.class.getDeclaredField("$VALUES");
            long valuesOffset = unsafe.staticFieldOffset(valuesField);
            Object oldBase = unsafe.getObject(unsafe.staticFieldBase(valuesField), valuesOffset);
            BlazeBurnerBlock.HeatLevel[] oldValues = (BlazeBurnerBlock.HeatLevel[]) oldBase;
            BlazeBurnerBlock.HeatLevel[] newValues = java.util.Arrays.copyOf(oldValues, oldValues.length + 1);
            newValues[oldValues.length] = nuclear;
            unsafe.putObject(unsafe.staticFieldBase(valuesField), valuesOffset, newValues);
        } catch (Exception e) {
            throw new RuntimeException("Failed to add NUCLEAR HeatLevel", e);
        }
    }
}
