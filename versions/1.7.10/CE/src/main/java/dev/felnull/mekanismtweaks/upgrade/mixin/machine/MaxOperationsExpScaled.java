package dev.felnull.mekanismtweaks.upgrade.mixin.machine;

import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.RequiresMod;
import dev.felnull.mekanismtweaks.upgrade.UpgradeEffect;
import mekanism.api.energy.IStrictEnergyStorage;
import mekanism.common.base.IUpgradeTile;
import mekanism.common.tile.TileEntityChemicalInfuser;
import mekanism.common.tile.TileEntityChemicalWasher;
import mekanism.common.tile.TileEntityElectrolyticSeparator;
import mekanism.common.tile.TileEntityRotaryCondensentrator;
import mekanism.common.tile.TileEntitySolarNeutronActivator;
import mekanism.common.util.MekanismUtils;
import mekanism.nuclear.common.tile.TileEntityIsotopicCentrifuge;
import mekanism.ultimate.common.tile.TileEntityPigmentMachine;
import mekanism.ultimate.common.tile.TileEntityPigmentMixer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = {TileEntityChemicalInfuser.class, TileEntityChemicalWasher.class, TileEntityElectrolyticSeparator.class, TileEntityRotaryCondensentrator.class, TileEntitySolarNeutronActivator.class}, remap = false)
public abstract class MaxOperationsExpScaled {

    @ModifyExpressionValue(method = {"getUpgradedUsage", "onUpdate"}, at = @At(value = "INVOKE", target = "Ljava/lang/Math;pow(DD)D"))
    private double limitOperations(double operations) {
        return Math.min(operations, MekanismTweaks.maxOperationsExpScaled);
    }

}

@RequiresMod("mekanismultimate")
@Mixin(value = TileEntityPigmentMachine.class, remap = false)
abstract class PigmentMachineSpeed {

    @WrapMethod(method = "ticksRequired")
    private int ticksRequired(int baseTicks, Operation<Integer> original) {
        return Math.max(1, MekanismUtils.getTicks((IUpgradeTile) this, baseTicks));
    }

}

@RequiresMod("mekanismnuclear")
@Mixin(value = TileEntityIsotopicCentrifuge.class, remap = false)
abstract class MaxOperationsExpScaledCentrifuge {

    @Expression("1 << ?")
    @ModifyExpressionValue(method = "onUpdate", at = @At("MIXINEXTRAS:EXPRESSION"))
    private int limitOperations(int operations) {
        return UpgradeEffect.expScaledOperations((IUpgradeTile) this, 1);
    }

    @Definition(id = "clientEnergyUsed", field = "Lmekanism/nuclear/common/tile/TileEntityIsotopicCentrifuge;clientEnergyUsed:D")
    @Expression("this.clientEnergyUsed = @(? * ?)")
    @ModifyExpressionValue(method = "onUpdate", at = @At("MIXINEXTRAS:EXPRESSION"))
    private double drawForSpeed(double drawn, @Local(name = "completed") int completed) {
        IStrictEnergyStorage storage = (IStrictEnergyStorage) this;
        double usage = UpgradeEffect.expScaledUsage((IUpgradeTile) this, drawn, completed, storage.getEnergy() + drawn);
        storage.setEnergy(storage.getEnergy() - (usage - drawn)); // The operations took theirs one by one.
        return usage;
    }

}

@RequiresMod("mekanismultimate")
@Mixin(value = TileEntityPigmentMixer.class, remap = false)
abstract class MaxOperationsExpScaledPigmentMixer {

    @Expression("1 << ?")
    @ModifyExpressionValue(method = "onUpdate", at = @At("MIXINEXTRAS:EXPRESSION"))
    private int limitOperations(int operations) {
        return UpgradeEffect.expScaledOperations((IUpgradeTile) this, 1);
    }

    @Definition(id = "clientEnergyUsed", field = "Lmekanism/ultimate/common/tile/TileEntityPigmentMixer;clientEnergyUsed:D")
    @Expression("this.clientEnergyUsed = @(? * ?)")
    @ModifyExpressionValue(method = "onUpdate", at = @At("MIXINEXTRAS:EXPRESSION"))
    private double drawForSpeed(double drawn, @Local(name = "completed") int completed) {
        IStrictEnergyStorage storage = (IStrictEnergyStorage) this;
        double usage = UpgradeEffect.expScaledUsage((IUpgradeTile) this, drawn, completed, storage.getEnergy() + drawn);
        storage.setEnergy(storage.getEnergy() - (usage - drawn)); // The operations took theirs one by one.
        return usage;
    }

}

/** Applied after the default 1000, so the machine shows this energy (DrawnEnergyUsage). */
@Mixin(value = {TileEntityChemicalInfuser.class, TileEntityChemicalWasher.class, TileEntityElectrolyticSeparator.class, TileEntityRotaryCondensentrator.class}, priority = 1100, remap = false)
abstract class ExpScaledUsage {

    @Definition(id = "setEnergy", method = {"Lmekanism/common/tile/TileEntityChemicalInfuser;setEnergy(D)V", "Lmekanism/common/tile/TileEntityChemicalWasher;setEnergy(D)V", "Lmekanism/common/tile/TileEntityElectrolyticSeparator;setEnergy(D)V", "Lmekanism/common/tile/TileEntityRotaryCondensentrator;setEnergy(D)V"})
    @Definition(id = "getEnergy", method = {"Lmekanism/common/tile/TileEntityChemicalInfuser;getEnergy()D", "Lmekanism/common/tile/TileEntityChemicalWasher;getEnergy()D", "Lmekanism/common/tile/TileEntityElectrolyticSeparator;getEnergy()D", "Lmekanism/common/tile/TileEntityRotaryCondensentrator;getEnergy()D"})
    @Expression("this.setEnergy(this.getEnergy() - @(? * ?))")
    @ModifyExpressionValue(method = "onUpdate", at = @At("MIXINEXTRAS:EXPRESSION"))
    private double drawForSpeed(double drawn, @Local(name = "operations") int operations) {
        return UpgradeEffect.expScaledUsage((IUpgradeTile) this, drawn, operations, ((IStrictEnergyStorage) this).getEnergy());
    }

}
