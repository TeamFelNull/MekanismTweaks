package dev.felnull.mekanismtweaks.enchant.mixin.cofh.holding.tile;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.RequiresMod;
import dev.felnull.mekanismtweaks.enchant.Holding;
import dev.felnull.mekanismtweaks.enchant.MultiblockHolding;
import dev.felnull.mekanismtweaks.misc.TurbineBlades;
import mekanism.generators.client.gui.GuiIndustrialTurbine;
import mekanism.generators.client.gui.GuiTurbineStats;
import mekanism.generators.client.model.ModelTurbine;
import mekanism.generators.client.render.RenderTurbineRotor;
import mekanism.generators.common.content.turbine.SynchronizedTurbineData;
import mekanism.generators.common.tile.turbine.TileEntityTurbineRotor;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Slice;

/** The screens' numbers, which multiply integers. */
@RequiresMod("mekanismgenerators")
@Mixin(value = {GuiIndustrialTurbine.class, GuiTurbineStats.class}, remap = false)
class TurbineFlowScreen {

    @Definition(id = "lowerVolume", field = "Lmekanism/generators/common/content/turbine/SynchronizedTurbineData;lowerVolume:I")
    @Definition(id = "clientDispersers", field = "Lmekanism/generators/common/content/turbine/SynchronizedTurbineData;clientDispersers:I")
    @Expression("?.lowerVolume * ?.clientDispersers")
    @ModifyExpressionValue(method = "getMaxFlowRate", at = @At("MIXINEXTRAS:EXPRESSION"))
    private int limitFlow(int flow, SynchronizedTurbineData data) {
        return MultiblockHolding.multiply(data.lowerVolume, data.clientDispersers);
    }

}

@RequiresMod("mekanismgenerators")
@Mixin(value = GuiTurbineStats.class, remap = false)
class TurbineStatsScreen {

    @Definition(id = "lowerVolume", local = @Local(type = int.class, name = "lowerVolume"))
    @Definition(id = "dispersers", local = @Local(type = int.class, name = "dispersers"))
    @Expression("lowerVolume * dispersers")
    @ModifyExpressionValue(method = "drawForegroundText", at = @At("MIXINEXTRAS:EXPRESSION"))
    private int limitFlow(int flow, @Local SynchronizedTurbineData data) {
        return MultiblockHolding.multiply(data.lowerVolume, data.clientDispersers);
    }

    @Definition(id = "condensers", field = "Lmekanism/generators/common/content/turbine/SynchronizedTurbineData;condensers:I")
    @Expression("?.condensers * ?")
    @ModifyExpressionValue(method = "drawForegroundText", at = @At("MIXINEXTRAS:EXPRESSION"))
    private int limitWater(int water, @Local SynchronizedTurbineData data) {
        return data.getVentWaterCapacity();
    }

}

@RequiresMod("mekanismgenerators")
@Mixin(value = TileEntityTurbineRotor.class, remap = false)
abstract class TurbineRotorBounds {

    @Shadow public int blades;

    @Shadow public abstract int getPosition();

    /** On its own, longer than Mekanism's 18 blocks high let it be. */
    @SideOnly(Side.CLIENT)
    @ModifyReturnValue(method = "getRenderBoundingBox", at = @At("RETURN"))
    private AxisAlignedBB boundBlades(AxisAlignedBB bounds) {
        double more = TurbineBlades.length(getPosition() * 2 + 1, Math.sqrt(Holding.factor((TileEntity) (Object) this))) - 4;
        return blades > 0 && more > 0 ? bounds.grow(more, 0, more) : bounds;
    }

}

@RequiresMod("mekanismgenerators")
@Mixin(value = RenderTurbineRotor.class, remap = false)
class TurbineBladesLength {

    @WrapOperation(method = "renderAModelAt", at = @At(value = "INVOKE", target = "Lmekanism/generators/client/model/ModelTurbine;render(FI)V"))
    private void lengthenBlades(ModelTurbine model, float size, int index, Operation<Void> original, @Local(argsOnly = true) TileEntityTurbineRotor tileEntity) {
        ((TurbineBlades.Model) model).nin$setLength(Math.sqrt(Holding.factor(tileEntity)));
        original.call(model, size, index);
    }

}

/** The blade is a quarter of a block from the axis, and grows by an eighth with each. */
@RequiresMod("mekanismgenerators")
@Mixin(value = ModelTurbine.class, remap = false)
class TurbineBladesModel implements TurbineBlades.Model {

    @Unique private double nin$length = 1;

    @Override
    public void nin$setLength(double times) {
        nin$length = times;
    }

    @ModifyArg(method = "render", at = @At(value = "INVOKE", target = "Lmekanism/generators/client/model/ModelTurbine;renderBlade(Lnet/minecraft/client/model/ModelRenderer;FFFFF)V"), index = 2, slice = @Slice(to = @At(value = "FIELD", target = "Lmekanism/generators/client/model/ModelTurbine;blade_north:Lnet/minecraft/client/model/ModelRenderer;")))
    private float lengthenAlongX(float scale) {
        return nin$lengthen(scale);
    }

    @ModifyArg(method = "render", at = @At(value = "INVOKE", target = "Lmekanism/generators/client/model/ModelTurbine;renderBlade(Lnet/minecraft/client/model/ModelRenderer;FFFFF)V"), index = 3, slice = @Slice(from = @At(value = "FIELD", target = "Lmekanism/generators/client/model/ModelTurbine;blade_north:Lnet/minecraft/client/model/ModelRenderer;")))
    private float lengthenAlongZ(float scale) {
        return nin$lengthen(scale);
    }

    @Unique
    private float nin$lengthen(float scale) {
        return (float) ((scale + 2) * nin$length - 2);
    }

}
