package dev.felnull.mekanismtweaks.bugfix.mixin;

import com.jerry.mekextras.common.block.BlockExtraChemicalTank;
import com.jerry.mekextras.common.block.BlockExtraFluidTank;
import com.jerry.mekextras.common.item.ItemBlockExtraMachine;
import com.jerry.mekextras.common.tier.CTTier;
import com.jerry.mekextras.common.tier.FTTier;
import dev.felnull.mekanismtweaks.RequiresMod;
import mekanism.api.functions.ConstantPredicates;
import mekanism.api.math.MathUtils;
import mekanism.common.capabilities.ItemCapabilityWrapper;
import mekanism.common.capabilities.fluid.item.RateLimitFluidHandler;
import mekanism.common.capabilities.gas.item.RateLimitGasHandler;
import net.minecraft.block.Block;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.common.capabilities.ICapabilityProvider;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@RequiresMod("mekanism_extras")
@Mixin(value = ItemBlockExtraMachine.class, remap = false)
class ExtraTankCapabilities {

    @Inject(method = "initCapabilities", at = @At("RETURN"), cancellable = true)
    private void addTankHandler(ItemStack stack, NBTTagCompound nbt, CallbackInfoReturnable<ICapabilityProvider> cir) {
        if (cir.getReturnValue() != null) return;
        Block block = ((ItemBlockExtraMachine) (Object) this).getBlock();
        if (block instanceof BlockExtraChemicalTank) {
            CTTier tier = ((BlockExtraChemicalTank) block).getTier();
            cir.setReturnValue(new ItemCapabilityWrapper(stack, RateLimitGasHandler.create(() -> MathUtils.clampToInt(tier.getOutput()),
                    () -> MathUtils.clampToInt(tier.getStorage()), ConstantPredicates.alwaysTrueBi(), ConstantPredicates.alwaysTrueBi(),
                    gas -> !gas.getGas().isRadiation(), "gasStored")));
        } else if (block instanceof BlockExtraFluidTank) {
            FTTier tier = ((BlockExtraFluidTank) block).getTier();
            cir.setReturnValue(new ItemCapabilityWrapper(stack, RateLimitFluidHandler.create(tier::getOutput, tier::getStorage,
                    ConstantPredicates.alwaysTrueBi(), ConstantPredicates.alwaysTrueBi(), ConstantPredicates.alwaysTrue(), "fluidTank")));
        }
    }

}
