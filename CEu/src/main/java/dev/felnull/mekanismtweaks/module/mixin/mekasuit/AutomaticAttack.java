package dev.felnull.mekanismtweaks.module.mixin.mekasuit;

import com.google.common.base.Predicate;
import com.brandon3055.draconicevolution.entity.EntityGuardianProjectile;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.RequiresMod;
import dev.felnull.mekanismtweaks.misc.Lightning;
import dev.felnull.mekanismtweaks.module.AttackSpoils;
import dev.felnull.mekanismtweaks.module.AttackTarget;
import dev.felnull.mekanismtweaks.module.MobTemper;
import dev.felnull.mekanismtweaks.module.ModuleEffect;
import dev.felnull.mekanismtweaks.module.ToolAttack;
import mekanism.api.gear.IModule;
import mekanism.api.gear.config.IModuleConfigItem;
import mekanism.api.gear.config.ModuleBooleanData;
import mekanism.api.gear.config.ModuleConfigData;
import mekanism.api.gear.config.ModuleConfigItemCreator;
import mekanism.api.text.ILangEntry;
import mekanism.common.content.gear.ModuleHelper;
import moremekasuitmodules.common.MekaSuitMoreModules;
import moremekasuitmodules.common.content.gear.mekanism.mekasuit.ModuleAutomaticAttackUnit;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAINearestAttackableTarget;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.entity.projectile.EntityShulkerBullet;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.util.DamageSource;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;
import net.minecraftforge.common.util.EnumHelper;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import javax.annotation.Nullable;
import java.util.Collections;
import java.util.List;

@RequiresMod("moremekasuitmodules")
@Mixin(value = ModuleAutomaticAttackUnit.class, remap = false)
class AutomaticAttack {

    @Shadow private IModuleConfigItem<Boolean> attackPlayer;
    @Shadow private IModuleConfigItem<Boolean> attackHostile;
    @Shadow private IModuleConfigItem<Boolean> attackFriendly;
    @Shadow private IModuleConfigItem<Boolean> attackOther;
    @Unique private IModuleConfigItem<Boolean> nin$attackNeutral, nin$attackNonliving;
    @Unique private IModule<ModuleAutomaticAttackUnit> nin$module;
    @Unique private Lightning nin$lightning;

    @Shadow private int getRange() { throw new AssertionError(); }
    @Shadow private int getTick() { throw new AssertionError(); }

    @Inject(method = "init", at = @At(value = "FIELD", target = "Lmoremekasuitmodules/common/content/gear/mekanism/mekasuit/ModuleAutomaticAttackUnit;attackHostile:Lmekanism/api/gear/config/IModuleConfigItem;", opcode = Opcodes.PUTFIELD, shift = At.Shift.AFTER))
    private void addNeutral(IModule<ModuleAutomaticAttackUnit> module, ModuleConfigItemCreator configItemCreator, CallbackInfo ci) {
        nin$attackNeutral = configItemCreator.createConfigItem("attack_neutral_mobs", () -> "mekanismtweaks.module.attack_neutral", new ModuleBooleanData(false)); // attack_neutral is the friendly ones'.
    }

    @Inject(method = "init", at = @At(value = "FIELD", target = "Lmoremekasuitmodules/common/content/gear/mekanism/mekasuit/ModuleAutomaticAttackUnit;attackOther:Lmekanism/api/gear/config/IModuleConfigItem;", opcode = Opcodes.PUTFIELD, shift = At.Shift.AFTER))
    private void addNonliving(IModule<ModuleAutomaticAttackUnit> module, ModuleConfigItemCreator configItemCreator, CallbackInfo ci) {
        nin$attackNonliving = configItemCreator.createConfigItem("attack_nonliving", () -> "mekanismtweaks.module.attack_nonliving", new ModuleBooleanData(false));
    }

    /** All alike, as MoreMekaSuitModules has "Attack the player" beside "Attacks hostile mobs". */
    @ModifyArg(method = "init", index = 1, at = @At(value = "INVOKE", target = "Lmekanism/api/gear/config/ModuleConfigItemCreator;createConfigItem(Ljava/lang/String;Lmekanism/api/text/ILangEntry;Lmekanism/api/gear/config/ModuleConfigData;)Lmekanism/api/gear/config/IModuleConfigItem;"))
    private ILangEntry nameAlike(String name, ILangEntry description, ModuleConfigData<?> data) {
        switch (name) {
            case "attack_player": return () -> "mekanismtweaks.module.attack_players";
            case "attack_hostile": return () -> "mekanismtweaks.module.attack_hostile";
            case "attack_neutral": return () -> "mekanismtweaks.module.attack_friendly";
            case "attack_other": return () -> "mekanismtweaks.module.attack_other";
            case "tick": return () -> "mekanismtweaks.module.attack_delay";
            default: return description;
        }
    }

    @WrapMethod(method = "tickServer")
    private void strikeAllTogether(IModule<ModuleAutomaticAttackUnit> module, EntityPlayer player, Operation<Void> original) {
        nin$module = module;
        nin$lightning = null;
        original.call(module, player);
        AttackSpoils.leave();
        if (nin$lightning != null) nin$lightning.send((EntityPlayerMP) player);
    }

    /** From the player, so that what is attacked shows through walls, as MoreMekaSuitModules only sparks on the target. */
    @Unique
    private void nin$strike(EntityPlayer player, Entity target) {
        if (nin$lightning == null) nin$lightning = new Lightning();
        nin$lightning.addFrom(player, target.getPositionVector().add(0, target.height / 2, 0), Lightning.ELECTRICITY);
    }

    @WrapOperation(method = "attackEntityFrom", at = @At(value = "INVOKE", target = "Lmoremekasuitmodules/common/content/gear/mekanism/MekaLightningEffectHelper;renderEntityImpact(Lnet/minecraft/entity/EntityLivingBase;I)V"))
    private void strikeFromPlayer(EntityLivingBase target, int seed, Operation<Void> original, @Local(argsOnly = true) EntityPlayer player) {
        nin$strike(player, target);
    }

    @ModifyExpressionValue(method = "tickServer", at = @At(value = "INVOKE", target = "Lmoremekasuitmodules/common/content/gear/mekanism/mekasuit/ModuleAutomaticAttackUnit;getTick()I"))
    private int attackEveryTick(int tick) {
        return Math.max(1, tick);
    }

    @WrapMethod(method = "isValidTarget")
    private boolean attackByKind(EntityPlayer player, EntityLivingBase target, Operation<Boolean> original) {
        return AttackTarget.isAlive(target) && nin$isChosen(AttackTarget.of(target, player));
    }

    /** What does not live, first, while Mekanism finds the living only. */
    @WrapOperation(method = "tickServer", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;getEntitiesWithinAABB(Ljava/lang/Class;Lnet/minecraft/util/math/AxisAlignedBB;Lcom/google/common/base/Predicate;)Ljava/util/List;", remap = true))
    private List<EntityLivingBase> attackNonliving(World world, Class<EntityLivingBase> clazz, AxisAlignedBB aabb, Predicate<EntityLivingBase> filter, Operation<List<EntityLivingBase>> original, @Local(argsOnly = true) EntityPlayer player) {
        for (Entity entity : world.getEntitiesInAABBexcluding(player, aabb, target -> !(target instanceof EntityLivingBase) && target.canBeCollidedWith() && nin$isChosen(AttackTarget.of(target, player)))) {
            if (nin$isInReach(player, entity) && nin$attack(player, entity, Collections.singletonList(entity))) nin$strike(player, entity);
        }
        return original.call(world, clazz, aabb, filter);
    }

    @Unique
    private boolean nin$isChosen(AttackTarget target) {
        switch (target) {
            case PLAYER: return attackPlayer.get();
            case HOSTILE: return attackHostile.get();
            case NEUTRAL: return nin$attackNeutral.get();
            case PROVOKED: return nin$attackNeutral.get() || attackHostile.get();
            case FRIENDLY: return attackFriendly.get();
            case OTHER: return attackOther.get();
            case NONLIVING: return nin$attackNonliving.get();
            default: return false;
        }
    }

    /** With the tool, on all the parts in range of those that have them, as the Ender Dragon. A delay below 0 adds attacks. */
    @WrapOperation(method = "attackEntityFrom", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/EntityLivingBase;attackEntityFrom(Lnet/minecraft/util/DamageSource;F)Z", remap = true))
    private boolean attackWithTool(EntityLivingBase target, DamageSource source, float amount, Operation<Boolean> original, @Local(argsOnly = true) EntityPlayer player) {
        return nin$attack(player, target, AttackTarget.hitboxes(target, player.getEntityBoundingBox().grow(getRange())));
    }

    /** The helmet pays for each attack on a target by the squares of the damage per tick and the distance. */
    @Unique
    private boolean nin$attack(EntityPlayer player, Entity target, List<Entity> hitboxes) {
        boolean hit = AttackSpoils.attack(player, target, () -> ToolAttack.attack(player, target, hitboxes, nin$attacks()));
        if (hit) nin$module.useEnergy(player, nin$energy(player, target));
        return hit;
    }

    @Unique
    private double nin$energy(EntityPlayer player, Entity target) {
        double damagePerTick = player.getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).getAttributeValue() * nin$attacks() / Math.max(1, getTick());
        return MekanismTweaks.energyUsageKillAura * damagePerTick * damagePerTick * player.getDistanceSq(target) * nin$attacks();
    }

    @Unique
    private int nin$attacks() {
        return 1 + Math.max(0, -getTick());
    }

    @Unique
    private boolean nin$isInReach(EntityPlayer player, Entity target) {
        return player.isCreative() || nin$module.canUseEnergy(player, nin$energy(player, target));
    }

    @WrapMethod(method = "attackEntityFrom")
    private void leaveOutOfReach(EntityPlayer player, EntityLivingBase target, Operation<Void> original) {
        if (nin$isInReach(player, target)) original.call(player, target);
    }

    /** Each target takes its own energy in place of the same for all in range. */
    @ModifyExpressionValue(method = "tickServer", at = @At(value = "INVOKE", target = "Lmekanism/common/config/options/DoubleOption;val()D"))
    private double leaveToTargets(double usage) {
        return 0;
    }

}

@RequiresMod("moremekasuitmodules")
@Mixin(value = ModuleAutomaticAttackUnit.TickAttack.class, remap = false)
class AutomaticAttackDelay {

    @Inject(method = "<clinit>", at = @At("TAIL"))
    private static void addDelays(CallbackInfo ci) {
        for (int stage = 6; stage <= MekanismTweaks.maxKillAura; stage++)
            EnumHelper.addEnum(ModuleAutomaticAttackUnit.TickAttack.class, "STAGE_" + stage, new Class<?>[]{int.class}, ModuleEffect.attackDelay(stage));
    }

    /** Mekanism gives 1000, though it never attacks. */
    @ModifyReturnValue(method = "getTextComponent", at = @At("RETURN"))
    private ITextComponent showOff(ITextComponent label) {
        return (Object) this == ModuleAutomaticAttackUnit.TickAttack.OFF ? new TextComponentTranslation("gui.off") : label;
    }

}

/**
 * Mobs set on the player from beyond the unit's range, as Zombie Pigmen, Pechs and Iron Golems are by an attack on others, are judged while still calm:
 * their anger comes after the target.
 */
@RequiresMod("moremekasuitmodules")
@Mixin(EntityLiving.class)
abstract class AutomaticAttackProvoked extends EntityLivingBase {

    @Shadow @Nullable public abstract EntityLivingBase getAttackTarget();

    AutomaticAttackProvoked() {
        super(null);
    }

    @Inject(method = "setAttackTarget", at = @At("HEAD"))
    private void judgeCalm(@Nullable EntityLivingBase entitylivingbaseIn, CallbackInfo ci) {
        if (world.isRemote || !(entitylivingbaseIn instanceof EntityPlayer) || getAttackTarget() == entitylivingbaseIn || MobTemper.found() != null) return;
        IModule<ModuleAutomaticAttackUnit> module = ModuleHelper.get().load(entitylivingbaseIn.getItemStackFromSlot(EntityEquipmentSlot.HEAD), MekaSuitMoreModules.AUTOMATIC_ATTACK_UNIT);
        if (module != null && module.isEnabled()) AttackTarget.of(this, (EntityPlayer) entitylivingbaseIn);
    }

}

@RequiresMod("moremekasuitmodules")
@Mixin(EntityLivingBase.class)
class AutomaticAttackVictim implements AttackSpoils.Victim {

    @Unique private EntityPlayer nin$killer;

    @Override
    public void nin$killedBy(EntityPlayer player) {
        nin$killer = player;
    }

    @WrapOperation(method = "onEntityUpdate", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/EntityLivingBase;onDeathUpdate()V"))
    private void bringExperience(EntityLivingBase victim, Operation<Void> original) {
        AttackSpoils.die(victim, nin$killer, () -> original.call(victim));
    }

}

@RequiresMod("moremekasuitmodules")
@Mixin(World.class)
class AutomaticAttackSpoils {

    @Inject(method = "spawnEntity", at = @At("HEAD"))
    private void bringToPlayer(Entity entity, CallbackInfoReturnable<Boolean> cir) {
        AttackSpoils.spawned(entity);
    }

    /** The experience of all whose death ended this tick. */
    @Inject(method = "updateEntities", at = @At("TAIL"))
    private void bringTogether(CallbackInfo ci) {
        if (!((World) (Object) this).isRemote) AttackSpoils.leave();
    }

}

@RequiresMod("moremekasuitmodules")
@Mixin(EntityShulkerBullet.class)
class AutomaticAttackShulkerBullet implements AttackTarget.Shot {

    @Shadow private EntityLivingBase owner;

    @Override
    public Entity nin$shooter() {
        return owner;
    }

}

@RequiresMod("draconicevolution")
@Mixin(value = EntityGuardianProjectile.class, remap = false)
class AutomaticAttackGuardianProjectile implements AttackTarget.Shot {

    @Shadow public Entity shooter;

    @Override
    public Entity nin$shooter() {
        return shooter;
    }

}

/** Finds the player whom MobTemper asks about, wherever they are, and leaves the rest to the AIs that attack only at times. */
@RequiresMod("moremekasuitmodules")
@Mixin(EntityAINearestAttackableTarget.class)
class MobTemperSearch implements MobTemper.PlayerSeeker {

    @Shadow @Final protected Class<?> targetClass;

    @Override
    public boolean nin$seeksPlayers() {
        return targetClass.isAssignableFrom(EntityPlayerMP.class);
    }

    @WrapMethod(method = "shouldExecute")
    private boolean findAsked(Operation<Boolean> original) {
        return MobTemper.found() != null || original.call();
    }

}

/** The same for those that search by themselves, as an Enderman for who looks at it. */
@RequiresMod("moremekasuitmodules")
@Mixin(World.class)
class MobTemperPlayers {

    @ModifyReturnValue(method = "getNearestAttackablePlayer(DDDDDLcom/google/common/base/Function;Lcom/google/common/base/Predicate;)Lnet/minecraft/entity/player/EntityPlayer;", at = @At("RETURN"))
    private EntityPlayer findAsked(EntityPlayer nearest) {
        return MobTemper.found() == null ? nearest : MobTemper.found();
    }

}

/** Whole numbers as such, not as 2.0. */
@RequiresMod("moremekasuitmodules")
@Mixin(value = {ModuleAutomaticAttackUnit.Range.class, ModuleAutomaticAttackUnit.TickAttack.class}, remap = false)
class AutomaticAttackLabels {

    @WrapOperation(method = "<init>*", at = @At(value = "INVOKE", target = "Ljava/lang/Float;toString(F)Ljava/lang/String;"))
    private String wholeNumber(float f, Operation<String> original) {
        return Integer.toString((int) f);
    }

}
