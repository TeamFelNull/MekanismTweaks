package dev.felnull.mekanismtweaks.enchant.mixin.cofh.holding.tile;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.RequiresMod;
import dev.felnull.mekanismtweaks.bugfix.mixin.GuiTile;
import dev.felnull.mekanismtweaks.enchant.Holding;
import dev.felnull.mekanismtweaks.enchant.MultiblockHolding;
import dev.felnull.mekanismtweaks.misc.TurbineBlades;
import mekanism.client.gui.GuiMekanismTile;
import mekanism.common.config.MekanismConfig;
import mekanism.common.tile.TileEntityMultiblock;
import mekanism.generators.client.gui.GuiIndustrialTurbine;
import mekanism.generators.client.gui.GuiTurbineStats;
import mekanism.generators.client.model.ModelTurbine;
import mekanism.generators.client.render.RenderTurbineRotor;
import mekanism.generators.common.content.turbine.SynchronizedTurbineData;
import mekanism.generators.common.tile.turbine.TileEntityTurbineCasing;
import mekanism.generators.common.tile.turbine.TileEntityTurbineRotor;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Slice;

/** Multiplied as Mekanism's, which are integers. */
@RequiresMod("mekanismgenerators")
@Mixin(value = TileEntityTurbineCasing.class, remap = false)
abstract class TurbineCondensing extends TileEntityMultiblock<SynchronizedTurbineData> {

    TurbineCondensing() {
        super(null);
    }

    @Definition(id = "condensers", field = "Lmekanism/generators/common/content/turbine/SynchronizedTurbineData;condensers:I")
    @Expression("?.condensers * ?")
    @ModifyExpressionValue(method = "onUpdate", at = @At("MIXINEXTRAS:EXPRESSION"))
    private int condense(int water) {
        return MultiblockHolding.multiply(structure.condensers, MekanismConfig.current().generators.condenserRate.val());
    }

}

@RequiresMod("mekanismgenerators")
@Mixin(targets = "mekanism.generators.client.gui.GuiIndustrialTurbine$1", remap = false)
class TurbineSteamBar {

    @Shadow @Final GuiIndustrialTurbine this$0;

    @Definition(id = "clientDispersers", field = "Lmekanism/generators/common/content/turbine/SynchronizedTurbineData;clientDispersers:I")
    @Expression("? * ?.clientDispersers")
    @ModifyExpressionValue(method = "getLevel", at = @At("MIXINEXTRAS:EXPRESSION"))
    private int limitFlow(int flow) {
        SynchronizedTurbineData data = ((TileEntityTurbineCasing) ((GuiTile) this$0).nin$getTile()).structure;
        return MultiblockHolding.multiply(data.lowerVolume, data.clientDispersers);
    }

}

@RequiresMod("mekanismgenerators")
@Mixin(value = GuiTurbineStats.class, remap = false)
abstract class TurbineStatsScreen extends GuiMekanismTile<TileEntityTurbineCasing> {

    TurbineStatsScreen() {
        super(null, null);
    }

    @Definition(id = "lowerVolume", local = @Local(type = int.class, name = "lowerVolume"))
    @Definition(id = "clientDispersers", local = @Local(type = int.class, name = "clientDispersers"))
    @Expression("lowerVolume * clientDispersers")
    @ModifyExpressionValue(method = "drawGuiContainerForegroundLayer", at = @At("MIXINEXTRAS:EXPRESSION"), remap = true)
    private int limitFlow(int flow) {
        return MultiblockHolding.multiply(tileEntity.structure.lowerVolume, tileEntity.structure.clientDispersers);
    }

    @Definition(id = "condensers", field = "Lmekanism/generators/common/content/turbine/SynchronizedTurbineData;condensers:I")
    @Expression("?.condensers * ?")
    @ModifyExpressionValue(method = "drawGuiContainerForegroundLayer", at = @At("MIXINEXTRAS:EXPRESSION"), remap = true)
    private int limitWater(int water) {
        return MultiblockHolding.multiply(tileEntity.structure.condensers, MekanismConfig.current().generators.condenserRate.val());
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
