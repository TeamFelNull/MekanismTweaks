package dev.felnull.mekanismtweaks.render.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.felnull.mekanismtweaks.render.GlintEffect;
import net.minecraft.client.renderer.Tessellator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

import java.util.Arrays;

@Mixin(Tessellator.class)
public class GlintAtlas {

    @Shadow private int[] rawBuffer;
    @Shadow private int rawBufferIndex;
    @Shadow private int vertexCount;
    @Shadow private int drawMode;
    @Shadow private boolean isDrawing;
    @Shadow private boolean hasTexture;

    @Shadow
    private void reset() {
    }

    /** While the glint is drawn with an atlas, draws go by icon, which would otherwise flow the icons around them; draws into a display list tell the icon it reads. */
    @WrapMethod(method = "draw")
    private int drawIcons(Operation<Integer> original) {
        if (hasTexture && GlintEffect.recordsIcons(drawMode)) GlintEffect.recordIcons(rawBuffer, vertexCount, 8, 3, drawMode);
        if (!hasTexture || !GlintEffect.drawsIcons(drawMode)) return original.call();

        int[] data = Arrays.copyOf(rawBuffer, rawBufferIndex), drawn = {0};
        isDrawing = false;
        reset();
        GlintEffect.drawIcons(data, data.length / 8, 8, 3, drawMode, (from, count) -> { // Each vertex is 8 ints, the texture coordinates from the 4th.
            System.arraycopy(data, from * 8, rawBuffer, 0, count * 8);
            vertexCount = count;
            rawBufferIndex = count * 8;
            isDrawing = true;
            drawn[0] += original.call();
        });
        return drawn[0];
    }

}
