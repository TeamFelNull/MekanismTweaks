package dev.felnull.mekanismtweaks;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.launchwrapper.Launch;
import net.minecraftforge.fml.common.Loader;
import org.objectweb.asm.AnnotationVisitor;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.Opcodes;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Collections;
import java.util.Enumeration;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * The mods present before FML loads them: the ids in each jar's mcmod.info, or else its @Mod annotations, over the jars in the mods directories and on the classpath.
 */
public final class ModPresence {

    private static final List<String> MOD_ANNOTATIONS = Arrays.asList("Lnet/minecraftforge/fml/common/Mod;", "Lcpw/mods/fml/common/Mod;");
    private static Set<String> mods;
    private static String mekanism; // "Mekanism 9.1.1", the name and version in its mcmod.info, for Variant.

    private ModPresence() {
    }

    public static synchronized boolean exists(String modid) {
        if (mods == null) mods = scan();
        return mods.contains(modid.toLowerCase(Locale.ROOT)); // As 1.7.10 names them Mekanism, MekanismGenerators, CoFHCore.
    }

    public static synchronized String mekanism() {
        if (mods == null) mods = scan();
        return mekanism;
    }

    private static Set<String> scan() {
        Set<File> jars = new LinkedHashSet<>();
        File modsDir = new File(Launch.minecraftHome, "mods");
        addJars(jars, modsDir);
        addJars(jars, new File(modsDir, Loader.MC_VERSION));
        for (URL url : Launch.classLoader.getURLs()) {
            try {
                File file = new File(url.toURI());
                if (isJar(file)) jars.add(file);
            } catch (URISyntaxException | IllegalArgumentException e) {
                // Not a local file.
            }
        }
        Set<String> found = new HashSet<>();
        for (File jar : jars) found.addAll(modIds(jar));
        return found;
    }

    private static void addJars(Set<File> jars, File dir) {
        File[] files = dir.listFiles();
        if (files != null) for (File file : files) if (isJar(file)) jars.add(file);
    }

    private static boolean isJar(File file) {
        String name = file.getName();
        return file.isFile() && (name.endsWith(".jar") || name.endsWith(".zip"));
    }

    private static Set<String> modIds(File jar) {
        Set<String> ids = new HashSet<>();
        try (ZipFile zip = new ZipFile(jar)) {
            ZipEntry info = zip.getEntry("mcmod.info");
            if (info != null) try (InputStream in = zip.getInputStream(info)) {
                addInfoIds(ids, new JsonParser().parse(new InputStreamReader(in, StandardCharsets.UTF_8)));
            } catch (RuntimeException e) {
                // A malformed mcmod.info, as FML also tolerates.
            }
            if (ids.isEmpty()) for (Enumeration<? extends ZipEntry> entries = zip.entries(); entries.hasMoreElements(); ) {
                ZipEntry entry = entries.nextElement();
                if (entry.getName().endsWith(".class")) try (InputStream in = zip.getInputStream(entry)) {
                    addAnnotationIds(ids, new ClassReader(in));
                } catch (RuntimeException e) {
                    // Not a class ASM can read.
                }
            }
        } catch (IOException e) {
            return Collections.emptySet();
        }
        return ids;
    }

    /** Both forms of mcmod.info: the list of mods, and the object with modListVersion and modList. */
    private static void addInfoIds(Set<String> ids, JsonElement info) {
        if (info.isJsonObject() && info.getAsJsonObject().has("modList")) info = info.getAsJsonObject().get("modList");
        if (info.isJsonArray()) for (JsonElement element : info.getAsJsonArray()) {
            if (!element.isJsonObject() || !element.getAsJsonObject().has("modid")) continue;
            JsonObject mod = element.getAsJsonObject();
            String id = mod.get("modid").getAsString().toLowerCase(Locale.ROOT);
            ids.add(id);
            if (id.equals("mekanism") && mod.has("name") && mod.has("version")) mekanism = mod.get("name").getAsString() + " " + mod.get("version").getAsString();
        }
    }

    private static void addAnnotationIds(Set<String> ids, ClassReader reader) {
        reader.accept(new ClassVisitor(Opcodes.ASM5) {
            @Override
            public AnnotationVisitor visitAnnotation(String desc, boolean visible) {
                if (!MOD_ANNOTATIONS.contains(desc)) return null;
                return new AnnotationVisitor(Opcodes.ASM5) {
                    @Override
                    public void visit(String name, Object value) {
                        if (name.equals("modid")) ids.add(((String) value).toLowerCase(Locale.ROOT));
                    }
                };
            }
        }, ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
    }

}
