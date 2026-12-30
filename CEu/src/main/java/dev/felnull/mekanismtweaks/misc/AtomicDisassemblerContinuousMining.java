package dev.felnull.mekanismtweaks.misc;

import dev.felnull.mekanismtweaks.MekanismTweaks;
import io.netty.buffer.ByteBuf;
import it.unimi.dsi.fastutil.doubles.DoubleArrayList;
import mekanism.api.Action;
import mekanism.api.AutomationType;
import mekanism.api.energy.IEnergyContainer;
import mekanism.common.util.StorageUtils;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.network.play.server.SPacketEffect;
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
import java.util.function.DoubleFunction;

/** A held mining tick has one tick's mining (MiningTool) and goes through the normal player block-break path. */
public final class AtomicDisassemblerContinuousMining {

    private static final Map<EntityPlayerMP, Burst> bursts = new WeakHashMap<>();
    private static final ThreadLocal<Burst> mining = new ThreadLocal<>();

    private static final class Burst {

        private long tick = Long.MIN_VALUE;
        private int mined;
        private int traced;
        private double spent;
        private boolean working;
        private Vec3d eye;
        private World eyeWorld;
        private IEnergyContainer energy;
        private ItemStack tool;
        private int limit;
        private int successful;
        private double paid;
        private double veinEnergy;
        private RayTraceResult hit;

        private void reset(long time) {
            if (tick == time) return;
            if (energy != null && successful > 0 && paid > 0) {
                double extra = MiningPower.extraBurstCost(paid, successful, limit, energy.getEnergy());
                if (extra > 0) energy.extract(extra, Action.EXECUTE, AutomationType.MANUAL);
            }
            tick = time;
            mined = 0;
            traced = 0;
            spent = 0;
            successful = 0;
            paid = 0;
            energy = null;
            tool = null;
        }

    }

    public static void startedMining(EntityPlayerMP player) {
        ItemStack stack = player.getHeldItemMainhand();
        int limit = limit(stack);
        if (limit <= 1) return;
        Burst burst = bursts.computeIfAbsent(player, key -> new Burst());
        if (!burst.working) {
            burst.reset(player.world.getTotalWorldTime());
            burst.mined = limit;
            burst.eye = player.getPositionEyes(1);
            burst.eyeWorld = player.world;
        }
    }

    public static void finishPreviousTick(EntityPlayerMP player) {
        Burst burst = bursts.get(player);
        if (burst != null) burst.reset(player.world.getTotalWorldTime());
    }

    public static void excludeVeinEnergy(double energy) {
        Burst burst = mining.get();
        if (burst != null) burst.veinEnergy += energy;
    }

    public static RayTraceResult burstHit(BlockPos pos) {
        Burst burst = mining.get();
        RayTraceResult hit = burst == null ? null : burst.hit;
        return hit != null && pos.equals(hit.getBlockPos()) ? hit : null;
    }

    public static boolean firstHarvest(EntityPlayerMP player, BlockPos pos, BooleanSupplier harvest) {
        Burst burst = bursts.get(player);
        if (burst == null || burst.working || burst.tick != player.world.getTotalWorldTime() || burst.successful != 0) return harvest.getAsBoolean();
        ItemStack tool = player.getHeldItemMainhand();
        int limit = limit(tool);
        if (limit <= 1 || player.isCreative() || burst.mined != limit) return harvest.getAsBoolean();
        IBlockState state = player.world.getBlockState(pos);
        double work = work(player, tool, state, pos);
        if (work > 1 || !bindEnergy(burst, tool, limit)) return harvest.getAsBoolean();
        return measureHarvest(burst, work, harvest);
    }

    private static boolean bindEnergy(Burst burst, ItemStack tool, int limit) {
        if (burst.tool != null) return burst.tool == tool;
        burst.energy = StorageUtils.getEnergyContainer(tool, 0);
        if (burst.energy == null) return false;
        burst.tool = tool;
        burst.limit = limit;
        return true;
    }

    private static boolean measureHarvest(Burst burst, double work, BooleanSupplier harvest) {
        double stored = burst.energy.getEnergy();
        burst.veinEnergy = 0;
        Burst previous = mining.get();
        mining.set(burst);
        try {
            if (!harvest.getAsBoolean()) return false;
            burst.paid += Math.max(0, stored - burst.energy.getEnergy() - burst.veinEnergy);
            burst.successful++;
            burst.spent += work;
            return true;
        } finally {
            if (previous == null) mining.remove();
            else mining.set(previous);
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
        if (!bindEnergy(burst, stack, limit)) return;
        float previousYaw = player.rotationYaw, previousPitch = player.rotationPitch;
        float yaw = previousYaw, pitch = previousPitch;
        float turn = MiningAim.turn(fromYaw, toYaw), tilt = toPitch - fromPitch;
        Vec3d currentEye = player.getPositionEyes(1);
        Vec3d previousEye = burst.eyeWorld == world && burst.eye.squareDistanceTo(currentEye) <= reach * reach ? burst.eye : currentEye;
        burst.eyeWorld = world;
        burst.eye = currentEye;
        Vec3d movement = currentEye.subtract(previousEye);
        boolean swept = turn != 0 || tilt != 0 || movement.lengthSquared() != 0;
        int available = Math.max(256, limit) - burst.traced;
        if (available <= 0) return;
        DoubleArrayList path = null;
        if (swept) {
            path = new DoubleArrayList();
            if (available > 1) {
                DoubleFunction<Vec3d> tip = time -> previousEye.add(movement.scale(time))
                        .add(Vec3d.fromPitchYaw((float) (fromPitch + tilt * time), (float) (fromYaw + turn * time)).scale(reach));
                traceSweep(path, tip, 0, tip.apply(0), 1, tip.apply(1), available - 1);
            }
            path.add(1);
        }
        int stationarySamples = Math.min(available, requested);
        burst.working = true;
        try {
            for (int i = 0; i < (path == null ? stationarySamples : path.size()) && burst.mined < limit
                    && player.world == world && player.getHeldItemMainhand() == stack; i++) {
                burst.traced++;
                float fraction = path == null ? 1F : (float) path.getDouble(i);
                // The break hooks use the same sample as the ray, including the blasting face.
                yaw = MathHelper.wrapDegrees(fromYaw + turn * fraction);
                pitch = fromPitch + tilt * fraction;
                player.rotationYaw = yaw;
                player.rotationPitch = pitch;
                Vec3d eye = previousEye.add(movement.scale(fraction));
                boolean mined = mineSample(player, world, stack, burst, reach, yaw, pitch, eye, currentEye);
                if (player.rotationYaw != yaw || player.rotationPitch != pitch || !mined && path == null) break;
                if (mined && path != null && path.size() < available) path.add(fraction);
            }
        } finally {
            if (player.rotationYaw == yaw && player.rotationPitch == pitch) {
                player.rotationYaw = previousYaw;
                player.rotationPitch = previousPitch;
            }
            burst.working = false;
        }
    }

    private static void traceSweep(DoubleArrayList path, DoubleFunction<Vec3d> tip, double start, Vec3d from, double end, Vec3d to, int limit) {
        if (path.size() >= limit) return;
        double middle = (start + end) / 2;
        Vec3d midpoint = tip.apply(middle);
        // Walk curved sweeps in voxel order, approximating the arc only within a fraction of a block.
        if (midpoint.squareDistanceTo(from.add(to).scale(0.5)) > 1D / 64) {
            traceSweep(path, tip, start, from, middle, midpoint, limit);
            traceSweep(path, tip, middle, midpoint, end, to, limit);
            return;
        }
        Vec3d delta = to.subtract(from);
        double dx = 1 / Math.abs(delta.x), dy = 1 / Math.abs(delta.y), dz = 1 / Math.abs(delta.z);
        double x = firstBoundary(from.x, delta.x), y = firstBoundary(from.y, delta.y), z = firstBoundary(from.z, delta.z);
        double cellStart = 0;
        while (cellStart < 1 && path.size() < limit) {
            double next = Math.min(1, Math.min(x, Math.min(y, z)));
            if (next > cellStart) path.add(start + (end - start) * (cellStart + next) / 2);
            if (x == next) x += dx;
            if (y == next) y += dy;
            if (z == next) z += dz;
            cellStart = next;
        }
    }

    private static double firstBoundary(double position, double delta) {
        if (delta == 0) return Double.POSITIVE_INFINITY;
        double boundary = delta > 0 ? Math.floor(position) + 1 : Math.ceil(position) - 1;
        return (boundary - position) / delta;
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
        burst.hit = hit;
        try {
            if (!measureHarvest(burst, work, () -> {
                player.interactionManager.onBlockClicked(pos, hit.sideHit);
                return world.getBlockState(pos) != state;
            })) return false;
        } finally {
            burst.hit = null;
        }
        if (!MekanismTweaks.enableGabaAna) player.connection.sendPacket(new SPacketEffect(2001, pos, Block.getStateId(state), false));
        burst.mined++;
        return true;
    }

    private static double work(EntityPlayer player, ItemStack stack, IBlockState state, BlockPos pos) {
        return ((MiningTool) stack.getItem()).nin$miningWork(player, stack, state, pos);
    }

    public static int limit(ItemStack stack) {
        return stack.getItem() instanceof MiningTool ? ((MiningTool) stack.getItem()).nin$miningLimit(stack) : 1;
    }

    private static boolean canPay(EntityPlayer player, ItemStack stack, IBlockState state, BlockPos pos) {
        return StorageUtils.getStoredEnergy(stack) >= ((MiningTool) stack.getItem()).nin$breakEnergy(player, stack, state, pos);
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
