package dev.felnull.mekanismtweaks.misc;

import mekanism.common.tile.multiblock.TileEntityMultiblock;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.World;
import net.minecraftforge.event.world.ChunkEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/** The blocks whose structures reach into chunks that are not loaded, which look again once those are. */
@Mod.EventBusSubscriber
public class MissingChunks {

    private static final Map<World, Map<ChunkPos, Set<TileEntityMultiblock<?>>>> waiting = new WeakHashMap<>();

    public static void await(TileEntityMultiblock<?> tile, BlockPos missing) {
        waiting.computeIfAbsent(tile.getWorld(), world -> new HashMap<>()).computeIfAbsent(new ChunkPos(missing), chunk -> Collections.newSetFromMap(new WeakHashMap<>())).add(tile);
    }

    @SubscribeEvent
    public static void lookAgain(ChunkEvent.Load event) {
        Map<ChunkPos, Set<TileEntityMultiblock<?>>> chunks = waiting.get(event.getWorld());
        Set<TileEntityMultiblock<?>> tiles = chunks == null ? null : chunks.remove(event.getChunk().getPos());
        if (tiles == null) return;
        for (TileEntityMultiblock<?> tile : new HashSet<>(tiles)) if (!tile.isInvalid()) tile.requestCacheRetry();
    }

}
