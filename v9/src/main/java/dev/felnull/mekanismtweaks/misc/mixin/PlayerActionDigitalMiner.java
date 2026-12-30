package dev.felnull.mekanismtweaks.misc.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.authlib.GameProfile;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import mekanism.common.CommonProxy;
import mekanism.common.tile.TileEntityDigitalMiner;
import mekanism.common.tile.component.TileComponentSecurity;
import mekanism.common.util.MekanismUtils;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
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
public abstract class PlayerActionDigitalMiner {

    @Unique private FakePlayer nin$owner; // Made once a miner, not for each block.

    @Shadow public abstract TileComponentSecurity getSecurity();

    /** Breaks and places as a fake player of its owner, not Mekanism's, so it may break where the owner may, as protection mods and Twilight Forest decide by the player. */
    @WrapOperation(method = {"setReplace", "canMine"}, at = @At(value = "INVOKE", target = "Lmekanism/common/CommonProxy;getDummyPlayer(Lnet/minecraft/world/WorldServer;Lnet/minecraft/util/math/BlockPos;)Ljava/lang/ref/WeakReference;"))
    private WeakReference<EntityPlayer> breakAsOwner(CommonProxy instance, WorldServer world, BlockPos pos, Operation<WeakReference<EntityPlayer>> original) {
        UUID owner = getSecurity().getOwnerUUID();
        if (!MekanismTweaks.playerActionDigitalMiner || owner == null) return original.call(instance, world, pos);
        if (nin$owner == null || !owner.equals(nin$owner.getUniqueID())) nin$owner = nin$fakePlayer(world, owner);
        nin$owner.setPosition(pos.getX(), pos.getY(), pos.getZ());
        return new WeakReference<>(nin$owner);
    }

    /** Forge before 1.16.4 lets a player made with the owner's UUID take the owner's advancements from the owner online, whose rewards then go to it; they get them back. The progress stays shared, so the miner may make some. */
    @Unique
    private static FakePlayer nin$fakePlayer(WorldServer world, UUID owner) {
        FakePlayer player = new FakePlayer(world, new GameProfile(owner, MekanismUtils.getLastKnownUsername(owner)));
        EntityPlayerMP online = world.getMinecraftServer().getPlayerList().getPlayerByUUID(owner);
        if (online != null) online.getAdvancements().setPlayer(online);
        return player;
    }

}
