package dev.felnull.mekanismtweaks.enchant.mixin.cofh.holding.tile;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import cpw.mods.fml.common.FMLCommonHandler;
import dev.felnull.mekanismtweaks.RequiresMod;
import dev.felnull.mekanismtweaks.enchant.MultiblockHolding;
import dev.felnull.mekanismtweaks.misc.FusionReactorState;
import dev.felnull.mekanismtweaks.misc.MultiblockRooms;
import io.netty.buffer.ByteBuf;
import mekanism.api.reactor.IFusionReactor;
import mekanism.client.gui.GuiDynamicTank;
import mekanism.common.block.BlockBasic;
import mekanism.common.content.tank.DynamicFluidTank;
import mekanism.common.content.tank.SynchronizedTankData;
import mekanism.common.content.tank.TankUpdateProtocol;
import mekanism.common.multiblock.SynchronizedData;
import mekanism.common.multiblock.UpdateProtocol;
import mekanism.common.tile.TileEntityDynamicTank;
import mekanism.common.tile.TileEntityMultiblock;
import mekanism.common.tile.TileEntitySolarEvaporationBlock;
import mekanism.common.tile.TileEntitySolarEvaporationController;
import mekanism.generators.common.tile.reactor.TileEntityReactorBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.ArrayList;
import java.util.Collections;

@Mixin(value = SynchronizedData.class, remap = false)
public class MultiblockContents implements MultiblockHolding.Structure {

    @Unique private double[] nin$factors = {1, 1, 1, 1};

    @Override
    public double[] nin$getFactors() {
        return nin$factors;
    }

    @Override
    public void nin$setFactors(double[] factors) {
        nin$factors = factors;
    }

}

@Mixin(value = TileEntityMultiblock.class, remap = false)
abstract class MultiblockContentsSync implements MultiblockHolding.Member {

    @Shadow public SynchronizedData<?> structure;
    @Shadow public boolean clientHasStructure;

    @Shadow public abstract void update();

    @Override
    public void nin$formAgain() {
        if (MultiblockRooms.update((TileEntityMultiblock<?>) (Object) this, true)) return;
        if (structure != null) structure.didTick = false;
        update();
    }

    @Inject(method = "getNetworkedData", at = @At("RETURN"))
    private void sendFactors(ArrayList<Object> data, CallbackInfoReturnable<ArrayList<Object>> cir) {
        if (structure == null) return;
        data.add(structure.volume);
        for (double factor : ((MultiblockHolding.Structure) structure).nin$getFactors()) data.add(factor);
    }

    @Inject(method = "handlePacketData", at = @At("TAIL"))
    private void receiveFactors(ByteBuf dataStream, CallbackInfo ci) {
        if (!FMLCommonHandler.instance().getEffectiveSide().isClient() || !clientHasStructure) return;
        structure.volume = dataStream.readInt();
        double[] factors = ((MultiblockHolding.Structure) structure).nin$getFactors();
        for (int of = 0; of < factors.length; of++) factors[of] = dataStream.readDouble();
    }

}

@Mixin(value = TileEntitySolarEvaporationBlock.class, remap = false)
abstract class EvaporationPlantMember implements MultiblockHolding.Member {

    @Shadow public TileEntitySolarEvaporationController master;

    @Shadow public abstract void updateController();

    @Override
    public void nin$formAgain() {
        if (master == null) updateController();
        else {
            master.updatedThisTick = false;
            master.onNeighborChange(null);
        }
    }

}

@RequiresMod("mekanismgenerators")
@Mixin(value = TileEntityReactorBlock.class, remap = false)
abstract class FusionReactorMember implements MultiblockHolding.Member {

    @Shadow public abstract IFusionReactor getReactor();

    @Shadow public abstract void updateController();

    @Override
    public void nin$formAgain() {
        if (getReactor() == null) updateController();
        else for (IFusionReactor reactor : (Object) this instanceof FusionReactorState.Wall ? ((FusionReactorState.Wall) this).nin$getReactors() : Collections.singletonList(getReactor())) reactor.formMultiblock();
    }

}

@Mixin(value = TankUpdateProtocol.class, remap = false)
abstract class DynamicTankHolding extends UpdateProtocol<SynchronizedTankData> {

    DynamicTankHolding() {
        super(null);
    }

    @Definition(id = "volume", field = "Lmekanism/common/content/tank/SynchronizedTankData;volume:I")
    @Expression("?.volume * ?")
    @ModifyExpressionValue(method = "onFormed", at = @At("MIXINEXTRAS:EXPRESSION"))
    private int holdingTank(int capacity) {
        return MultiblockHolding.tank(structureFound);
    }

}

@Mixin(value = TileEntityDynamicTank.class, remap = false)
abstract class DynamicTankCapacity extends TileEntityMultiblock<SynchronizedTankData> {

    DynamicTankCapacity() {
        super(null);
    }

    @Definition(id = "volume", field = "Lmekanism/common/content/tank/SynchronizedTankData;volume:I")
    @Expression("?.volume * ?")
    @ModifyExpressionValue(method = {"getNetworkedData", "manageInventory"}, at = @At("MIXINEXTRAS:EXPRESSION"))
    private int holdingTank(int capacity) {
        return MultiblockHolding.tank(structure);
    }

}

@Mixin(value = DynamicFluidTank.class, remap = false)
class DynamicTankFluid {

    @Shadow public TileEntityDynamicTank dynamicTank;

    @ModifyReturnValue(method = "getCapacity", at = @At("RETURN"))
    private int holdingTank(int capacity) {
        return dynamicTank.structure == null ? 0 : MultiblockHolding.tank(dynamicTank.structure);
    }

}

/** Filled by hand. */
@Mixin(value = BlockBasic.class, remap = false)
class DynamicTankBlock {

    @Definition(id = "volume", field = "Lmekanism/common/content/tank/SynchronizedTankData;volume:I")
    @Expression("?.volume * ?")
    @ModifyExpressionValue(method = "manageInventory", at = @At("MIXINEXTRAS:EXPRESSION"))
    private static int holdingTank(int capacity, @Local(argsOnly = true) TileEntityDynamicTank tileEntity) {
        return MultiblockHolding.tank(tileEntity.structure);
    }

}

@Mixin(value = GuiDynamicTank.class, remap = false)
class DynamicTankScreen {

    @Shadow public TileEntityDynamicTank tileEntity;

    @Definition(id = "clientCapacity", field = "Lmekanism/common/tile/TileEntityDynamicTank;clientCapacity:I")
    @Expression("?.clientCapacity / ?")
    @ModifyExpressionValue(method = "drawGuiContainerForegroundLayer", at = @At("MIXINEXTRAS:EXPRESSION"), remap = true)
    private int showVolume(int volume) {
        return tileEntity.structure == null ? volume : tileEntity.structure.volume;
    }

}
