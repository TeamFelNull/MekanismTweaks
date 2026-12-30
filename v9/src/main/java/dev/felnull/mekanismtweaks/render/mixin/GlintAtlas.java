package dev.felnull.mekanismtweaks.render.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.felnull.mekanismtweaks.render.GlintEffect;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.VertexFormat;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

import java.util.Arrays;

@Mixin(Tessellator.class)
public class GlintAtlas {

    @Shadow @Final private BufferBuilder buffer;

    /** While the glint is drawn with an atlas, draws go by icon, which would otherwise flow the icons around them; draws into a display list tell the icon it reads. */
    @WrapMethod(method = "draw")
    private void drawIcons(Operation<Void> original) {
        VertexFormat format = buffer.getVertexFormat();
        int mode = buffer.getDrawMode();
        boolean records = format.hasUvOffset(0) && GlintEffect.recordsIcons(mode), splits = format.hasUvOffset(0) && GlintEffect.drawsIcons(mode);
        if (!records && !splits) {
            original.call();
            return;
        }

        int size = format.getIntegerSize(), uv = format.getUvOffsetById(0) / 4;
        int[] data = new int[buffer.getVertexCount() * size];
        buffer.getByteBuffer().asIntBuffer().get(data); // Written in place from the start, before it is finished.
        if (records) {
            GlintEffect.recordIcons(data, data.length / size, size, uv, mode);
            original.call();
            return;
        }
        buffer.finishDrawing();
        buffer.reset();
        GlintEffect.drawIcons(data, data.length / size, size, uv, mode, (from, count) -> {
            buffer.begin(mode, format);
            buffer.addVertexData(Arrays.copyOfRange(data, from * size, (from + count) * size));
            original.call();
        });
    }

}
