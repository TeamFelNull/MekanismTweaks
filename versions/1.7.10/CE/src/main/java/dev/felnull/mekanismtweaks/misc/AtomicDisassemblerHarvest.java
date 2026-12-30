package dev.felnull.mekanismtweaks.misc;

import dev.felnull.mekanismtweaks.misc.GabaAna.Harvest;
import dev.felnull.mekanismtweaks.misc.GabaAna.Harvest.Part;
import mekanism.api.Coord4D;
import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.network.play.server.S29PacketSoundEffect;
import net.minecraft.network.play.server.S2APacketParticles;
import net.minecraft.stats.StatList;
import net.minecraft.world.World;
import net.minecraftforge.common.ForgeHooks;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.world.BlockEvent;

import java.util.HashSet;
import java.util.Set;

/** Harvests an extra block inside the player's existing harvest. */
public final class AtomicDisassemblerHarvest {

    public static boolean breakBlock(EntityPlayerMP player, Coord4D pos, ItemStack tool, boolean playerAction) {
        World world = player.worldObj;
        int x = pos.xCoord, y = pos.yCoord, z = pos.zCoord;
        Block block = world.getBlock(x, y, z);
        int meta = world.getBlockMetadata(x, y, z);
        long started = Harvest.startPart();
        BlockEvent.BreakEvent event;
        if (playerAction) {
            event = ForgeHooks.onBlockBreakEvent(world, player.theItemInWorldManager.getGameType(), player, x, y, z);
        } else {
            if (!world.canMineBlock(player, x, y, z)) return false;
            event = new BlockEvent.BreakEvent(x, y, z, world, block, meta, player);
            event.setCanceled(player.theItemInWorldManager.getGameType().isAdventure() && !player.isCurrentToolAdventureModeExempt(x, y, z));
            MinecraftForge.EVENT_BUS.post(event);
        }
        Harvest.finishPart(Part.BREAK_EVENT, started);
        if (event.isCanceled() || world.getBlock(x, y, z) != block || world.getBlockMetadata(x, y, z) != meta) return false;

        if (playerAction) {
            ItemStack held = player.getCurrentEquippedItem();
            if (held != null && held.getItem().onBlockStartBreak(held, x, y, z, player)) return world.isAirBlock(x, y, z); // Broken by the tool itself, as the Meka-Tool shears.
        }
        boolean canHarvest = block.canHarvestBlock(player, meta);
        if (playerAction) {
            ItemStack held = player.getCurrentEquippedItem();
            if (held != null) {
                held.func_150999_a(world, block, x, y, z, player);
                if (held.stackSize == 0) player.destroyCurrentEquippedItem();
            }
        }

        started = Harvest.startPart();
        Block removal = playerAction ? world.getBlock(x, y, z) : block;
        int removalMeta = playerAction ? world.getBlockMetadata(x, y, z) : meta;
        removal.onBlockHarvested(world, x, y, z, removalMeta, player);
        boolean removed = removal.removedByPlayer(world, player, x, y, z, canHarvest);
        if (removed) removal.onBlockDestroyedByPlayer(world, x, y, z, removalMeta);
        Harvest.finishPart(Part.REMOVE, started);
        if (!removed) return false;

        if (canHarvest) {
            started = Harvest.startPart();
            block.harvestBlock(world, player, x, y, z, meta);
            Harvest.finishPart(Part.DROPS, started);
        }
        if (!playerAction) player.addStat(StatList.objectUseStats[Item.getIdFromItem(tool.getItem())], 1);
        started = Harvest.startPart();
        block.dropXpOnBlockBreak(world, x, y, z, event.getExpToDrop());
        Harvest.finishPart(Part.EXPERIENCE, started);
        return true;
    }


    /** Shows each nearby player the breaking effects according to their Gather setting. */
    public static final class Effects {

        private final AtomicDisassemblerParticles particles = new AtomicDisassemblerParticles();
        private final Set<EntityPlayerMP> viewers = new HashSet<>();

        public void broke(EntityPlayerMP user, Coord4D coord, Block block, int meta) {
            long started = Harvest.startPart();
            particles.add(block, meta);
            for (Object player : user.worldObj.playerEntities) { // As far as vanilla's break event reaches.
                if (!(player instanceof EntityPlayerMP) || ((EntityPlayerMP) player).getDistanceSq(coord.xCoord, coord.yCoord, coord.zCoord) >= 64 * 64) continue;
                EntityPlayerMP viewer = (EntityPlayerMP) player;
                if (!GabaAna.of(viewer).gather) {
                    BlockBreakEffects.show(viewer, coord.xCoord, coord.yCoord, coord.zCoord, block, meta);
                    continue;
                }
                viewers.add(viewer);
                viewer.playerNetServerHandler.sendPacket(new S29PacketSoundEffect(block.stepSound.getBreakSound(), coord.xCoord + 0.5, coord.yCoord + 0.5, coord.zCoord + 0.5,
                        (block.stepSound.getVolume() + 1) / 2, block.stepSound.getPitch() * 0.8F));
            }
            Harvest.finishPart(Part.EFFECTS, started);
        }

        public void gather(Coord4D origin) {
            for (EntityPlayerMP viewer : viewers)
                particles.send(GabaAna.of(viewer).particleLimit, (state, count) -> viewer.playerNetServerHandler.sendPacket(new S2APacketParticles(
                        "blockcrack_" + (state & 4095) + "_" + (state >> 12), origin.xCoord + 0.5F, origin.yCoord + 0.5F, origin.zCoord + 0.5F, 0.3F, 0.3F, 0.3F, 0.15F, count)));
        }

    }

}
