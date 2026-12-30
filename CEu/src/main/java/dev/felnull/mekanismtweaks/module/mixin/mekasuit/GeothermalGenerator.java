package dev.felnull.mekanismtweaks.module.mixin.mekasuit;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.module.ModuleEffect;
import mekanism.common.util.MekanismUtils;
import mekanism.common.util.MekanismUtils.FluidInDetails;
import mekanism.generators.common.content.gear.mekasuit.ModuleGeothermalGeneratorUnit;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.math.AxisAlignedBB;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.Mixin;

import java.util.HashMap;
import java.util.Map;
import java.util.function.UnaryOperator;

/** Generates from the hottest there is: any hot fluid, not only those of lava's material, fire, and the Nether as Heat Generator does. */
@Mixin(value = ModuleGeothermalGeneratorUnit.class, remap = false)
class GeothermalGenerator {

    @ModifyVariable(method = "tickServer", at = @At("STORE"), ordinal = 0)
    private double startFromDimension(double highestScaledDegrees, @Local(argsOnly = true) EntityPlayer player) {
        return Math.max(highestScaledDegrees, ModuleEffect.ambientDegrees(player.world));
    }

    @WrapOperation(method = "tickServer", at = @At(value = "INVOKE", target = "Lmekanism/common/util/MekanismUtils;getFluidsIn(Lnet/minecraft/entity/player/EntityPlayer;Ljava/util/function/UnaryOperator;Lnet/minecraft/block/material/Material;)Ljava/util/Map;"))
    private Map<Block, FluidInDetails> findAllFluids(EntityPlayer player, UnaryOperator<AxisAlignedBB> modifyBoundingBox, Material material, Operation<Map<Block, FluidInDetails>> original) {
        Map<Block, FluidInDetails> fluids = new HashMap<>(original.call(player, modifyBoundingBox, material));
        for (Material other : ModuleEffect.fluidMaterials(player.world, modifyBoundingBox.apply(player.getEntityBoundingBox())))
            if (other != material) fluids.putAll(MekanismUtils.getFluidsIn(player, modifyBoundingBox, other));
        return fluids;
    }

}
