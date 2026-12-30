package dev.felnull.mekanismtweaks.render.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.felnull.mekanismtweaks.render.GlintEffect;
import net.minecraft.client.renderer.GlStateManager;
import org.spongepowered.asm.mixin.Mixin;

/** Display lists compiled from an atlas icon flow over it in the glint (GlintEffect.callList). */
@Mixin(GlStateManager.class)
public class GlintAtlasList {

    @WrapMethod(method = "glNewList")
    private static void startList(int list, int mode, Operation<Void> original) {
        original.call(list, mode);
        GlintEffect.startList(list);
    }

    @WrapMethod(method = "glEndList")
    private static void endList(Operation<Void> original) {
        original.call();
        GlintEffect.endList();
    }

    @WrapMethod(method = "callList")
    private static void callIcons(int list, Operation<Void> original) {
        if (!GlintEffect.callList(list, () -> original.call(list))) original.call(list);
    }

}
