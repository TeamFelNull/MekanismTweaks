package dev.felnull.mekanismtweaks.module.mixin.mekasuit;

import dev.felnull.mekanismtweaks.RequiresMod;
import net.minecraft.client.gui.FontRenderer;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.Mixin;

@RequiresMod("moremekasuitmodules")
@Mixin(FontRenderer.class)
public interface LetterAdvance {

    @Accessor float getPosX();

}
