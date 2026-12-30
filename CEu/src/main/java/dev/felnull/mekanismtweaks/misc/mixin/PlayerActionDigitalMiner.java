package dev.felnull.mekanismtweaks.misc.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.authlib.GameProfile;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.misc.DigitalMinerOwner;
import mekanism.common.CommonProxy;
import mekanism.common.tile.machine.TileEntityDigitalMiner;
import mekanism.common.tile.component.TileComponentSecurity;
import mekanism.common.util.MekanismUtils;
import mekanism.common.util.MinerUtils;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.util.FakePlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.lang.ref.WeakReference;
import java.util.UUID;

@Mixin(value = TileEntityDigitalMiner.class, remap = false)
public abstract class PlayerActionDigitalMiner implements DigitalMinerOwner {

    @Unique private FakePlayer nin$owner;
    @Unique private WeakReference<EntityPlayer> nin$ownerReference;

    @Shadow public abstract TileComponentSecurity getSecurity();

    /** Breaks and places as a fake player of its owner, not Mekanism's, so it may break where the owner may, as protection mods and Twilight Forest decide by the player. */
    @WrapOperation(method = {"setReplace", "canMine"}, at = @At(value = "INVOKE", target = "Lmekanism/common/CommonProxy;getDummyPlayer(Lnet/minecraft/world/WorldServer;Lnet/minecraft/util/math/BlockPos;)Ljava/lang/ref/WeakReference;"))
    private WeakReference<EntityPlayer> breakAsOwner(CommonProxy instance, WorldServer world, BlockPos pos, Operation<WeakReference<EntityPlayer>> original) {
        WeakReference<EntityPlayer> owner = nin$owner(world, pos);
        return owner == null ? original.call(instance, world, pos) : owner;
    }

    @Override
    public WeakReference<EntityPlayer> nin$owner(WorldServer world, BlockPos pos) {
        UUID owner = getSecurity().getOwnerUUID();
        if (!MekanismTweaks.playerActionDigitalMiner || owner == null) return null;
        if (nin$owner == null || !owner.equals(nin$owner.getUniqueID()) || nin$owner.world != world) {
            nin$owner = new FakePlayer(world, new GameProfile(owner, MekanismUtils.getLastKnownUsername(owner)));
            nin$ownerReference = new WeakReference<>(nin$owner);
        }
        nin$owner.setPosition(pos.getX(), pos.getY(), pos.getZ());
        return nin$ownerReference;
    }

}

@Mixin(value = MinerUtils.class, remap = false)
class PlayerActionDigitalMinerHarvest {

    @WrapOperation(method = "getDrops", at = @At(value = "INVOKE", target = "Lmekanism/common/CommonProxy;getDummyPlayer(Lnet/minecraft/world/WorldServer;Lnet/minecraft/util/math/BlockPos;)Ljava/lang/ref/WeakReference;"))
    private static WeakReference<EntityPlayer> harvestAsOwner(CommonProxy instance, WorldServer world, BlockPos pos, Operation<WeakReference<EntityPlayer>> original) {
        if (!MekanismTweaks.playerActionDigitalMiner) return original.call(instance, world, pos);
        TileEntity tile = world.getTileEntity(pos);
        WeakReference<EntityPlayer> owner = tile instanceof DigitalMinerOwner ? ((DigitalMinerOwner) tile).nin$owner(world, pos) : null;
        return owner == null ? original.call(instance, world, pos) : owner;
    }

}
