package dev.felnull.mekanismtweaks.bugfix.mixin;

import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.bugfix.FluidBox;
import mekanism.client.render.MekanismRenderer.DisplayInteger;
import mekanism.client.render.tileentity.RenderDynamicTank;
import mekanism.client.render.tileentity.RenderThermoelectricBoiler;
import mekanism.common.tile.TileEntityBoilerCasing;
import mekanism.common.tile.TileEntityDynamicTank;
import net.minecraft.world.World;
import net.minecraftforge.fluids.Fluid;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = RenderDynamicTank.class, remap = false)
abstract class SeenFluidLevels {

    @Shadow protected abstract int getStages(int height);

    @WrapOperation(method = "renderAModelAt", at = @At(value = "INVOKE", target = "Lmekanism/client/render/tileentity/RenderDynamicTank;getListAndRender(Lmekanism/client/render/tileentity/RenderDynamicTank$RenderData;Lnet/minecraftforge/fluids/Fluid;Lnet/minecraft/world/World;)[Lmekanism/client/render/MekanismRenderer$DisplayInteger;"))
    private DisplayInteger[] listNone(RenderDynamicTank renderer, RenderDynamicTank.RenderData data, Fluid fluid, World world, Operation<DisplayInteger[]> original) {
        return null;
    }

    @Expression("?[?]")
    @WrapOperation(method = "renderAModelAt", at = @At("MIXINEXTRAS:EXPRESSION"))
    private DisplayInteger listLevel(DisplayInteger[] lists, int stage, Operation<DisplayInteger> original, @Local(argsOnly = true) TileEntityDynamicTank tileEntity, @Local RenderDynamicTank.RenderData data) {
        return FluidBox.get(tileEntity.structure.fluidStored.getFluid(), data.length, data.height - 2, data.width, stage, getStages(data.height));
    }

    @Inject(method = "resetDisplayInts", at = @At("HEAD"))
    private static void clearBoxes(CallbackInfo ci) {
        FluidBox.clear();
    }

}

@Mixin(value = RenderThermoelectricBoiler.class, remap = false)
abstract class SeenBoilerLevels {

    @Shadow protected abstract int getStages(int height);

    @WrapOperation(method = "renderAModelAt", at = @At(value = "INVOKE", target = "Lmekanism/client/render/tileentity/RenderThermoelectricBoiler;getLowerDisplay(Lmekanism/client/render/tileentity/RenderDynamicTank$RenderData;Lnet/minecraftforge/fluids/Fluid;Lnet/minecraft/world/World;)[Lmekanism/client/render/MekanismRenderer$DisplayInteger;"))
    private DisplayInteger[] listNone(RenderThermoelectricBoiler renderer, RenderDynamicTank.RenderData data, Fluid fluid, World world, Operation<DisplayInteger[]> original) {
        return null;
    }

    @Expression("?[?]")
    @WrapOperation(method = "renderAModelAt", at = @At("MIXINEXTRAS:EXPRESSION"))
    private DisplayInteger listLevel(DisplayInteger[] lists, int stage, Operation<DisplayInteger> original, @Local(argsOnly = true) TileEntityBoilerCasing tileEntity, @Local(ordinal = 0) RenderDynamicTank.RenderData data) {
        return FluidBox.get(tileEntity.structure.waterStored.getFluid(), data.length, data.height, data.width, stage, getStages(data.height));
    }

}
