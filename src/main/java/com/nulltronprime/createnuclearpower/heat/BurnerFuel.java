package com.nulltronprime.createnuclearpower.heat;

import com.nulltronprime.createnuclearpower.CreateNuclearPower;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

public enum BurnerFuel {

    WOOD("wood", 500, 6.0),
    COAL("coal", 800, 10.0),
    BLAZE("blaze", 1400, 20.0);

    public static final int HOTTEST_CELSIUS = BLAZE.maxCelsius;

    private final String id;
    private final int maxCelsius;
    private final double power;
    private final TagKey<Item> tag;

    BurnerFuel(String id, int maxCelsius, double power) {
        this.id = id;
        this.maxCelsius = maxCelsius;
        this.power = power;
        this.tag = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(
                CreateNuclearPower.MOD_ID, "burner_fuel/" + id));
    }

    public String getId() {
        return id;
    }

    public int getMaxCelsius() {
        return maxCelsius;
    }

    public double getPower() {
        return power;
    }

    public TagKey<Item> getTag() {
        return tag;
    }

    public double heatOf(ItemStack stack) {
        return Math.max(0, stack.getBurnTime(null)) * power;
    }

    @Nullable
    public static BurnerFuel of(ItemStack stack) {
        if (stack.isEmpty())
            return null;
        for (BurnerFuel fuel : values()) {
            if (stack.is(fuel.tag))
                return fuel.heatOf(stack) > 0.0 ? fuel : null;
        }
        return null;
    }

    @Nullable
    public static BurnerFuel byId(String id) {
        for (BurnerFuel fuel : values()) {
            if (fuel.id.equals(id))
                return fuel;
        }
        return null;
    }
}
