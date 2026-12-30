package dev.felnull.mekanismtweaks.misc;

import dev.felnull.mekanismtweaks.MekanismTweaks;
import io.netty.buffer.ByteBuf;
import mekanism.api.energy.IEnergizedItem;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;

import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;

/** A held mining tick has one tick's mining (MiningTool) and goes through the normal player block-break path. */
public final class AtomicDisassemblerContinuousMining {

    private static final Map<EntityPlayerMP, Burst> bursts = new WeakHashMap<>();

    private static final class Burst {

        private long tick = Long.MIN_VALUE;
        private int mined;
        private int traced;
        private double spent;
        private boolean working;
        private Vec3d eye;
        private World eyeWorld;
        private final MiningPower.BurstCharge charge = new MiningPower.BurstCharge();

        private void reset(long time) {
            if (tick == time) return;
            charge.finish();
            tick = time;
            mined = 0;
            traced = 0;
            spent = 0;
        }

    }

    public static void finishPreviousTick(EntityPlayerMP player) {
        Burst burst = bursts.get(player);
        if (burst != null) burst.reset(player.world.getTotalWorldTime());
    }

    public static boolean measureHarvest(EntityPlayerMP player, BooleanSupplier original) {
        Burst burst = bursts.get(player);
        ItemStack stack = player.getHeldItemMainhand();
        int limit = limit(stack);
        if (burst == null || burst.tick != player.world.getTotalWorldTime() || limit <= 1 || player.isCreative()) return original.getAsBoolean();
        IEnergizedItem tool = (IEnergizedItem) stack.getItem();
        return burst.charge.measure(stack, limit, () -> tool.getEnergy(stack), stored -> tool.setEnergy(stack, stored), original);
    }

    public static void startedMining(EntityPlayerMP player) {
        ItemStack stack = player.getHeldItemMainhand();
        int limit = limit(stack);
        if (limit <= 1) return;
        Burst burst = bursts.computeIfAbsent(player, key -> new Burst());
        if (!burst.working) {
            burst.reset(player.world.getTotalWorldTime());
            burst.mined = limit;
        }
    }

    public static boolean canStart(EntityPlayer player, RayTraceResult hit) {
        if (hit == null || hit.typeOfHit != RayTraceResult.Type.BLOCK || player.isCreative() || player.isSpectator()) return false;
        ItemStack stack = player.getHeldItemMainhand();
        if (limit(stack) <= 1) return false;
        BlockPos pos = hit.getBlockPos();
        if (!player.world.isBlockLoaded(pos) || player.world.isAirBlock(pos)) return false;
        IBlockState state = player.world.getBlockState(pos);
        return work(player, stack, state, pos) <= 1 && canPay(player, stack, state, pos);
    }

    private static void mine(EntityPlayerMP player, float fromYaw, float fromPitch, float toYaw, float toPitch, int requested) {
        ItemStack stack = player.getHeldItemMainhand();
        if (!MekanismTweaks.enableMiscFeatures || player.isCreative() || player.isSpectator()) return;
        int limit = limit(stack);
        if (limit <= 1 || requested <= 0 || !validAim(fromYaw, fromPitch) || !validAim(toYaw, toPitch)) return;
        WorldServer world = player.getServerWorld();
        if (!player.isEntityAlive() || !world.playerEntities.contains(player)) return;
        Burst burst = bursts.computeIfAbsent(player, key -> new Burst());
        burst.reset(world.getTotalWorldTime());

        double reach = Math.max(0, (float) player.interactionManager.getBlockReachDistance() - 0.5F);
        if (reach <= 0 || burst.mined >= limit) return;
        float previousYaw = player.rotationYaw, previousPitch = player.rotationPitch;
        float yaw = previousYaw, pitch = previousPitch;
        float turn = MiningAim.turn(fromYaw, toYaw), tilt = toPitch - fromPitch;
        Vec3d currentEye = player.getPositionEyes(1);
        Vec3d previousEye = burst.eyeWorld == world && burst.eye.squareDistanceTo(currentEye) <= reach * reach ? burst.eye : currentEye;
        burst.eyeWorld = world;
        burst.eye = currentEye;
        Vec3d movement = currentEye.subtract(previousEye);
        double distance = movement.length();
        boolean swept = turn != 0 || tilt != 0 || distance != 0;
        int samples = MiningAim.samples(turn, tilt, distance, requested, limit, burst.traced);
        burst.working = true;
        try {
            for (int i = 0; i < samples && burst.mined < limit && player.world == world && player.getHeldItemMainhand() == stack; i++) {
                burst.traced++;
                float fraction = (i + 1F) / samples;
                // The break hooks use the same sample as the ray, including the blasting face.
                yaw = MathHelper.wrapDegrees(fromYaw + turn * fraction);
                pitch = fromPitch + tilt * fraction;
                player.rotationYaw = yaw;
                player.rotationPitch = pitch;
                Vec3d eye = previousEye.add(movement.scale(fraction));
                boolean mined = mineSample(player, world, stack, burst, reach, yaw, pitch, eye, currentEye);
                if (!mined && !swept || player.rotationYaw != yaw || player.rotationPitch != pitch) break;
            }
        } finally {
            if (player.rotationYaw == yaw && player.rotationPitch == pitch) {
                player.rotationYaw = previousYaw;
                player.rotationPitch = previousPitch;
            }
            burst.working = false;
        }
    }

    private static boolean validAim(float yaw, float pitch) {
        return Float.isFinite(yaw) && Math.abs(yaw) <= 180 && Float.isFinite(pitch) && Math.abs(pitch) <= 90;
    }

    private static boolean mineSample(EntityPlayerMP player, WorldServer world, ItemStack stack, Burst burst, double reach, float yaw, float pitch, Vec3d eye, Vec3d currentEye) {
        RayTraceResult hit = world.rayTraceBlocks(eye, eye.add(Vec3d.fromPitchYaw(pitch, yaw).scale(reach)), false, false, true);
        if (hit == null || hit.typeOfHit != RayTraceResult.Type.BLOCK || currentEye.squareDistanceTo(hit.hitVec) > reach * reach) return false;
        BlockPos pos = hit.getBlockPos();
        if (!world.isBlockLoaded(pos) || !world.getWorldBorder().contains(pos) || world.getMinecraftServer().isBlockProtected(world, pos, player)) return false;
        IBlockState state = world.getBlockState(pos);
        if (state.getBlock().isAir(state, world, pos)) return false;
        double work = work(player, stack, state, pos);
        if (work > 1 - burst.spent || !canPay(player, stack, state, pos)) return false;
        player.interactionManager.onBlockClicked(pos, hit.sideHit);
        if (world.getBlockState(pos) == state) return false;
        BlockBreakEffects.show(player, pos, state);
        burst.mined++;
        burst.spent += work;
        return true;
    }

    private static double work(EntityPlayer player, ItemStack stack, IBlockState state, BlockPos pos) {
        return ((MiningTool) stack.getItem()).nin$miningWork(player, stack, state, pos);
    }

    public static int limit(ItemStack stack) {
        return stack.getItem() instanceof MiningTool ? ((MiningTool) stack.getItem()).nin$miningLimit(stack) : 1;
    }

    private static boolean canPay(EntityPlayer player, ItemStack stack, IBlockState state, BlockPos pos) {
        return ((IEnergizedItem) stack.getItem()).getEnergy(stack) >= ((MiningTool) stack.getItem()).nin$breakEnergy(player, stack, state, pos);
    }

    public static class Message implements IMessage, IMessageHandler<Message, IMessage> {

        private float fromYaw, fromPitch, toYaw, toPitch;
        private int requested;

        public Message() {
        }

        public Message(float fromYaw, float fromPitch, float toYaw, float toPitch, int requested) {
            this.fromYaw = fromYaw;
            this.fromPitch = fromPitch;
            this.toYaw = toYaw;
            this.toPitch = toPitch;
            this.requested = requested;
        }

        @Override
        public void fromBytes(ByteBuf buf) {
            if (buf.readableBytes() < 18) return;
            fromYaw = buf.readFloat();
            fromPitch = buf.readFloat();
            toYaw = buf.readFloat();
            toPitch = buf.readFloat();
            requested = buf.readUnsignedShort();
        }

        @Override
        public void toBytes(ByteBuf buf) {
            buf.writeFloat(fromYaw);
            buf.writeFloat(fromPitch);
            buf.writeFloat(toYaw);
            buf.writeFloat(toPitch);
            buf.writeShort(requested);
        }

        @Override
        public IMessage onMessage(Message message, MessageContext context) {
            EntityPlayerMP player = context.getServerHandler().player;
            player.getServerWorld().addScheduledTask(() -> mine(player, message.fromYaw, message.fromPitch, message.toYaw, message.toPitch, message.requested));
            return null;
        }

    }

}
