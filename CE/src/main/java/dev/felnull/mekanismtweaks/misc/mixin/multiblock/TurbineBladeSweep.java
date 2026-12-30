package dev.felnull.mekanismtweaks.misc.mixin.multiblock;

import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.RequiresMod;
import dev.felnull.mekanismtweaks.enchant.Holding;
import dev.felnull.mekanismtweaks.enchant.MultiblockHolding;
import dev.felnull.mekanismtweaks.misc.TurbineBlades;
import io.netty.buffer.ByteBuf;
import mekanism.api.TileNetworkList;
import mekanism.client.gui.GuiMekanismTile;
import mekanism.common.Mekanism;
import mekanism.common.config.MekanismConfig;
import mekanism.common.multiblock.UpdateProtocol;
import mekanism.common.tile.TileEntityMultiblock;
import mekanism.generators.client.gui.GuiIndustrialTurbine;
import mekanism.generators.client.gui.GuiTurbineStats;
import mekanism.generators.client.render.RenderIndustrialTurbine;
import mekanism.generators.common.content.turbine.SynchronizedTurbineData;
import mekanism.generators.common.content.turbine.TurbineUpdateProtocol;
import mekanism.generators.common.tile.turbine.TileEntityTurbineCasing;
import mekanism.generators.common.tile.turbine.TileEntityTurbineRotor;
import net.minecraft.client.renderer.tileentity.TileEntityRendererDispatcher;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.fml.common.FMLCommonHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Finds the blades as the turbine forms, and whether those Holding makes longer have the room. */
@RequiresMod("mekanismgenerators")
@Mixin(value = TurbineUpdateProtocol.class, remap = false)
abstract class TurbineBladeSweep extends UpdateProtocol<SynchronizedTurbineData> {

    TurbineBladeSweep() {
        super(null);
    }

    @ModifyReturnValue(method = "canForm", at = @At("RETURN"))
    private boolean sweepRoom(boolean formed, SynchronizedTurbineData structure) {
        if (!formed || !MekanismTweaks.unlimitIndustrialTurbine) return formed;
        int floor = structure.minLocation.y + 1, length = structure.volLength - 2, width = structure.volWidth - 2;
        float[] lengths = new float[(structure.complex.y - floor) * 2];
        for (int number = 0; number < lengths.length; number++) {
            TileEntityTurbineRotor rotor = (TileEntityTurbineRotor) pointer.getWorld().getTileEntity(new BlockPos(structure.complex.x, floor + number / 2, structure.complex.z));
            if (rotor.getHousedBlades() <= number % 2) continue;
            double times = Math.sqrt(Holding.factor(rotor, MekanismTweaks.allowHoldingSteamParts));
            lengths[number] = TurbineBlades.length(number, times);
        }
        ((TurbineBlades.Structure) structure).nin$setBlades(new TurbineBlades(lengths, length * width));
        return true;
    }

}

@RequiresMod("mekanismgenerators")
@Mixin(value = SynchronizedTurbineData.class, remap = false)
class TurbineBladesData implements TurbineBlades.Structure {

    @Shadow public int coils;
    @Unique private TurbineBlades nin$blades;

    @Override
    public TurbineBlades nin$getBlades() {
        return nin$blades;
    }

    @Override
    public void nin$setBlades(TurbineBlades blades) {
        nin$blades = blades;
    }

    @Override
    public int nin$getSupported() {
        return MultiblockHolding.multiply(coils, MekanismConfig.current().generators.turbineBladesPerCoil.val());
    }

}

@RequiresMod("mekanismgenerators")
@Mixin(value = TileEntityTurbineCasing.class, remap = false)
abstract class TurbineBladesTile extends TileEntityMultiblock<SynchronizedTurbineData> {

    TurbineBladesTile(String name) {
        super(name);
    }

    @Expression("? / 28.0 * ?")
    @ModifyExpressionValue(method = "onUpdate", at = @At("MIXINEXTRAS:EXPRESSION"))
    private double catchSteam(double energyPerSteam) {
        return ((TurbineBlades.Structure) structure).nin$getEnergyPerSteam(energyPerSteam, MekanismConfig.current().general.maxEnergyPerSteam.val());
    }

    @Inject(method = "getNetworkedData", at = @At("RETURN"))
    private void sendBlades(TileNetworkList data, CallbackInfoReturnable<TileNetworkList> cir) {
        if (structure == null) return;
        TurbineBlades blades = ((TurbineBlades.Structure) structure).nin$getBlades();
        data.add(blades == null ? 0 : blades.getLengths().length);
        if (blades == null) return;
        data.add(blades.getFloor());
        for (float length : blades.getLengths()) data.add(length);
    }

    @Inject(method = "handlePacketData", at = @At("TAIL"))
    private void receiveBlades(ByteBuf dataStream, CallbackInfo ci) {
        if (!FMLCommonHandler.instance().getEffectiveSide().isClient() || !clientHasStructure) return;
        float[] lengths = new float[dataStream.readInt()];
        TurbineBlades blades = null;
        if (lengths.length > 0) {
            float floor = dataStream.readFloat();
            for (int number = 0; number < lengths.length; number++) lengths[number] = dataStream.readFloat();
            blades = new TurbineBlades(lengths, floor);
        }
        ((TurbineBlades.Structure) structure).nin$setBlades(blades);
        if (blades != null && isRendering) SynchronizedTurbineData.clientRotationMap.put(structure.inventoryID, 0F); // Mekanism's spin by the part of the flow, a step each frame.
    }

}

@RequiresMod("mekanismgenerators")
@Mixin(value = {GuiIndustrialTurbine.class, GuiTurbineStats.class}, remap = false)
abstract class TurbineBladesScreen extends GuiMekanismTile<TileEntityTurbineCasing> {

    TurbineBladesScreen() {
        super(null, null);
    }

    @Expression("? / 28.0 * ?")
    @ModifyExpressionValue(method = "drawGuiContainerForegroundLayer", at = @At("MIXINEXTRAS:EXPRESSION"), remap = true)
    private double catchSteam(double energyPerSteam) {
        return ((TurbineBlades.Structure) tileEntity.structure).nin$getEnergyPerSteam(energyPerSteam, MekanismConfig.current().general.maxEnergyPerSteam.val());
    }

    @Expression("? * (? / 28.0) * ?")
    @ModifyExpressionValue(method = "/^lambda\\$new\\$/", at = @At("MIXINEXTRAS:EXPRESSION"))
    private double produce(double producing) {
        int flow = tileEntity.structure.clientFlow;
        return flow == 0 ? 0 : flow * ((TurbineBlades.Structure) tileEntity.structure).nin$getEnergyPerSteam(producing / flow, MekanismConfig.current().general.maxEnergyPerSteam.val());
    }

}

@RequiresMod("mekanismgenerators")
@Mixin(value = RenderIndustrialTurbine.class, remap = false)
class TurbineBladesSpin {

    @WrapOperation(method = "renderAModelAt", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/tileentity/TileEntityRendererDispatcher;render(Lnet/minecraft/tileentity/TileEntity;FI)V", remap = true))
    private void spinBlades(TileEntityRendererDispatcher dispatcher, TileEntity rotor, float partialTicks, int destroyStage, Operation<Void> original, @Local(argsOnly = true) TileEntityTurbineCasing tileEntity) {
        TurbineBlades.Structure structure = (TurbineBlades.Structure) tileEntity.structure;
        if (structure.nin$getBlades() != null) {
            int lower = ((TileEntityTurbineRotor) rotor).getPosition() * 2;
            double energy = tileEntity.structure.clientFlow * MekanismConfig.current().general.maxEnergyPerSteam.val();
            ((TurbineBlades.Rotor) rotor).nin$spin(structure.nin$getBlades().getSpeed(lower, structure.nin$getSupported(), energy), structure.nin$getBlades().getSpeed(lower + 1, structure.nin$getSupported(), energy));
        }
        original.call(dispatcher, rotor, partialTicks, destroyStage);
    }

}

@RequiresMod("mekanismgenerators")
@Mixin(value = TileEntityTurbineRotor.class, remap = false)
abstract class TurbineBladesRotor implements TurbineBlades.Rotor {

    @Shadow public float rotationLower, rotationUpper;
    @Unique private long nin$lastSpin;

    /** By the time since the last frame, at any frame rate. */
    @Override
    public void nin$spin(double lower, double upper) {
        long now = System.nanoTime();
        double degrees = Math.toDegrees((now - nin$lastSpin) / 1e9);
        nin$lastSpin = now;
        if (Mekanism.proxy.isPaused()) return;
        rotationLower = (float) ((rotationLower + lower * degrees) % 360);
        rotationUpper = (float) ((rotationUpper + upper * degrees) % 360);
    }

}
