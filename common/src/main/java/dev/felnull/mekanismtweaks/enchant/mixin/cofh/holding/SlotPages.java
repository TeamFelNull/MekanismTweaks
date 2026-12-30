package dev.felnull.mekanismtweaks.enchant.mixin.cofh.holding;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.felnull.mekanismtweaks.enchant.Holding;
import net.minecraft.inventory.Slot;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.util.function.BooleanSupplier;

@Mixin(Slot.class)
public class SlotPages implements Holding.PageSlot {

    @Unique private BooleanSupplier nin$shown;

    @Override
    public void nin$setShown(BooleanSupplier shown) {
        nin$shown = shown;
    }

    @SideOnly(Side.CLIENT)
    @ModifyReturnValue(method = "isEnabled", at = @At("RETURN"))
    private boolean showOnPage(boolean original) {
        return original && (nin$shown == null || nin$shown.getAsBoolean());
    }

}
