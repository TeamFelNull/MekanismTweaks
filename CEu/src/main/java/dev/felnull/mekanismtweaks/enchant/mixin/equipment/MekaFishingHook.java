package dev.felnull.mekanismtweaks.enchant.mixin.equipment;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect.BaitedHook;
import dev.felnull.mekanismtweaks.module.ModuleEffect;
import dev.felnull.mekanismtweaks.module.UnitLevels;
import mekanism.api.gear.IModule;
import mekanism.api.gear.ModuleData;
import mekanism.common.MekanismModules;
import mekanism.common.capabilities.Capabilities;
import mekanism.common.content.gear.mekafishrod.IMekaFishHook;
import mekanism.common.item.ItemMekaFishingRod;
import net.minecraft.block.material.Material;
import net.minecraft.entity.Entity;
import net.minecraft.entity.MoverType;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.projectile.EntityFishHook;
import net.minecraft.init.Enchantments;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.storage.loot.LootContext;
import net.minecraft.world.storage.loot.LootTable;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import net.minecraftforge.items.ItemHandlerHelper;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Slice;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** What Lure and the Bait Modules do past vanilla's levels. */
@Mixin(EntityFishHook.class)
abstract class MekaFishingHook extends Entity implements BaitedHook {

    @Shadow private EntityPlayer angler;
    @Shadow private int ticksCatchable;
    @Shadow private int ticksCatchableDelay;
    @Shadow private int ticksCaughtDelay;
    @Shadow private int lureSpeed;
    @Unique private int nin$bait;
    @Unique private double nin$castSpeed;
    @Unique private static final byte nin$bite = 32, nin$escape = 33; // Unused by vanilla's entities' states.
    @Unique private boolean nin$waitOver;
    @Unique private boolean nin$bitten; // On clients.
    @Unique private int nin$catches = 1;
    @Unique private int nin$extraXp;

    MekaFishingHook(World world) {
        super(world);
    }

    @Inject(method = "onUpdate", at = @At("HEAD"))
    private void measureCastAndPull(CallbackInfo ci) {
        if (world.isRemote && nin$bitten && isInWater()) motionY -= 0.2 * rand.nextFloat() * rand.nextFloat();
        if (ticksExisted == 1) nin$castSpeed = Math.sqrt(motionX * motionX + motionY * motionY + motionZ * motionZ);
    }

    @WrapOperation(method = "onUpdate", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/projectile/EntityFishHook;move(Lnet/minecraft/entity/MoverType;DDD)V"))
    private void landInWater(EntityFishHook hook, MoverType type, double x, double y, double z, Operation<Void> original) {
        if (!world.isRemote && x * x + y * y + z * z > 1 && nin$isMekaHook()) {
            Vec3d start = new Vec3d(posX, posY, posZ);
            RayTraceResult hit = world.rayTraceBlocks(start, start.add(x, y, z), true, false, false);
            if (hit != null && world.getBlockState(hit.getBlockPos()).getMaterial() == Material.WATER) {
                Vec3d landing = hit.hitVec.subtract(start).add(new Vec3d(x, y, z).normalize().scale(0.001));
                original.call(hook, type, landing.x, landing.y, landing.z);
                return;
            }
        }
        original.call(hook, type, x, y, z);
    }

    /** The server stops the hook where it is, up in the air, on finding the ground on its way, while clients move it on along the ground, and even into water. It stops only once landed, as there. */
    @WrapOperation(method = "checkCollision", at = @At(value = "FIELD", target = "Lnet/minecraft/entity/projectile/EntityFishHook;inGround:Z", opcode = Opcodes.PUTFIELD))
    private void stopOnceLanded(EntityFishHook hook, boolean inGround, Operation<Void> original) {
        original.call(hook, inGround && (!nin$isMekaHook() || onGround || collidedHorizontally));
    }

    /** The Bait goes on from what is left of the wait after Lure, where the rod has the energy it takes on the catch as Lure of its level. */
    @WrapOperation(method = "catchingFish", at = @At(value = "FIELD", target = "Lnet/minecraft/entity/projectile/EntityFishHook;ticksCaughtDelay:I", opcode = Opcodes.PUTFIELD, ordinal = 1),
            slice = @Slice(from = @At(value = "INVOKE", target = "Lnet/minecraft/util/math/MathHelper;getInt(Ljava/util/Random;II)I", ordinal = 2)))
    private void baitAfterLure(EntityFishHook hook, int delay, Operation<Void> original) {
        if (nin$isMekaHook()) {
            long wait = delay - 100L * (ModuleEffect.affordsEnchanting(angler, nin$rod(), Enchantments.LURE, nin$bait, 1) ? nin$bait : 0);
            nin$waitOver = wait <= 0;
            nin$catches = EnchantmentEffect.catches(wait, nin$castSpeed, getDistance(angler.posX, angler.posY + angler.getEyeHeight(), angler.posZ));
            delay = (int) Math.max(0, wait);
        }
        original.call(hook, delay);
    }

    @Override
    public void nin$bait(int units) {
        nin$bait = units;
    }

    @Override
    public long nin$lure() {
        return (long) lureSpeed + nin$bait;
    }

    /** A wait that takes no tick goes on to the bite within the tick, and so does the next one as soon as the fish got away: with none left to wait for, the hook is always being pulled down. */
    @WrapMethod(method = "catchingFish")
    private void biteWithoutWait(BlockPos pos, Operation<Void> original) {
        int before = ticksCatchable;
        original.call(pos);
        if (!nin$isMekaHook()) return;

        if (ticksCatchable <= 0 && ticksCatchableDelay <= 0 && ticksCaughtDelay <= 0) original.call(pos); // Rolls the next wait.
        if (nin$waitOver) {
            nin$waitOver = false;
            ticksCatchableDelay = 1; // The fish is there.
            while (ticksCatchable <= 0) original.call(pos); // Without the sky, vanilla lets some calls pass.
        }

        if (ticksCatchable > before) world.setEntityState(this, nin$bite);
        else if (ticksCatchable <= 0 && before > 0) world.setEntityState(this, nin$escape);
    }

    /** Clients move the hook by themselves, given only its speed every 5 ticks, so they pull it down by themselves while it is bitten, as the server does. */
    @SideOnly(Side.CLIENT)
    @Inject(method = "handleStatusUpdate", at = @At("HEAD"))
    private void showBite(byte id, CallbackInfo ci) {
        if (id == nin$bite) motionY = -0.4F * MathHelper.nextFloat(rand, 0.6F, 1);
        if (id == nin$bite || id == nin$escape) nin$bitten = id == nin$bite;
    }

    /** Vanilla floats the hook toward the top of the block it is in, however deep, so one that is always bitten would sink to the bottom. Deep down, it floats toward the surface. */
    @ModifyExpressionValue(method = "onUpdate", at = @At(value = "INVOKE", target = "Lnet/minecraft/block/BlockLiquid;getBlockLiquidHeight(Lnet/minecraft/block/state/IBlockState;Lnet/minecraft/world/IBlockAccess;Lnet/minecraft/util/math/BlockPos;)F"))
    private float floatToSurface(float height) {
        if (!nin$isMekaHook()) return height;
        BlockPos pos = new BlockPos(this), top = pos;
        while (world.getBlockState(top.up()).getMaterial() == Material.WATER) top = top.up();
        return height + Math.max(0, top.getY() - pos.getY() - 4); // As deep as nearly all of vanilla's bites end, which stay as they are.
    }

    @Unique
    private boolean nin$isMekaHook() {
        return angler != null && Capabilities.getMekaFishCap(this).map(IMekaFishHook::isMekaFishHook).orElse(false);
    }

    @WrapOperation(method = "handleHookRetraction", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/storage/loot/LootTable;generateLootForPools(Ljava/util/Random;Lnet/minecraft/world/storage/loot/LootContext;)Ljava/util/List;"))
    private List<ItemStack> catchAll(LootTable table, Random random, LootContext context, Operation<List<ItemStack>> original) {
        if (!nin$isMekaHook()) return original.call(table, random, context);
        List<ItemStack> loot = new ArrayList<>();
        int rolls = 0, multiple = MekanismTweaks.enableExtendedModule ? nin$units(MekanismModules.FISHING_MULTIPLE_UNIT) : 0;
        int luck = MekanismTweaks.enableExtendedModule ? nin$units(MekanismModules.FISHING_COLLECTING_UNIT) : 0;
        LootContext luckOfCatch = ModuleEffect.useEnchanting(angler, nin$rod(), Enchantments.LUCK_OF_THE_SEA, luck, 1) ? context
                : new LootContext(context.getLuck() - luck, (WorldServer) world, world.getLootTableManager(), this, angler, null);
        for (int catches = ModuleEffect.useEnchanting(angler, nin$rod(), Enchantments.LURE, nin$bait, 1) ? Math.max(1, nin$catches) : 1; catches > 0; catches--) { // For the energy of one, as machines do several operations in a tick.
            // Without MekanismMixinHelp's multiple, which makes them full stacks at all the units and none below.
            for (ItemStack stack : MekanismTweaks.enableExtendedModule ? table.generateLootForPools(random, luckOfCatch) : original.call(table, random, luckOfCatch)) {
                int single = stack.getCount();
                stack.setCount(ModuleEffect.multipleCatches(stack, multiple));
                rolls += (stack.getCount() + single - 1) / single;
                nin$merge(loot, stack);
            }
        }
        nin$extraXp = 0;
        for (rolls -= loot.size(); rolls > 0; rolls--) nin$extraXp += random.nextInt(6) + 1;
        return loot;
    }

    @ModifyArg(method = "handleHookRetraction", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/item/EntityXPOrb;<init>(Lnet/minecraft/world/World;DDDI)V"), index = 4)
    private int rewardEachCatch(int xp) {
        xp += nin$extraXp; // Vanilla gives an orb per stack, so the first one's takes the rest.
        nin$extraXp = 0;
        return xp;
    }

    /** Puts the stack into the loot, filling the same items' stacks first, so that many catches come as few items. */
    @Unique
    private static void nin$merge(List<ItemStack> loot, ItemStack stack) {
        for (ItemStack kept : loot) {
            if (stack.isEmpty()) return;
            if (ItemHandlerHelper.canItemStacksStack(kept, stack)) {
                int moved = Math.min(stack.getCount(), kept.getMaxStackSize() - kept.getCount());
                kept.grow(moved);
                stack.shrink(moved);
            }
        }
        while (!stack.isEmpty()) loot.add(stack.splitStack(Math.min(stack.getCount(), stack.getMaxStackSize())));
    }

    @Unique
    private ItemStack nin$rod() {
        return angler.getHeldItemMainhand().getItem() instanceof ItemMekaFishingRod ? angler.getHeldItemMainhand() : angler.getHeldItemOffhand();
    }

    @Unique
    private int nin$units(ModuleData<?> type) {
        ItemStack stack = nin$rod();
        IModule<?> module = stack.getItem() instanceof ItemMekaFishingRod ? ((ItemMekaFishingRod) stack.getItem()).getModule(stack, type) : null;
        return module != null && module.isEnabled() ? UnitLevels.of(module) : 0;
    }

}
