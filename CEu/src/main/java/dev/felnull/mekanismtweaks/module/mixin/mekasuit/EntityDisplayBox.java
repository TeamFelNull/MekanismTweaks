package dev.felnull.mekanismtweaks.module.mixin.mekasuit;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.module.EntityDisplay;
import dev.felnull.mekanismtweaks.module.EntityDisplayDrawing;
import dev.felnull.mekanismtweaks.RequiresMod;
import mekanism.api.gear.ICustomModule;
import mekanism.api.gear.IModule;
import moremekasuitmodules.client.EntityDisplayBoxRenderer;
import moremekasuitmodules.common.content.gear.mekanism.mekasuit.ModuleEntityDisplayBoxUnit;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.EntityTracker;
import net.minecraft.entity.EntityTrackerEntry;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.util.EnumHelper;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

@RequiresMod("moremekasuitmodules")
@Mixin(value = ModuleEntityDisplayBoxUnit.Range.class, remap = false)
class EntityDisplayBoxRange {

    @Inject(method = "<clinit>", at = @At("TAIL"))
    private static void addRanges(CallbackInfo ci) {
        for (int range = 128; range <= 512; range *= 2) EnumHelper.addEnum(ModuleEntityDisplayBoxUnit.Range.class, "RANGE_" + range, new Class<?>[]{int.class}, range);
    }

}

@RequiresMod("moremekasuitmodules")
@Mixin(value = ModuleEntityDisplayBoxUnit.class, remap = false)
abstract class EntityDisplayBoxEnergy implements ICustomModule<ModuleEntityDisplayBoxUnit> {

    @Shadow public abstract int getRange();

    @Override
    public void tickServer(IModule<ModuleEntityDisplayBoxUnit> module, EntityPlayer player) {
        if (EntityDisplay.range(player) > 0) module.useEnergy(player, EntityDisplay.usage(getRange()));
    }

}

@RequiresMod("moremekasuitmodules")
@Mixin(value = EntityDisplayBoxRenderer.class, remap = false)
class EntityDisplayBoxPowered {

    @ModifyExpressionValue(method = "renderWorldLast", at = @At(value = "INVOKE", target = "Lmoremekasuitmodules/common/content/gear/mekanism/mekasuit/ModuleEntityDisplayBoxUnit;getRange()I"))
    private int poweredRange(int range, @Local EntityPlayer player) {
        return EntityDisplay.range(player);
    }

}

/** Draws the boxes, health and labels all at once, faded where they overlap. */
@RequiresMod("moremekasuitmodules")
@Mixin(value = EntityDisplayBoxRenderer.class, remap = false)
class EntityDisplayBoxOverlap {

    @Unique private final EntityDisplayDrawing nin$drawing = new EntityDisplayDrawing();

    @Inject(method = "renderOverlay", at = @At(value = "INVOKE", target = "Lmoremekasuitmodules/client/EntityDisplayBoxRenderer;drawBox(Lmoremekasuitmodules/client/EntityDisplayBoxRenderer$DisplayBox;)V"))
    private void nextDisplay(CallbackInfo ci) {
        nin$drawing.next();
    }

    @WrapOperation(method = {"drawBox", "drawHealthBar"}, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/Gui;drawRect(IIIII)V", remap = true))
    private void keepRect(int left, int top, int right, int bottom, int color, Operation<Void> original) {
        nin$drawing.addRect(left, top, right, bottom, color, faded -> original.call(left, top, right, bottom, faded));
    }

    @WrapOperation(method = "drawStringClamped", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/FontRenderer;drawString(Ljava/lang/String;III)I", remap = true))
    private int keepText(FontRenderer font, String text, int x, int y, int color, Operation<Integer> original) {
        nin$drawing.addText(font, text, x, y, color, faded -> original.call(font, text, x, y, faded));
        return x;
    }

    @Inject(method = "renderOverlay", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GlStateManager;enableDepth()V", remap = true))
    private void drawOverlapping(CallbackInfo ci) {
        nin$drawing.draw();
    }

}

@RequiresMod("moremekasuitmodules")
@Mixin(EntityPlayerMP.class)
class EntityDisplayBoxViewer implements EntityDisplay {

    @Unique private int nin$displayRange;

    @Override
    public int nin$displayRange() {
        return nin$displayRange;
    }

    @Override
    public void nin$displayRange(int range) {
        nin$displayRange = range;
    }

}

@RequiresMod("moremekasuitmodules")
@Mixin(EntityTracker.class)
abstract class EntityDisplayBoxTracker {

    @Shadow @Final private WorldServer world;

    @Shadow public abstract void updateVisibility(EntityPlayerMP player);

    /** The game looks again only at those that move. */
    @Inject(method = "tick", at = @At("HEAD"))
    private void updateDisplayRange(CallbackInfo ci) {
        for (EntityPlayer player : world.playerEntities) {
            int range = EntityDisplay.range(player);
            if (range == ((EntityDisplay) player).nin$displayRange()) continue;
            ((EntityDisplay) player).nin$displayRange(range);
            updateVisibility((EntityPlayerMP) player);
        }
    }

}

@RequiresMod("moremekasuitmodules")
@Mixin(EntityTrackerEntry.class)
class EntityDisplayBoxTracking {

    @Shadow @Final private Entity trackedEntity;

    @ModifyExpressionValue(method = "isVisibleTo", at = @At(value = "FIELD", target = "Lnet/minecraft/entity/EntityTrackerEntry;range:I"))
    private int trackToDisplay(int range, @Local(argsOnly = true) EntityPlayerMP playerMP) {
        return trackedEntity instanceof EntityLivingBase ? Math.max(range, ((EntityDisplay) playerMP).nin$displayRange()) : range;
    }

}
