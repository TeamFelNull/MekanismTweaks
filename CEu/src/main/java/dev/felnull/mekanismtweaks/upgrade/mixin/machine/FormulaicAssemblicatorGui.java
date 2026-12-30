package dev.felnull.mekanismtweaks.upgrade.mixin.machine;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import mekanism.client.gui.machine.GuiFormulaicAssemblicator;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = GuiFormulaicAssemblicator.class, remap = false)
public class FormulaicAssemblicatorGui {

    @ModifyExpressionValue(method = "/^lambda\\$addGuiElements\\$/", at = @At(value = "FIELD", target = "Lmekanism/common/tile/machine/TileEntityFormulaicAssemblicator;ticksRequired:I", opcode = Opcodes.GETFIELD))
    private int toMakeScaledProgress(int ticksRequired) {
        return ticksRequired > 0 ? ticksRequired : 20;
    }

}
