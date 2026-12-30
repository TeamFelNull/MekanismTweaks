package dev.felnull.mekanismtweaks.misc;

import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.misc.GabaAna.Harvest;
import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.network.play.server.SPacketEffect;
import net.minecraft.network.play.server.SPacketSoundEffect;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

public final class BlockBreakEffects {

    public static boolean useVanillaEvent(World world, EntityPlayer player, int type, BlockPos pos, int data) {
        if (Harvest.breaking(player, pos.getX(), pos.getY(), pos.getZ())) return false;
        if (MekanismTweaks.enableGabaAna && type == 2001 && player instanceof EntityPlayerMP && player.getHeldItemMainhand().getItem() instanceof MiningTool) {
            IBlockState state = Block.getStateById(data);
            if (GabaAna.of(player).particleLimit == 0) show((EntityPlayerMP) player, pos, state);
            broadcast(world, player, pos, state);
            return false;
        }
        return true;
    }

    public static void broadcast(World world, EntityPlayer excluded, BlockPos pos, IBlockState state) {
        for (EntityPlayer player : world.playerEntities)
            if (player != excluded && player instanceof EntityPlayerMP && player.getDistanceSq(pos) < 64 * 64)
                show((EntityPlayerMP) player, pos, state);
    }

    public static void show(EntityPlayerMP viewer, BlockPos pos, IBlockState state) {
        if (!MekanismTweaks.enableGabaAna || GabaAna.of(viewer).particleLimit > 0) {
            viewer.connection.sendPacket(new SPacketEffect(2001, pos, Block.getStateId(state), false));
            return;
        }
        SoundType sound = state.getBlock().getSoundType(state, viewer.world, pos, viewer);
        viewer.connection.sendPacket(new SPacketSoundEffect(sound.getBreakSound(), SoundCategory.BLOCKS,
                pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, (sound.getVolume() + 1) / 2, sound.getPitch() * 0.8F));
    }

}
