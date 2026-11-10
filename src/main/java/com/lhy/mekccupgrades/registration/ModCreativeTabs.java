package com.lhy.mekccupgrades.registration;

import com.lhy.mekccupgrades.MekConfigCardUpgradesMod;
import mekanism.common.registries.MekanismItems;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

public final class ModCreativeTabs {
    public static final DeferredRegister<CreativeModeTab> CREATIVE_MODE_TABS =
          DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MekConfigCardUpgradesMod.MOD_ID);

    public static final RegistryObject<CreativeModeTab> MAIN = CREATIVE_MODE_TABS.register("main",
          () -> CreativeModeTab.builder()
                .title(Component.translatable("itemGroup.mekccupgrades"))
                .icon(() -> new ItemStack(MekanismItems.CONFIGURATION_CARD.get()))
                .displayItems((parameters, output) -> output.accept(ModItems.CARD_SLOT_BAG.get()))
                .build());

    private ModCreativeTabs() {
    }
}
