import dev.felnull.mekanismtweaks.render.FlameBatch;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import org.lwjgl.opengl.GL11;
import org.lwjgl.util.vector.Matrix4f;
import org.lwjgl.util.vector.Vector3f;
import org.lwjgl.util.vector.Vector4f;

import java.lang.reflect.Method;
import java.nio.ByteBuffer;
import java.util.Random;

/** The flames drawn together have the corners and normals RenderFlame's matrices give each. */
public class FlameBatchCheck {

    private static int fails;

    public static void main(String[] args) throws Exception {
        Method write = FlameBatch.class.getDeclaredMethod("write", int[].class, int.class, float.class, float.class, float.class, float.class, float.class, float.class, float.class);
        write.setAccessible(true);
        Random random = new Random(1);
        int flames = 200;
        float[][] values = new float[flames][];
        int[] written = new int[flames * 16 * 7];
        for (int flame = 0; flame < flames; flame++) {
            values[flame] = new float[]{random.nextFloat() * 100 - 50, random.nextFloat() * 100 - 50, random.nextFloat() * 100 - 50, random.nextFloat() * 720 - 360, random.nextFloat() * 180 - 90, 0.05625F * (0.8F + 4 * random.nextFloat()), random.nextFloat()};
            write.invoke(null, written, flame * 16 * 7, values[flame][0], values[flame][1], values[flame][2], values[flame][3], values[flame][4], values[flame][5], values[flame][6]);
        }
        BufferBuilder buffer = new BufferBuilder(flames * 16 * 7);
        buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_COLOR_NORMAL);
        buffer.addVertexData(written);
        buffer.finishDrawing();

        ByteBuffer vertices = buffer.getByteBuffer();
        double farthest = 0, mostNormal = 0, mostTexture = 0, mostAlpha = 0;
        float[][] corners = {{-8, -2, 0, 0}, {8, -2, 0.5F, 0}, {8, 2, 0.5F, 5 / 32F}, {-8, 2, 0, 5 / 32F}};
        for (int flame = 0; flame < flames; flame++) {
            float[] value = values[flame];
            Matrix4f matrix = new Matrix4f(), turn = new Matrix4f();
            matrix.translate(new Vector3f(value[0], value[1], value[2]));
            for (Matrix4f each : new Matrix4f[]{matrix, turn}) {
                rotate(each, value[3], 0, 1, 0);
                rotate(each, value[4], 0, 0, 1);
                rotate(each, 45, 1, 0, 0);
            }
            matrix.scale(new Vector3f(value[5], value[5], value[5]));
            matrix.translate(new Vector3f(-4, 0, 0));
            for (int side = 0; side < 4; side++) {
                rotate(matrix, 90, 1, 0, 0);
                rotate(turn, 90, 1, 0, 0);
                Vector4f normal = Matrix4f.transform(turn, new Vector4f(0, 0, value[5], 0), null);
                for (int corner = 0; corner < 4; corner++) {
                    int at = ((flame * 4 + side) * 4 + corner) * 28;
                    Vector4f place = Matrix4f.transform(matrix, new Vector4f(corners[corner][0], corners[corner][1], 0, 1), null);
                    farthest = Math.max(farthest, Math.abs(place.x - vertices.getFloat(at)) + Math.abs(place.y - vertices.getFloat(at + 4)) + Math.abs(place.z - vertices.getFloat(at + 8)));
                    mostTexture = Math.max(mostTexture, Math.abs(corners[corner][2] - vertices.getFloat(at + 12)) + Math.abs(corners[corner][3] - vertices.getFloat(at + 16)));
                    mostAlpha = Math.max(mostAlpha, Math.abs(value[6] - (vertices.get(at + 23) & 255) / 255F));
                    mostNormal = Math.max(mostNormal, Math.max(Math.abs(normal.x - vertices.get(at + 24) / 127F), Math.max(Math.abs(normal.y - vertices.get(at + 25) / 127F), Math.abs(normal.z - vertices.get(at + 26) / 127F))));
                }
            }
        }
        check("Corners are where the matrices put them (" + farthest + ")", farthest < 0.002);
        check("Normals too (" + mostNormal + ")", mostNormal < 0.01);
        check("The texture's part and the alpha are the same (" + mostTexture + ", " + mostAlpha + ")", mostTexture == 0 && mostAlpha < 0.005);
        System.exit(fails == 0 ? 0 : 1);
    }

    private static void rotate(Matrix4f matrix, float degrees, float x, float y, float z) {
        matrix.rotate((float) Math.toRadians(degrees), new Vector3f(x, y, z));
    }

    private static void check(String name, boolean ok) {
        System.out.println((ok ? "ok   " : "FAIL ") + name);
        if (!ok) fails++;
    }

}
