package dev.felnull.mekanismtweaks.render.mixin;

import dev.felnull.mekanismtweaks.render.GlintEffect;
import net.minecraft.client.model.ModelBox;
import net.minecraft.client.model.TexturedQuad;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The faces of a part's box, whose texture coordinates tell what of its texture a model uses (GlintEffect.OwnTexture). */
@Mixin(ModelBox.class)
public interface GlintModelBox {

    @Accessor("quadList")
    TexturedQuad[] nin$quadList();

}
