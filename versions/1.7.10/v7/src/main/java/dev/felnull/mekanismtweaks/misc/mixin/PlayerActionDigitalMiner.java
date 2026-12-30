package dev.felnull.mekanismtweaks.misc.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.authlib.GameProfile;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.misc.IOwned;
import mekanism.api.Coord4D;
import mekanism.common.tile.TileEntityDigitalMiner;
import net.minecraft.block.Block;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.world.BlockEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;
import java.util.Set;
import java.util.UUID;

@Mixin(value = TileEntityDigitalMiner.class, remap = false)
public abstract class PlayerActionDigitalMiner extends TileEntity implements IOwned {

    @Unique private static final String NBT_KEY = "Owner";

    @Unique private GameProfile nin$ownerProfile; // The player who placed it.
    @Unique private FakePlayer nin$owner; // Made once a miner, not for each block.

    @Override
    public void nin$setOwner(GameProfile owner) {
        nin$ownerProfile = owner;
        nin$owner = null;
    }

    /**
     * Mekanism 7 removes the block without a break event, so protection mods and Twilight Forest never decide; asks them as a fake
     * player of its owner first, and leaves a block it may not break, as Mekanism 1.12.2 does.
     */
    @WrapOperation(method = "onUpdate", at = @At(value = "INVOKE", target = "Lmekanism/common/tile/TileEntityDigitalMiner;canInsert(Ljava/util/List;)Z"))
    private boolean breakAsOwner(TileEntityDigitalMiner instance, List<ItemStack> drops, Operation<Boolean> original, @Local Coord4D coord, @Local Block block, @Local(ordinal = 1) int index, @Local(ordinal = 2) int meta, @Local Set<Integer> toRemove) {
        if (!original.call(instance, drops)) return false;
        if (!MekanismTweaks.playerActionDigitalMiner || nin$ownerProfile == null) return true;

        if (nin$owner == null) nin$owner = new FakePlayer((WorldServer) worldObj, nin$ownerProfile);
        nin$owner.setPosition(xCoord, yCoord, zCoord);
        BlockEvent.BreakEvent event = new BlockEvent.BreakEvent(coord.xCoord, coord.yCoord, coord.zCoord, worldObj, block, meta, nin$owner);
        if (!MinecraftForge.EVENT_BUS.post(event)) return true;

        toRemove.add(index);
        return false;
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
