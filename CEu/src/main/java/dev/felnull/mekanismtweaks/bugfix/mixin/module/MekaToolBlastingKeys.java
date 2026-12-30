package dev.felnull.mekanismtweaks.bugfix.mixin.module;

import mekanism.api.gear.ICustomModule;
import mekanism.api.gear.IModule;
import mekanism.api.gear.config.IModuleConfigItem;
import mekanism.common.MekanismLang;
import mekanism.common.content.gear.mekatool.ModuleBlastingUnit;
import mekanism.common.content.gear.mekatool.ModuleBlastingUnit.BlastRadius;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.text.ITextComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(value = ModuleBlastingUnit.class, remap = false)
abstract class MekaToolBlastingKeys implements ICustomModule<ModuleBlastingUnit> {

    @Shadow private IModuleConfigItem<BlastRadius> blastRadius;

    @Override
    public void changeMode(IModule<ModuleBlastingUnit> module, EntityPlayer player, ItemStack stack, int shift, boolean displayChangeMessage) {
        BlastRadius current = blastRadius.get();
        BlastRadius next = BlastRadius.values()[Math.floorMod(current.ordinal() + shift, module.getInstalledCount() + 1)];
        if (current == next) return;
        blastRadius.set(next);
        if (displayChangeMessage) module.displayModeChange(player, MekanismLang.MODULE_BLAST_RADIUS.getTranslationKey(), next);
    }

    @Override
    public ITextComponent getModeScrollComponent(IModule<ModuleBlastingUnit> module, ItemStack stack) {
        return blastRadius.get().sliceName();
    }

}
