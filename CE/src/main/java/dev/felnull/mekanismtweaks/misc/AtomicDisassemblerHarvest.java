package dev.felnull.mekanismtweaks.misc;

import dev.felnull.mekanismtweaks.misc.GabaAna.Harvest;
import dev.felnull.mekanismtweaks.misc.GabaAna.Harvest.Part;
import mekanism.api.Coord4D;
import net.minecraft.block.Block;
import net.minecraft.block.BlockCommandBlock;
import net.minecraft.block.BlockStructure;
import net.minecraft.block.SoundType;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.network.play.server.SPacketParticles;
import net.minecraft.network.play.server.SPacketSoundEffect;
import net.minecraft.stats.StatList;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.common.ForgeHooks;
import net.minecraftforge.event.ForgeEventFactory;

import java.util.HashSet;
import java.util.Set;

/** Harvests an extra block inside the player's existing harvest. */
public final class AtomicDisassemblerHarvest {

    public static boolean breakBlock(EntityPlayerMP player, BlockPos pos, ItemStack tool, boolean playerAction) {
        return breakBlock(player, pos, tool, playerAction, playerAction);
    }

    public static boolean breakBlock(EntityPlayerMP player, BlockPos pos, ItemStack tool, boolean playerAction, boolean checkHarvest) {
        World world = player.world;
        long started = Harvest.startPart();
        int experience = ForgeHooks.onBlockBreakEvent(world, player.interactionManager.getGameType(), player, pos);
        Harvest.finishPart(Part.BREAK_EVENT, started);
        return experience != -1 && harvestBlock(player, pos, tool, playerAction, checkHarvest, experience);
    }

    private static boolean harvestBlock(EntityPlayerMP player, BlockPos pos, ItemStack tool, boolean playerAction, boolean checkHarvest, int experience) {
        World world = player.world;
        IBlockState state = world.getBlockState(pos);
        Block block = state.getBlock();
        if (block.isAir(state, world, pos) || state.getBlockHardness(world, pos) < 0) return false;
        TileEntity tile = world.getTileEntity(pos);
        boolean canHarvest;
        ItemStack dropsTool = tool;
        if (playerAction) {
            if ((block instanceof BlockCommandBlock || block instanceof BlockStructure) && !player.canUseCommandBlock()) {
                world.notifyBlockUpdate(pos, state, state, 3);
                return false;
            }
            ItemStack held = player.getHeldItemMainhand();
            if (!held.isEmpty() && held.getItem().onBlockStartBreak(held, pos, player)) return world.isAirBlock(pos); // Broken by the tool itself, as the Meka-Tool shears.

            held = player.getHeldItemMainhand();
            dropsTool = held.copy();
            canHarvest = block.canHarvestBlock(world, pos, player);
            if (!held.isEmpty()) {
                held.onBlockDestroyed(world, state, pos, player);
                if (held.isEmpty()) ForgeEventFactory.onPlayerDestroyItem(player, dropsTool, EnumHand.MAIN_HAND);
            }
        } else canHarvest = !checkHarvest || block.canHarvestBlock(world, pos, player);

        IBlockState removalState = playerAction ? world.getBlockState(pos) : state;
        Block removalBlock = removalState.getBlock();
        boolean willHarvest = canHarvest;
        long started = Harvest.startPart();
        boolean removed = MiningBlockUpdates.remove(world, pos, () -> removalBlock.removedByPlayer(removalState, world, pos, player, willHarvest));
        if (removed) removalBlock.onPlayerDestroy(world, pos, removalState);
        Harvest.finishPart(Part.REMOVE, started);
        if (!removed) return false;

        if (canHarvest) {
            started = Harvest.startPart();
            block.harvestBlock(world, player, pos, state, tile, dropsTool);
            Harvest.finishPart(Part.DROPS, started);
        }
        if (!checkHarvest) player.addStat(StatList.getObjectUseStats(tool.getItem()));
        if (experience > 0) {
            started = Harvest.startPart();
            block.dropXpOnBlockBreak(world, pos, experience);
            Harvest.finishPart(Part.EXPERIENCE, started);
        }
        return true;
    }


    /** Shows each nearby player the breaking effects according to their Gather setting. */
    public static final class Effects {

        private final AtomicDisassemblerParticles particles = new AtomicDisassemblerParticles();
        private final Set<EntityPlayerMP> viewers = new HashSet<>();

        public void broke(EntityPlayerMP user, BlockPos pos, IBlockState state) {
            long started = Harvest.startPart();
            Block block = state.getBlock();
            particles.add(block, block.getMetaFromState(state));
            SoundType sound = block.getSoundType(state, user.world, pos, user);
            for (EntityPlayer player : user.world.playerEntities) { // As far as vanilla's break event reaches.
                if (!(player instanceof EntityPlayerMP) || player.getDistanceSq(pos) >= 64 * 64) continue;
                EntityPlayerMP viewer = (EntityPlayerMP) player;
                if (!GabaAna.of(viewer).gather) {
                    BlockBreakEffects.show(viewer, pos, state);
                    continue;
                }
                viewers.add(viewer);
                viewer.connection.sendPacket(new SPacketSoundEffect(sound.getBreakSound(), SoundCategory.BLOCKS, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                        (sound.getVolume() + 1) / 2, sound.getPitch() * 0.8F));
            }
            Harvest.finishPart(Part.EFFECTS, started);
        }

        public void gather(Coord4D origin) {
            for (EntityPlayerMP viewer : viewers)
                particles.send(GabaAna.of(viewer).particleLimit, (state, count) -> viewer.connection.sendPacket(new SPacketParticles(
                        EnumParticleTypes.BLOCK_CRACK, false, origin.x + 0.5F, origin.y + 0.5F, origin.z + 0.5F, 0.3F, 0.3F, 0.3F, 0.15F, count, state)));
        }

    }

}
