package dev.felnull.mekanismtweaks.misc;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;

import java.lang.ref.WeakReference;

public interface DigitalMinerOwner {

    WeakReference<EntityPlayer> nin$owner(WorldServer world, BlockPos pos);

}
