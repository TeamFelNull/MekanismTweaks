package dev.felnull.mekanismtweaks.misc.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.authlib.GameProfile;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import mekanism.api.Coord4D;
import mekanism.common.CommonProxy;
import mekanism.common.tile.TileEntityDigitalMiner;
import mekanism.common.tile.component.TileComponentSecurity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.UsernameCache;
import net.minecraftforge.common.util.FakePlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.lang.ref.WeakReference;
import java.util.BitSet;
import java.util.Map;
import java.util.UUID;

@Mixin(value = TileEntityDigitalMiner.class, remap = false)
public abstract class PlayerActionDigitalMiner {

    @Unique private FakePlayer nin$owner; // Made once a miner, not for each block.
    @Unique private boolean nin$denied; // Whether the last block to break was not to be broken.

    @Shadow public abstract TileComponentSecurity getSecurity();

    /** Breaks as a fake player of its owner, not Mekanism's, so it may break where the owner may, as protection mods and Twilight Forest decide by the player. */
    @WrapOperation(method = "setReplace", at = @At(value = "INVOKE", target = "Lmekanism/common/CommonProxy;getDummyPlayer(Lnet/minecraft/world/WorldServer;DDD)Ljava/lang/ref/WeakReference;"))
    private WeakReference<EntityPlayer> breakAsOwner(CommonProxy instance, WorldServer world, double x, double y, double z, Operation<WeakReference<EntityPlayer>> original) {
        String owner = getSecurity().getOwner();
        if (!MekanismTweaks.playerActionDigitalMiner || owner == null) return original.call(instance, world, x, y, z);
        if (nin$owner == null || !owner.equalsIgnoreCase(nin$owner.getGameProfile().getName())) nin$owner = new FakePlayer(world, nin$profile(owner));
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

    /** Mekanism 9 for 1.7.10 keeps the owner by name; the UUID is Forge's record of who joined, else the offline one. */
    @Unique
    private static GameProfile nin$profile(String name) {
        for (Map.Entry<UUID, String> entry : UsernameCache.getMap().entrySet())
            if (entry.getValue().equalsIgnoreCase(name)) return new GameProfile(entry.getKey(), entry.getValue());
        GameProfile offline = new GameProfile(null, name);
        return new GameProfile(EntityPlayer.getUUID(offline), name);
    }

}
