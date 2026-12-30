import cofh.core.init.CoreEnchantments;
import com.lothrazar.cyclicmagic.enchant.EnchantMultishot;
import com.lothrazar.cyclicmagic.enchant.EnchantQuickdraw;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.enchant.CyclicEnchantments;
import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import mekanism.api.gas.GasStack;
import mekanism.common.CommonPlayerTickHandler;
import mekanism.common.Mekanism;
import mekanism.common.MekanismFluids;
import mekanism.common.entity.EntityFlame;
import mekanism.common.item.ItemElectricBow;
import mekanism.common.item.ItemFlamethrower;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.entity.player.PlayerCapabilities;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.init.Enchantments;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraft.world.WorldProviderSurface;
import net.minecraftforge.event.entity.living.LivingEvent.LivingUpdateEvent;
import net.minecraftforge.event.entity.player.ArrowLooseEvent;
import net.minecraftforge.fml.common.registry.ForgeRegistries;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.UUID;

// devtest: with Mixins
/** Cyclic's Multishot and Quickdraw on Electric Bow and Flamethrower. */
public class CyclicEnchantmentsCheck extends Machines {

    static List<Entity> spawned = new ArrayList<>();
    static Target aimed;
    static long time;
    static final List<Entity> loaded = new ArrayList<>(); // The world's.

    static class Range extends TestWorld {

        @Override public boolean spawnEntity(Entity entity) { return spawned.add(entity); }
        @Override public long getTotalWorldTime() { return CyclicEnchantmentsCheck.time; }
        @Override public RayTraceResult rayTraceBlocks(Vec3d from, Vec3d to, boolean stopOnLiquid, boolean ignoreBlockWithoutBoundingBox, boolean returnLastUncollidableBlock) { return null; }
        @Override public void playSound(EntityPlayer player, double x, double y, double z, SoundEvent sound, SoundCategory category, float volume, float pitch) { }

    }

    /** Hurt again only half its invulnerable time later. */
    static class Target extends Gear.Wearer {

        int hits;

        @Override public boolean canBeCollidedWith() { return true; }
        @Override public void setFire(int seconds) {}

        @Override
        public boolean attackEntityFrom(DamageSource source, float amount) {
            if (hurtResistantTime > 10) return false;
            hurtResistantTime = 20;
            hits++;
            return true;
        }

    }

    static class Shooter extends Gear.Wearer {

        int draws;

        @Override public ItemStack getHeldItem(EnumHand hand) { return hand == EnumHand.MAIN_HAND ? held : ItemStack.EMPTY; }
        @Override public ItemStack getActiveItemStack() { return held; }
        @Override public boolean isHandActive() { return true; }
        @Override protected void updateActiveHand() { draws++; }
        @Override public boolean canAttackPlayer(EntityPlayer other) { return true; }
        @Override public boolean isRiding() { return true; } // Without a jetpack.
        @Override public int getEntityId() { return 7; }
        @Override public float getEyeHeight() { return 1.62F; }

    }

    private static Shooter shooter;
    private static World world;

    public static void main(String[] args) throws Exception {
        Gear.setUp();
        MekanismTweaks.enableMultishot = MekanismTweaks.enableFlameLevels = true;
        EnchantMultishot multishot = new EnchantMultishot();
        EnchantQuickdraw quickdraw = new EnchantQuickdraw();
        ForgeRegistries.ENCHANTMENTS.register(multishot.setRegistryName("cyclicmagic", "enchantment.multishot"));
        ForgeRegistries.ENCHANTMENTS.register(quickdraw.setRegistryName("cyclicmagic", "enchantment.quickdraw"));

        world = (World) unsafe.allocateInstance(Range.class);
        unsafe.putObject(world, unsafe.objectFieldOffset(World.class.getField("loadedEntityList")), loaded);
        set(World.class, "provider", world, new WorldProviderSurface());
        set(World.class, "rand", world, new Random(0));
        shooter = (Shooter) unsafe.allocateInstance(Shooter.class);
        shooter.world = world;
        set(Entity.class, "rand", shooter, new Random(0));
        shooter.capabilities = new PlayerCapabilities();
        shooter.inventory = new InventoryPlayer(shooter);
        shooter.setPosition(0, 64, 0);

        ItemElectricBow bow = register(31000, (ItemElectricBow) new ItemElectricBow().setRegistryName("mekanism", "electricbow"));
        ItemStack stack = new ItemStack(bow), flamethrower = new ItemStack(register(31001, (ItemFlamethrower) new ItemFlamethrower().setRegistryName("mekanism", "flamethrower")));
        for (Enchantment enchantment : new Enchantment[]{multishot, quickdraw}) {
            check(enchantment.getName() + " goes on Electric Bow, Flamethrower and bows", enchantment.canApply(stack) && enchantment.canApply(flamethrower) && enchantment.canApply(new ItemStack(Items.BOW)));
            check(enchantment.getName() + " does not go on swords", !enchantment.canApply(new ItemStack(Items.DIAMOND_SWORD)));
        }

        bow.setEnergy(stack, 10000);
        Gear.enchant(stack, Enchantments.POWER, 4);
        Gear.enchant(stack, Enchantments.PUNCH, 2);
        Gear.enchant(stack, Enchantments.FLAME, 1);
        shooter.inventory.mainInventory.set(0, stack);
        shooter.inventory.mainInventory.set(1, new ItemStack(Items.ARROW, 64));
        shooter.held = stack;
        shoot(bow, stack);
        check("Electric Bow without it fires an arrow (" + spawned.size() + ")", spawned.size() == 1);
        double use = 10000 - bow.getEnergy(stack);

        Gear.enchant(stack, multishot, 1);
        shoot(bow, stack);
        checkArrows("Electric Bow fires three", 10000 - use - bow.getEnergy(stack), use);
        spawned.clear();
        multishot.onPlayerUpdate(new ArrowLooseEvent(shooter, stack, world, 30, true));
        check("Cyclic adds none of its own to Electric Bow (" + spawned.size() + ")", spawned.isEmpty());
        ItemStack vanilla = new ItemStack(Items.BOW);
        Gear.enchant(vanilla, multishot, 1);
        multishot.onPlayerUpdate(new ArrowLooseEvent(shooter, vanilla, world, 30, true));
        check("Cyclic adds two to a bow as before (" + spawned.size() + ")", spawned.size() == 2);

        if (CoreEnchantments.multishot == null) CoreEnchantments.preInit();
        double energy = bow.getEnergy(stack);
        spawned.clear();
        cofh.core.proxy.EventHandler.INSTANCE.handleArrowLooseEvent(new ArrowLooseEvent(shooter, stack, world, 30, true));
        checkArrows("CoFH Core's shot of Electric Bow is three", energy - bow.getEnergy(stack), use);

        LivingUpdateEvent update = new LivingUpdateEvent(shooter);
        quickdraw.onPlayerUpdate(update);
        check("Electric Bow without Quickdraw draws as before (" + shooter.draws + ")", shooter.draws == 0);
        Gear.enchant(stack, quickdraw, 1);
        quickdraw.onPlayerUpdate(update);
        check("Quickdraw draws it two more ticks a tick (" + shooter.draws + ")", shooter.draws == 2);

        Gear.enchant(flamethrower, multishot, 1);
        shooter.inventory.mainInventory.set(0, flamethrower);
        check("Flamethrower has Multishot", CyclicEnchantments.hasMultishot(shooter.inventory.getCurrentItem()));
        spawned.clear();
        if (!ForgeRegistries.ENCHANTMENTS.containsValue(CoreEnchantments.multishot)) ForgeRegistries.ENCHANTMENTS.register(CoreEnchantments.multishot);
        CommonPlayerTickHandler handler = new CommonPlayerTickHandler();
        shooter.setUniqueId(UUID.randomUUID());
        Mekanism.playerState.init(world);
        Mekanism.playerState.setFlamethrowerState(shooter.getUniqueID(), true, false);
        for (int pulls : new int[] {1, 3}) for (Enchantment[] others : new Enchantment[][] {{}, {multishot}, {multishot, CoreEnchantments.multishot}}) { // Two flames beside, and one more of each by CoFH Core's.
            ItemStack weapon = new ItemStack(flamethrower.getItem());
            ((ItemFlamethrower) weapon.getItem()).addGas(weapon, new GasStack(MekanismFluids.Hydrogen, 100));
            if (pulls > 1) Gear.enchant(weapon, quickdraw, 1);
            for (Enchantment other : others) Gear.enchant(weapon, other, 1);
            shooter.inventory.mainInventory.set(0, weapon);
            shooter.held = weapon;
            int filled = ((ItemFlamethrower) weapon.getItem()).getGas(weapon).amount;
            spawned.clear();
            handler.tickEnd(shooter);
            int flames = pulls * (others.length == 0 ? 1 : 3 * others.length), used = filled - ((ItemFlamethrower) weapon.getItem()).getGas(weapon).amount;
            check("Flamethrower with" + (pulls > 1 ? "" : "out") + " Quickdraw and " + others.length + " Multishot fires " + spawned.size() + " for " + used + " mB", spawned.size() == flames && used == pulls);
            Target target = (Target) unsafe.allocateInstance(Target.class);
            Method burn = EntityFlame.class.getDeclaredMethod("burn", Entity.class);
            burn.setAccessible(true);
            for (Entity shot : new ArrayList<>(spawned)) burn.invoke(shot, target);
            check("Each of them hurts what it hits (" + target.hits + ")", target.hits == spawned.size());
            check("They are one volley", spawned.size() == 1 || spawned.get(0).getEntityData().getLong(EnchantmentEffect.VOLLEY) != 0 && spawned.stream().map(shot -> shot.getEntityData().getLong(EnchantmentEffect.VOLLEY)).distinct().count() == 1);
        }

        for (double distance = 5; distance < 5.4; distance += 0.1) { // Within a tick's flight, for flames to arrive at any part of one.
            int[] hits = new int[2];
            for (int pulls = 0; pulls < 2; pulls++) {
                ItemStack weapon = new ItemStack(flamethrower.getItem());
                for (int fill = 0; fill < 100; fill++) ((ItemFlamethrower) weapon.getItem()).addGas(weapon, new GasStack(MekanismFluids.Hydrogen, 100));
                if (pulls > 0) Gear.enchant(weapon, quickdraw, 1);
                shooter.inventory.mainInventory.set(0, weapon);
                shooter.held = weapon;
                spawned.clear();
                aimed = (Target) unsafe.allocateInstance(Target.class);
                aimed.capabilities = new PlayerCapabilities();
                aimed.setPosition(shooter.getLookVec().x * distance, 65, shooter.getLookVec().z * distance);
                aimed.setEntityBoundingBox(new AxisAlignedBB(-0.5, 64, -0.5, 0.5, 67, 0.5).offset(aimed.posX, 0, aimed.posZ));
                for (int tick = 0; tick < 100; tick++) {
                    time++;
                    handler.tickEnd(shooter);
                    loaded.clear();
                    loaded.addAll(spawned);
                    loaded.add(aimed);
                    for (Entity shot : new ArrayList<>(spawned)) shot.onUpdate();
                    spawned.removeIf(shot -> shot.isDead);
                    if (aimed.hurtResistantTime > 0) aimed.hurtResistantTime--;
                }
                hits[pulls] = aimed.hits;
            }
            check("Held for 5 seconds " + distance + " blocks away, Quickdraw's flames hurt three times as often (" + hits[0] + ", " + hits[1] + ")", hits[0] > 0 && hits[1] == 3 * hits[0]);
        }
        System.exit(fails == 0 ? 0 : 1);
    }

    static void shoot(ItemElectricBow bow, ItemStack stack) {
        spawned.clear();
        bow.onPlayerStoppedUsing(stack, world, shooter, bow.getMaxItemUseDuration(stack) - 30);
    }

    static void checkArrows(String name, double used, double use) {
        boolean same = spawned.size() == 3;
        if (same) {
            EntityArrow own = (EntityArrow) spawned.get(2);
            for (int i = 0; i < 2; i++) {
                EntityArrow arrow = (EntityArrow) spawned.get(i);
                same &= beside(own, arrow) && arrow.getDamage() == own.getDamage() && arrow.getIsCritical() == own.getIsCritical() && arrow.isBurning() == own.isBurning() && arrow.motionX == own.motionX && arrow.motionZ == own.motionZ
                        && arrow.shootingEntity == shooter && arrow.pickupStatus == EntityArrow.PickupStatus.CREATIVE_ONLY && !arrow.getUniqueID().equals(own.getUniqueID())
                        && arrow.getEntityData().getInteger("Flame") == own.getEntityData().getInteger("Flame");
            }
        }
        check(name + ", alike and a block beside (" + spawned.size() + ")", same);
        check(name + ", for the energy of one (" + used + " J)", used == use && use > 0);
    }

    static boolean beside(Entity own, Entity other) {
        double x = other.posX - own.posX, z = other.posZ - own.posZ;
        return Math.abs(x * x + z * z - 1) < 1e-3 && other.posY == own.posY;
    }

}
