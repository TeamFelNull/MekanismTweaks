package dev.felnull.mekanismtweaks.misc.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.authlib.GameProfile;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.misc.IOwned;
import mekanism.api.Coord4D;
import mekanism.common.CommonProxy;
import mekanism.common.tile.TileEntityDigitalMiner;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.util.FakePlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.lang.ref.WeakReference;
import java.util.BitSet;
import java.util.UUID;

@Mixin(value = TileEntityDigitalMiner.class, remap = false)
public abstract class PlayerActionDigitalMiner implements IOwned {

    @Unique private static final String NBT_KEY = "Owner";

    @Unique private GameProfile nin$ownerProfile; // The player who placed it.
    @Unique private FakePlayer nin$owner; // Made once a miner, not for each block.
    @Unique private boolean nin$denied; // Whether the last block to break was not to be broken.

    @Override
    public void nin$setOwner(GameProfile owner) {
        nin$ownerProfile = owner;
        nin$owner = null;
    }

    /** Breaks as a fake player of its owner, not Mekanism's, so it may break where the owner may, as protection mods and Twilight Forest decide by the player. */
    @WrapOperation(method = "setReplace", at = @At(value = "INVOKE", target = "Lmekanism/common/CommonProxy;getDummyPlayer(Lnet/minecraft/world/WorldServer;DDD)Ljava/lang/ref/WeakReference;"))
    private WeakReference<EntityPlayer> breakAsOwner(CommonProxy instance, WorldServer world, double x, double y, double z, Operation<WeakReference<EntityPlayer>> original) {
        if (!MekanismTweaks.playerActionDigitalMiner || nin$ownerProfile == null) return original.call(instance, world, x, y, z);
        if (nin$owner == null) nin$owner = new FakePlayer(world, nin$ownerProfile);
        nin$owner.setPosition(x, y, z);
        return new WeakReference<>(nin$owner);
    }

    @ModifyExpressionValue(method = "setReplace", at = @At(value = "INVOKE", target = "Lnet/minecraftforge/event/world/BlockEvent$BreakEvent;isCanceled()Z"))
    private boolean recordDenied(boolean canceled) {
        nin$denied = canceled;
        return canceled;
    }

    /** Leaves a block it may not break, as Mekanism 1.12.2 does, not trying it again each operation with protection mods telling the players each time. */
    @WrapOperation(method = "onUpdate", at = @At(value = "INVOKE", target = "Lmekanism/common/tile/TileEntityDigitalMiner;setReplace(Lmekanism/api/Coord4D;I)Z"))
    private boolean leaveDenied(TileEntityDigitalMiner instance, Coord4D obj, int index, Operation<Boolean> original, @Local BitSet set) {
        boolean replaced = original.call(instance, obj, index);
        if (nin$denied) set.clear(index);
        return replaced;
    }

    @Inject(method = "readFromNBT", at = @At("TAIL"), remap = true)
    private void readOwner(NBTTagCompound nbtTags, CallbackInfo ci) {
        NBTTagCompound owner = nbtTags.getCompoundTag(NBT_KEY);
        if (owner.hasKey("Id")) nin$setOwner(new GameProfile(UUID.fromString(owner.getString("Id")), owner.getString("Name")));
    }

    @Inject(method = "writeToNBT", at = @At("TAIL"), remap = true)
    private void writeOwner(NBTTagCompound nbtTags, CallbackInfo ci) {
        if (nin$ownerProfile == null || nin$ownerProfile.getId() == null) return;
        NBTTagCompound owner = new NBTTagCompound();
        owner.setString("Id", nin$ownerProfile.getId().toString());
        owner.setString("Name", nin$ownerProfile.getName());
        nbtTags.setTag(NBT_KEY, owner);
    }

}
