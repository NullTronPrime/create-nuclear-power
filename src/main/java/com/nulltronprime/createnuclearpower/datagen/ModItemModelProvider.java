package com.nulltronprime.createnuclearpower.datagen;

import com.nulltronprime.createnuclearpower.CreateNuclearPower;
import com.nulltronprime.createnuclearpower.registry.ModItems;
import net.minecraft.data.PackOutput;
import net.neoforged.neoforge.client.model.generators.ItemModelProvider;
import net.neoforged.neoforge.common.data.ExistingFileHelper;

public class ModItemModelProvider extends ItemModelProvider {

    public ModItemModelProvider(PackOutput output, ExistingFileHelper existingFileHelper) {
        super(output, CreateNuclearPower.MOD_ID, existingFileHelper);
    }

    @Override
    protected void registerModels() {
        basicItem(ModItems.EXAMPLE_GEM.get());
        basicItem(ModItems.EXAMPLE_RAW_ORE.get());

        handheld(ModItems.EXAMPLE_SWORD.get());
    }

    private void handheld(net.minecraft.world.item.Item item) {
        withExistingParent(
                net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item).getPath(),
                "item/handheld"
        ).texture("layer0", modLoc("item/" +
                net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item).getPath()));
    }
}
