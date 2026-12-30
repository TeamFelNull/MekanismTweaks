// devtest: with Mixins

import com.google.common.base.Predicate;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.misc.MekaToolEnergy;
import dev.felnull.mekanismtweaks.module.ToolAttack;
import dev.felnull.mekanismtweaks.module.mixin.mekasuit.AttackCooldown;
import mekanism.api.energy.IEnergyContainer;
import mekanism.api.gear.config.ModuleBooleanData;
import mekanism.api.gear.config.ModuleEnumData;
import mekanism.common.MekanismModules;
import mekanism.common.content.gear.Module;
import mekanism.common.content.gear.ModuleConfigItem;
import mekanism.common.entity.EntityRobit;
import mekanism.common.item.ItemMekaTool;
import mekanism.common.item.armor.ItemMekaSuitHelmet;
import mekanism.common.item.armor.ItemMekaSuitPants;
import mekanism.common.util.StorageUtils;
import moremekasuitmodules.common.MekaSuitMoreModules;
import moremekasuitmodules.common.content.gear.mekanism.mekasuit.ModuleAutomaticAttackUnit;
import moremekasuitmodules.common.content.gear.mekanism.mekasuit.ModuleAutomaticAttackUnit.TickAttack;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityHanging;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.EnumCreatureAttribute;
import net.minecraft.entity.MultiPartEntityPart;
import net.minecraft.entity.ai.EntityAITasks;
import net.minecraft.entity.ai.attributes.AttributeMap;
import net.minecraft.entity.ai.attributes.IAttribute;
import net.minecraft.entity.ai.attributes.IAttributeInstance;
import net.minecraft.entity.boss.EntityDragon;
import net.minecraft.entity.item.EntityArmorStand;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.item.EntityItemFrame;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.entity.passive.EntityCow;
import net.minecraft.entity.passive.EntityVillager;
import net.minecraft.entity.passive.EntityWolf;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.entity.player.PlayerCapabilities;
import net.minecraft.entity.projectile.EntityLargeFireball;
import net.minecraft.entity.projectile.EntitySnowball;
import net.minecraft.init.Enchantments;
import net.minecraft.init.Items;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.potion.Potion;
import net.minecraft.server.management.PlayerChunkMap;
import net.minecraft.server.management.PlayerInteractionManager;
import net.minecraft.stats.StatBase;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.GameRules;
import net.minecraft.world.GameType;
import net.minecraft.world.World;
import net.minecraft.world.WorldProviderSurface;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.SimpleNetworkWrapper;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

public class AutomaticAttackCheck extends Gear {

    /** Counts what is sent. */
    static class Network extends SimpleNetworkWrapper {

        int sent;

        Network() { super(null); }

        @Override public void sendTo(IMessage message, EntityPlayerMP player) { sent++; }

    }

    static class SeenWorld extends WorldServer {

        SeenWorld() { super(null, null, null, 0, null); }

        @Override public PlayerChunkMap getPlayerChunkMap() { return chunks; }

    }

    static class Watched extends PlayerChunkMap {

        Watched() { super(null); }

        @Override public boolean isPlayerWatchingChunk(EntityPlayerMP player, int chunkX, int chunkZ) { return true; }

    }

    private static Network network;
    private static SeenWorld seen;
    private static Watched chunks;

    static class Attacker extends FakePlayer {

        UUID id;
        boolean tires;

        Attacker() { super(null, null); }

        @Override public UUID getUniqueID() { return id; }
        @Override public boolean isCreative() { return true; }
        @Override public void swingArm(EnumHand hand) { }
        @Override public ItemStack getItemStackFromSlot(EntityEquipmentSlot slot) { return ItemStack.EMPTY; }
        @Override public ItemStack getHeldItemMainhand() { return ItemStack.EMPTY; }
        @Override public ItemStack getHeldItem(EnumHand hand) { return getHeldItemMainhand(); }
        @Override public Iterable<ItemStack> getArmorInventoryList() { return Collections.emptyList(); }
        @Override public boolean isSprinting() { return false; }
        @Override public boolean isOnLadder() { return false; }
        @Override public boolean isInWater() { return false; }
        @Override public boolean isRiding() { return false; }
        @Override public boolean isPotionActive(Potion potion) { return false; }
        @Override public void addExhaustion(float exhaustion) { if (!tires) throw new AssertionError("It hungers"); }
        @Override public void addStat(StatBase stat, int amount) { }
        @Override public void onEnchantmentCritical(Entity target) { }
        @Override public WorldServer getServerWorld() { return seen; }
        @Override public IAttributeInstance getEntityAttribute(IAttribute attribute) { return new AttributeMap().registerAttribute(attribute); }

    }

    /** Takes a hit only when not invulnerable, as the game's do. */
    static class Target extends EntityArmorStand {

        int hits, blocked, health;
        float taken;
        DamageSource source;

        Target() { super(null); }

        @Override public boolean canBeCollidedWith() { return true; }
        @Override public Iterable<ItemStack> getHeldEquipment() { return Collections.emptyList(); }
        @Override public EntityLivingBase getAttackingEntity() { return null; }
        @Override public ITextComponent getDisplayName() { return new TextComponentString("It"); }
        @Override public ItemStack getItemStackFromSlot(EntityEquipmentSlot slot) { return ItemStack.EMPTY; }
        @Override public Iterable<ItemStack> getArmorInventoryList() { return Collections.emptyList(); }

        @Override
        public boolean attackEntityFrom(DamageSource source, float amount) {
            if (hurtResistantTime > 10) {
                blocked++;
                return false;
            }
            hits++;
            isDead = --health <= 0;
            taken = amount;
            this.source = source;
            hurtResistantTime = 20;
            return true;
        }

    }

    /** Pays, unlike the creative ones, and holds something. */
    static class Survivor extends Attacker {

        ItemStack held;
        List<ItemStack> worn;

        @Override public Iterable<ItemStack> getArmorInventoryList() { return worn == null ? Collections.emptyList() : worn; }
        @Override public boolean isCreative() { return false; }
        @Override public boolean isSpectator() { return false; }
        @Override public ItemStack getHeldItemMainhand() { return held; }
        @Override public ItemStack getItemStackFromSlot(EntityEquipmentSlot slot) { return slot == EntityEquipmentSlot.MAINHAND ? held : ItemStack.EMPTY; }

    }

    static class Zombie extends EntityZombie {

        Zombie() { super(null); }

    }

    static class Cow extends EntityCow {

        Cow() { super(null); }

    }

    static class Stand extends EntityArmorStand {

        Stand() { super(null); }

    }

    /** Answers as it likes. */
    static class Undying extends EntityArmorStand {

        boolean alive;

        Undying() { super(null); }

        @Override public boolean isEntityAlive() { return alive; }

    }

    static class Villager extends EntityVillager {

        Villager() { super(null); }

    }

    static class Wolf extends EntityWolf {

        UUID owner;

        Wolf() { super(null); }

        @Override public UUID getOwnerId() { return owner; }

    }

    static class PetRobit extends EntityRobit {

        UUID owner;

        PetRobit() { super(null); }

        @Override public UUID getOwnerUUID() { return owner; }

    }

    /** Not to be hit itself, but at its parts. */
    static class Dragon extends EntityDragon {

        Entity[] parts;
        Set<Entity> hit;
        int hits;

        Dragon() { super(null); }

        @Override public Entity[] getParts() { return parts; }

        @Override
        public boolean attackEntityFromPart(MultiPartEntityPart part, DamageSource source, float damage) {
            hit.add(part);
            if (hurtResistantTime <= 10) hits++;
            hurtResistantTime = 20;
            return true;
        }

    }

    static class Fireball extends EntityLargeFireball {

        int hits;

        Fireball() { super(null); }

        @Override public boolean attackEntityFrom(DamageSource source, float amount) { return ++hits > 0; }

    }

    static class Snowball extends EntitySnowball {

        int hits;

        Snowball() { super(null); }

        @Override public boolean attackEntityFrom(DamageSource source, float amount) { return ++hits > 0; }

    }

    /** Finds the shots, and the living there are. */
    static class Sky extends TestWorld {

        List<Entity> shots, living = new ArrayList<>(), spawned;
        GameRules rules;

        @Override public GameRules getGameRules() { return rules; }
        @Override protected boolean isChunkLoaded(int x, int z, boolean allowEmpty) { return false; }

        @Override
        public boolean spawnEntity(Entity entity) {
            super.spawnEntity(entity);
            return spawned.add(entity);
        }

        @Override public void playSound(EntityPlayer player, double x, double y, double z, SoundEvent sound, SoundCategory category, float volume, float pitch) { }

        @SuppressWarnings("unchecked")
        @Override public <T extends Entity> List<T> getEntitiesWithinAABB(Class<? extends T> type, AxisAlignedBB box, Predicate<? super T> filter) { return living == null ? new ArrayList<>() : (List<T>) new ArrayList<>(living); }

        @Override
        public List<Entity> getEntitiesInAABBexcluding(Entity excluded, AxisAlignedBB box, Predicate<? super Entity> filter) {
            return shots.stream().filter(filter::apply).collect(Collectors.toList());
        }

    }

    public static void main(String[] args) throws Exception {
        setUp();
        MekanismTweaks.network = network = (Network) unsafe.allocateInstance(Network.class);
        seen = (SeenWorld) unsafe.allocateInstance(SeenWorld.class);
        chunks = (Watched) unsafe.allocateInstance(Watched.class);
        MekanismTweaks.maxKillAura = 20;
        MekanismTweaks.energyUsageKillAura = 1000;
        MekanismTweaks.energyUsagePower = 100000;
        checkTargets(true, false, true, false);
        checkTargets(false, true, false, true);
        checkTargets(true, true, true, true);
        checkKinds();
        checkParts();
        checkShots();
        checkEnergy();
        check(5, 100, 1, 0);
        check(6, 100, 1, 0);
        check(8, 100, 1, 0);
        check(9, 100, 2, 0);
        check(20, 100, 13, 0);
        check(20, 4, 4, 0);
        check("Delays from the 5th unit on: " + Arrays.stream(TickAttack.values()).skip(5).limit(6).map(TickAttack::getTick).collect(Collectors.toList()),
                Arrays.stream(TickAttack.values()).skip(5).limit(6).map(TickAttack::getTick).collect(Collectors.toList()).equals(Arrays.asList(20, 10, 5, 0, -1, -2)));
        System.exit(fails == 0 ? 0 : 1);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void checkTargets(boolean hostile, boolean friendly, boolean zombie, boolean cow) throws Exception {
        Module<ModuleAutomaticAttackUnit> module = new Module(MekaSuitMoreModules.AUTOMATIC_ATTACK_UNIT, new ItemStack(new ItemMekaSuitHelmet()));
        module.setInstalledCount(1);
        module.init();
        ticking(module);
        for (ModuleConfigItem<?> item : module.getConfigItems()) {
            if (item.getName().equals("attack_hostile")) ((ModuleBooleanData) item.getData()).set(hostile);
            if (item.getName().equals("attack_neutral")) ((ModuleBooleanData) item.getData()).set(friendly);
        }
        Method valid = ModuleAutomaticAttackUnit.class.getDeclaredMethod("isValidTarget", EntityPlayer.class, EntityLivingBase.class);
        valid.setAccessible(true);
        Object player = unsafe.allocateInstance(Attacker.class);
        check("With hostile " + hostile + " and friendly " + friendly + ", a zombie is " + zombie + " and a cow " + cow,
                valid.invoke(module.getCustomInstance(), player, living(Zombie.class)).equals(zombie)
                        && valid.invoke(module.getCustomInstance(), player, living(Cow.class)).equals(cow));
    }

    /** Which of the settings alone attacks each. */
    private static void checkKinds() throws Exception {
        Attacker player = attacker(1);
        UUID other = new UUID(0, 2);
        checkKind(player, "a zombie", living(Zombie.class), "attack_hostile");
        checkKind(player, "a cow", living(Cow.class), "attack_neutral");
        checkKind(player, "a villager", living(Villager.class), "attack_neutral");
        checkKind(player, "an armor stand", living(Stand.class), "attack_other");
        checkKind(player, "a dummy that is said to be dead", living(Undying.class), "attack_other");
        Undying broken = living(Undying.class);
        giveHealth(broken, 0);
        broken.alive = true;
        checkKind(player, "a broken crystal that is said to be alive", broken);
        checkKind(player, "oneself", player);
        for (UUID owner : new UUID[]{null, player.getUniqueID(), other}) {
            Wolf wolf = living(Wolf.class);
            PetRobit robit = living(PetRobit.class);
            wolf.owner = robit.owner = owner;
            String whose = owner == null ? "no one's " : owner == other ? "another player's " : "one's own ";
            String[] pet = owner == null ? null : owner == other ? new String[]{"attack_player"} : new String[0];
            checkKind(player, whose + "wolf", wolf, pet == null ? new String[]{"attack_neutral"} : pet);
            checkKind(player, whose + "Robit", robit, pet == null ? new String[]{"attack_other"} : pet);
        }
    }

    private static void checkKind(Attacker player, String name, Object target, String... expected) throws Exception {
        List<String> attacked = new ArrayList<>();
        for (String kind : new String[]{"attack_player", "attack_hostile", "attack_neutral", "attack_other"})
            if ((boolean) method("isValidTarget").invoke(module(1, kind).getCustomInstance(), player, target)) attacked.add(kind);
        check(name + " is attacked by " + attacked, attacked.equals(Arrays.asList(expected)));
    }

    private static void checkParts() throws Exception {
        Dragon dragon = living(Dragon.class);
        dragon.parts = new Entity[3];
        dragon.hit = new HashSet<>();
        for (int i = 0; i < 3; i++) {
            dragon.parts[i] = new MultiPartEntityPart(dragon, "part" + i, 1, 1);
            dragon.parts[i].setEntityBoundingBox(new AxisAlignedBB(i, 0, 0, i + 1, 1, 1).offset(i == 2 ? 1000 : 0, 0, 0));
        }
        Attacker player = attacker(1);
        player.setEntityBoundingBox(new AxisAlignedBB(0, 0, 0, 1.5, 2, 1));
        for (int units : new int[]{5, 8, 11}) {
            dragon.hit.clear();
            dragon.hits = dragon.hurtResistantTime = 0;
            method("attackEntityFrom").invoke(module(units, "attack_hostile").getCustomInstance(), player, dragon);
            int hits = units == 11 ? 8 : 2; // 4 attacks or 1 on each of the 2.
            check("The dragon is hit at its " + dragon.hit.size() + " parts in range of 3, " + dragon.hits + " times with " + units + " units",
                    dragon.hit.equals(new HashSet<>(Arrays.asList(dragon.parts[0], dragon.parts[1]))) && dragon.hits == hits);
        }
    }

    private static void checkShots() throws Exception {
        Attacker player = attacker(1);
        Sky sky = (Sky) unsafe.allocateInstance(Sky.class);
        player.world = sky;
        player.setEntityBoundingBox(new AxisAlignedBB(0, 0, 0, 1, 2, 1));
        set(World.class, "playerEntities", sky, Arrays.asList(player, attacker(3)));
        Object[][] shooters = {{"a zombie", living(Zombie.class), 1}, {"no one", null, 1}, {"oneself", player, 0}, {"another player", attacker(2), 0}};
        for (Object[] shooter : shooters) {
            Fireball fireball = (Fireball) unsafe.allocateInstance(Fireball.class);
            fireball.shootingEntity = (EntityLivingBase) shooter[1];
            Snowball snowball = (Snowball) unsafe.allocateInstance(Snowball.class);
            sky.shots = Arrays.asList(fireball, snowball);
            Module<ModuleAutomaticAttackUnit> module = module(8, "attack_hostile");
            network.sent = 0;
            module.getCustomInstance().tickServer(module, player);
            check("Its lightning goes to the player and one who sees them", network.sent == ((int) shooter[2] > 0 ? 2 : 0));
            check("A fireball of " + shooter[0] + " is hit " + fireball.hits + " times with the hostile only, and a snowball, not to be aimed at, " + snowball.hits, fireball.hits == (int) shooter[2] && snowball.hits == 0);
        }
    }

    /** Its item falls at the first attack and the frame itself at the next, both at the player, for the energy of any target. In Creative nothing falls, as by hand. */
    private static void checkItemFrame(Survivor player, Sky sky, boolean creative) throws Exception {
        set(World.class, "rand", sky, new Random(1));
        set(World.class, "eventListeners", sky, new ArrayList<>());
        set(World.class, "provider", sky, new WorldProviderSurface());
        sky.rules = new GameRules();
        sky.spawned = new ArrayList<>();
        sky.living = new ArrayList<>();
        player.held = new ItemStack(Items.DIAMOND_SWORD);
        player.capabilities.isCreativeMode = creative;
        EntityItemFrame frame = new EntityItemFrame(sky);
        set(EntityHanging.class, "facingDirection", frame, EnumFacing.NORTH);
        frame.setDisplayedItem(new ItemStack(Items.DIAMOND));
        frame.posX = 5;
        sky.shots = Collections.singletonList(frame);
        Module<ModuleAutomaticAttackUnit> module = module(8, "attack_nonliving");
        IEnergyContainer helmet = module.getEnergyContainer();
        helmet.setEnergy(helmet.getMaxEnergy());
        for (int i = 0; i < 2; i++) module.getCustomInstance().tickServer(module, player);
        List<Item> left = sky.spawned.stream().map(item -> ((EntityItem) item).getItem().getItem()).collect(Collectors.toList());
        if (creative) {
            player.capabilities.isCreativeMode = false;
            check("In Creative an item frame breaks and leaves " + left, frame.isDead && left.isEmpty());
            sky.shots = new ArrayList<>();
            return;
        }
        check("An item frame leaves its item and itself at the player", frame.isDead && left.equals(Arrays.asList(Items.DIAMOND, Items.ITEM_FRAME)) && sky.spawned.stream().allMatch(item -> item.posX == player.posX && item.posZ == player.posZ));
        double paid = helmet.getMaxEnergy() - helmet.getEnergy();
        check("It takes " + paid + " J of the helmet", Math.abs(paid - 2 * 1000 * 2 * 2 * 5 * 5) < 1e-3);
        sky.shots = new ArrayList<>();
    }

    /** The helmet's by the square of the distance for each target hit, and the tool's own of one hit, whatever the delay adds. The tool wears no more than with no attack. */
    private static void checkEnergy() throws Exception {
        Survivor player = ready((Survivor) unsafe.allocateInstance(Survivor.class));
        player.id = new UUID(0, 1);
        player.capabilities = new PlayerCapabilities();
        player.onGround = true;
        Sky sky = (Sky) player.world;
        sky.shots = new ArrayList<>();
        set(World.class, "playerEntities", sky, new ArrayList<>());
        checkItemFrame(player, sky, false);
        checkItemFrame(player, sky, true);
        for (Object[] c : new Object[][]{{8, 1, 3, true, true}, {11, 1, 3, true, true}, {11, 3, 5, true, true}, {8, 1, 3, false, true}, {11, 2, 2, true, false}, {1, 1, 3, true, true}, {5, 1, 3, true, true}, {7, 1, 3, true, true}}) {
            int units = (int) c[0], targets = (int) c[1], distance = (int) c[2];
            boolean vulnerable = (boolean) c[3], powered = (boolean) c[4];
            ItemMekaTool tool = new ItemMekaTool();
            player.held = new ItemStack(powered ? tool : Items.DIAMOND_SWORD);
            if (powered) tool.addModule(player.held, MekanismModules.ATTACK_AMPLIFICATION_UNIT);
            else player.held.addEnchantment(Enchantments.SHARPNESS, 5);
            Module<ModuleAutomaticAttackUnit> module = module(units, "attack_other");
            IEnergyContainer helmet = module.getEnergyContainer(), container = StorageUtils.getEnergyContainer(player.held, 0);
            helmet.setEnergy(helmet.getMaxEnergy());
            if (powered) container.setEnergy(container.getMaxEnergy());
            sky.living = new ArrayList<>();
            for (int i = 0; i < targets; i++) {
                Target target = living(Target.class);
                target.health = 100;
                target.hurtResistantTime = vulnerable ? 0 : 20;
                target.posX = distance;
                sky.living.add(target);
            }
            ((AttackCooldown) player).nin$ticksSinceLastSwing(3);
            module.getCustomInstance().tickServer(module, player);
            int hits = sky.living.stream().mapToInt(target -> ((Target) target).hits).sum();
            int delay = TickAttack.values()[units].getTick(), attacks = Math.max(1, 1 - delay);
            double paid = helmet.getMaxEnergy() - helmet.getEnergy(), perTick = 2D * attacks / Math.max(1, delay), each = 1000 * perTick * perTick * distance * distance * attacks, expected = targets * each; // For the attack damage of 2.
            double toolPaid = powered ? container.getMaxEnergy() - container.getEnergy() : 0, one = powered ? MekaToolEnergy.hit(player.held, EnumCreatureAttribute.UNDEFINED, 1E9).energy : 0;
            check(hits + " hits on " + targets + (vulnerable ? "" : " invulnerable") + " at " + distance + " blocks with " + units + " units take " + paid + " J of the helmet and " + toolPaid + " J of the " + player.held.getItem().getClass().getSimpleName(),
                    hits == targets * Math.max(1, units - 7) && Math.abs(paid - expected) < 1e-3 && (!powered || Math.abs(toolPaid - targets * one) < 1e-3) && player.held.getItemDamage() == 0 && ((AttackCooldown) player).nin$ticksSinceLastSwing() == 3);
            if (hits > 0) {
                DamageSource source = ((Target) sky.living.get(0)).source;
                String message = ((TextComponentTranslation) source.getDeathMessage((Target) sky.living.get(0))).getKey();
                check("It is the player's damage, and tells of a death by " + message, source.getDamageType().equals("player") && source.getTrueSource() == player && message.equals("death.attack.mekanism.smartattackdamage"));
            }
            if (!powered) check("The sword's Sharpness counts in full (" + ((Target) sky.living.get(0)).taken + ")", ((Target) sky.living.get(0)).taken == 2 + 3);
            if (!vulnerable) continue;
            check("None is swept besides", sky.living.stream().allMatch(target -> ((Target) target).blocked == 0));
            helmet.setEnergy(each - 1);
            for (Entity target : sky.living) target.hurtResistantTime = 0;
            module.getCustomInstance().tickServer(module, player);
            check("It leaves them without the energy", sky.living.stream().mapToInt(target -> ((Target) target).hits).sum() == hits && helmet.getEnergy() == each - 1);
        }
        player.held = new ItemStack(Items.DIAMOND_SWORD);

        // The Power Enhancement Units pay for one hit of several too.
        ItemStack pants = with(new ItemMekaSuitPants(), MekaSuitMoreModules.POWER_ENHANCEMENT_UNIT, 64);
        player.worn = Collections.singletonList(pants);
        Target struck = living(Target.class);
        struck.health = 100;
        struck.posX = 3;
        sky.living = new ArrayList<>(Collections.singletonList(struck));
        IEnergyContainer power = StorageUtils.getEnergyContainer(pants, 0);
        double full = power.getEnergy();
        Module<ModuleAutomaticAttackUnit> attack = module(10, "attack_other");
        attack.getEnergyContainer().setEnergy(attack.getEnergyContainer().getMaxEnergy());
        attack.getCustomInstance().tickServer(attack, player);
        check("64 Power Enhancement Units take " + (full - power.getEnergy()) + " J for the " + struck.hits + " hits", struck.hits == 3 && full - power.getEnergy() == 6400000);
        player.worn = null;
        player.tires = true;
        Target target = living(Target.class);
        target.health = 100;
        player.onGround = false;
        player.attackTargetEntityWithCurrentItem(target);
        check("The player's own hit tells of the player", !(target.source instanceof ToolAttack.Source));
        check("The player's own hit wears the sword (" + player.held.getItemDamage() + ")", player.held.getItemDamage() == 1);
    }

    /** Its attacks are asked for apart from its tick here, which tells whose energy they take. */
    private static void ticking(Module<ModuleAutomaticAttackUnit> module) {
        try {
            set(ModuleAutomaticAttackUnit.class, "nin$module", module.getCustomInstance(), module);
        } catch (Exception e) {
            throw new AssertionError(e);
        }
    }

    private static Attacker attacker(int id) throws Exception {
        Attacker attacker = (Attacker) unsafe.allocateInstance(Attacker.class);
        attacker.id = new UUID(0, id);
        return ready(attacker);
    }

    /** Able to attack. */
    private static <T extends Attacker> T ready(T attacker) throws Exception {
        giveHealth(attacker, 20);
        attacker.setEntityBoundingBox(new AxisAlignedBB(0, 0, 0, 1, 2, 1));
        attacker.world = (World) unsafe.allocateInstance(Sky.class);
        PlayerInteractionManager manager = new PlayerInteractionManager(attacker.world);
        set(PlayerInteractionManager.class, "gameType", manager, GameType.SURVIVAL);
        set(EntityPlayerMP.class, "interactionManager", attacker, manager);
        return attacker;
    }

    /** With health, which the game does not let one override. */
    @SuppressWarnings("unchecked")
    private static <T extends EntityLivingBase> T living(Class<T> type) throws Exception {
        T living = (T) unsafe.allocateInstance(type);
        giveHealth(living, 20);
        if (living instanceof EntityLiving) set(EntityLiving.class, "targetTasks", living, new EntityAITasks(null));
        living.setEntityBoundingBox(new AxisAlignedBB(0, 0, 0, 1, 2, 1));
        return living;
    }

    @SuppressWarnings("unchecked")
    private static void giveHealth(EntityLivingBase living, float amount) throws Exception {
        Field health = EntityLivingBase.class.getDeclaredField("HEALTH");
        health.setAccessible(true);
        EntityDataManager data = new EntityDataManager(living);
        data.register((DataParameter<Float>) health.get(null), amount);
        set(Entity.class, "dataManager", living, data);
    }

    private static Method method(String name) throws Exception {
        for (Method method : ModuleAutomaticAttackUnit.class.getDeclaredMethods()) if (method.getName().equals(name)) {
            method.setAccessible(true);
            return method;
        }
        throw new NoSuchMethodException(name);
    }

    /** With the setting alone, at the highest range and delay. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    private static Module<ModuleAutomaticAttackUnit> module(int units, String kind) {
        Module<ModuleAutomaticAttackUnit> module = new Module(MekaSuitMoreModules.AUTOMATIC_ATTACK_UNIT, new ItemStack(new ItemMekaSuitHelmet()));
        module.setInstalledCount(units);
        module.init();
        ticking(module);
        for (ModuleConfigItem<?> item : module.getConfigItems()) {
            if (item.getName().startsWith("attack_")) ((ModuleBooleanData) item.getData()).set(item.getName().equals(kind));
            if (item.getName().equals("tick")) ((ModuleEnumData) item.getData()).set(TickAttack.values()[units]);
        }
        return module;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void check(int units, int health, int hits, int blocked) throws Exception {
        Module<ModuleAutomaticAttackUnit> module = new Module(MekaSuitMoreModules.AUTOMATIC_ATTACK_UNIT, new ItemStack(new ItemMekaSuitHelmet()));
        module.setInstalledCount(units);
        module.init();
        ticking(module);
        module.getConfigItems().stream().filter(item -> item.getName().equals("tick")).forEach(item -> ((ModuleEnumData) item.getData()).set(TickAttack.values()[units]));
        Method attack = ModuleAutomaticAttackUnit.class.getDeclaredMethod("attackEntityFrom", EntityPlayer.class, EntityLivingBase.class);
        attack.setAccessible(true);
        Target target = living(Target.class);
        target.health = health;
        attack.invoke(module.getCustomInstance(), attacker(1), target);
        check(units + " units, a delay of " + TickAttack.values()[units].getTick() + ", hit " + target.hits + " times a target of " + health + " hits", target.hits == hits && target.blocked == blocked);

        target.health = health;
        target.isDead = false;
        target.hits = target.blocked = 0;
        target.hurtResistantTime = 20;
        attack.invoke(module.getCustomInstance(), attacker(1), target);
        check(units + " units hit it " + target.hits + " times when it is invulnerable", target.hits == hits && target.blocked == 0);
    }

}
