package dev.felnull.mekanismtweaks.render.mixin;

import dev.felnull.mekanismtweaks.render.GlintEffect;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureMap;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.Map;

/** The icons of an atlas, to tell which one a face reads (GlintEffect.drawIcons). */
@Mixin(TextureMap.class)
public interface GlintAtlasIcons {

    @Accessor("mapUploadedSprites")
    Map<String, TextureAtlasSprite> nin$icons();

}
