package mixinverify;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Handle;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.IincInsnNode;
import org.objectweb.asm.tree.IntInsnNode;
import org.objectweb.asm.tree.InvokeDynamicInsnNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.LineNumberNode;
import org.objectweb.asm.tree.LocalVariableNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.MultiANewArrayInsnNode;
import org.objectweb.asm.tree.TypeInsnNode;
import org.objectweb.asm.tree.VarInsnNode;
import org.objectweb.asm.tree.analysis.Analyzer;
import org.objectweb.asm.tree.analysis.AnalyzerException;
import org.objectweb.asm.tree.analysis.BasicValue;
import org.objectweb.asm.tree.analysis.SimpleVerifier;
import org.spongepowered.asm.launch.MixinBootstrap;
import org.spongepowered.asm.launch.platform.container.ContainerHandleVirtual;
import org.spongepowered.asm.launch.platform.container.IContainerHandle;
import org.spongepowered.asm.mixin.MixinEnvironment;
import org.spongepowered.asm.mixin.Mixins;
import org.spongepowered.asm.mixin.transformer.IMixinTransformer;
import org.spongepowered.asm.mixin.transformer.IMixinTransformerFactory;
import org.spongepowered.asm.service.IClassBytecodeProvider;
import org.spongepowered.asm.service.IClassProvider;
import org.spongepowered.asm.service.IClassTracker;
import org.spongepowered.asm.service.IMixinAuditTrail;
import org.spongepowered.asm.service.IMixinInternal;
import org.spongepowered.asm.service.IMixinServiceBootstrap;
import org.spongepowered.asm.service.ITransformer;
import org.spongepowered.asm.service.ITransformerProvider;
import org.spongepowered.asm.service.MixinServiceAbstract;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.io.Writer;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * Applies a version's Mixins with that version's own Mixin library, without starting the game, and reports where each handler
 * went in. Run by mixinverify.py: java mixinverify.MixinVerify <classes dir> <report.json> <config.json>... (a config a category).
 * <p>
 * The classes come from this JVM's classpath (the version's runtime classpath, which holds the deobfuscated targets), so the
 * names are the development ones and the refmap is not used. The config plugin is left out, so every mixin is applied.
 * Each class Mixin wrote is then checked as the JVM's verifier would (types on the stack and in locals), which Mixin itself
 * does not do. Each call is also given as the target's own code (before Mixin) of the line it went in and of the lines just
 * before and after it, so the statement a handler went in can be compared between versions (mixinsites.py).
 */
public final class MixinVerify {

    static final String BRIDGE = "$mixinextras$bridge$";
    static final String CALL_BRIDGE = "mixinextras$bridge$"; // A method MixinExtras puts at a call it wraps, which calls the handler.
    static final Map<String, byte[]> configs = new HashMap<>(); // mixinverify<n>.json -> the config, as this verifier gives it
    static IMixinTransformer transformer;

    public static void main(String[] args) throws Exception {
        if (args[0].equals("--run")) {
            run(args[1], args);
            return;
        }

        Path classes = Paths.get(args[0]), report = Paths.get(args[1]);
        List<String> packages = setUp(args);

        Map<String, Set<String>> targets = new TreeMap<>(); // target class -> mixins
        Map<String, List<String[]>> handlers = new TreeMap<>(); // mixin -> [handler name, injector annotation, its @At values]
        for (String mixinPackage : packages) {
            Path folder = classes.resolve(mixinPackage.replace('.', '/'));
            if (!Files.isDirectory(folder)) continue; // A category with no Mixins in this version.
            Files.walk(folder).filter(p -> p.toString().endsWith(".class")).sorted().forEach(p -> {
                ClassNode node = read(readBytes(p));
                AnnotationNode mixin = annotation(node.invisibleAnnotations, "Lorg/spongepowered/asm/mixin/Mixin;");
                if (mixin == null) return;
                String name = node.name.replace('/', '.');
                for (String target : mixinTargets(mixin)) targets.computeIfAbsent(target, k -> new LinkedHashSet<>()).add(name);
                List<String[]> list = new ArrayList<>();
                for (MethodNode method : node.methods) {
                    AnnotationNode injector = injector(method);
                    if (injector != null) list.add(new String[]{method.name, Type.getType(injector.desc).getClassName(), points(injector)});
                }
                handlers.put(name, list);
            });
        }

        Map<String, Map<String, List<String>>> injected = new TreeMap<>(); // mixin#handler -> target method -> lines
        Map<String, Map<String, List<String>>> sites = new TreeMap<>(); // mixin#handler -> target method -> the code around each call, as JSON
        Map<String, String> errors = new TreeMap<>(), missing = new TreeMap<>();
        Map<String, List<String>> invalid = new TreeMap<>(), unverified = new TreeMap<>(); // target class -> methods
        for (Map.Entry<String, Set<String>> entry : targets.entrySet()) {
            String target = entry.getKey();
            byte[] bytes = resource(target.replace('.', '/') + ".class");
            if (bytes == null) {
                missing.put(target, String.join(", ", entry.getValue()));
                continue;
            }
            try {
                ClassNode node = read(transformer.transformClassBytes(target, target, bytes));
                verify(node, countCalls(node, read(bytes), injected, sites), invalid, unverified);
            } catch (Throwable t) {
                errors.put(target, describe(t));
            }
        }

        try (Writer w = Files.newBufferedWriter(report, StandardCharsets.UTF_8)) {
            w.write(json(handlers, injected, sites, errors, missing, invalid, unverified));
        }
        System.exit(errors.isEmpty() && invalid.isEmpty() ? 0 : 1);
    }

    /**
     * Runs a test's main (devtest.py) with the Mixins applied as in the game: java mixinverify.MixinVerify --run <test class> <config.json>...
     * The game, the mods and the tests are loaded by a class loader that gives every class to Mixin's transformer.
     */
    static void run(String test, String[] args) throws Exception {
        setUp(args);
        List<URL> urls = new ArrayList<>();
        for (String entry : System.getProperty("java.class.path").split(File.pathSeparator)) {
            if (!new File(entry, "mixinverify/MixinVerify.class").exists()) urls.add(new File(entry).toURI().toURL());
        }
        ClassLoader loader = new MixinClassLoader(urls.toArray(new URL[0]));
        Thread.currentThread().setContextClassLoader(loader);
        Class.forName(test, true, loader).getMethod("main", String[].class).invoke(null, (Object) new String[0]);
    }

    /** Loads the game, the mods and the tests through Mixin's transformer, as the game's class loader does; the JDK, Mixin and MixinExtras are the system's, shared with the transformer. */
    static final class MixinClassLoader extends java.net.URLClassLoader {

        MixinClassLoader(URL[] urls) {
            super(urls, null);
        }

        @Override
        protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
            synchronized (getClassLoadingLock(name)) {
                Class<?> loaded = findLoadedClass(name);
                if (loaded == null) loaded = name.matches("(java|javax|sun|jdk|org\\.spongepowered|com\\.llamalad7|org\\.objectweb|mixinverify)\\..*") ? ClassLoader.getSystemClassLoader().loadClass(name) : findClass(name);
                if (resolve) resolveClass(loaded);
                return loaded;
            }
        }

        @Override
        protected Class<?> findClass(String name) throws ClassNotFoundException {
            byte[] bytes = resource(name.replace('.', '/') + ".class");
            bytes = bytes == null ? transformer.generateClass(MixinEnvironment.getCurrentEnvironment(), name) : transformer.transformClassBytes(name, name, bytes);
            if (bytes == null) { // An optional mod's API that is not there (IC2): an empty interface, as code using it does not run without the mod.
                ClassWriter writer = new ClassWriter(0);
                writer.visit(Opcodes.V1_8, Opcodes.ACC_PUBLIC | Opcodes.ACC_INTERFACE | Opcodes.ACC_ABSTRACT, name.replace('.', '/'), null, "java/lang/Object", null);
                writer.visitEnd();
                bytes = writer.toByteArray();
            }
            if (name.startsWith("net.minecraftforge.event.")) bytes = cancelable(bytes);
            if (name.startsWith("mekanism.")) bytes = fluidIds(bytes);
            return defineClass(name, bytes, 0, bytes.length);
        }

        /** As Forge 1.7.10's transformer does for mods from before a fluid stack's ID became private. */
        private static byte[] fluidIds(byte[] bytes) {
            ClassNode node = read(bytes);
            boolean found = false;
            for (MethodNode method : node.methods) for (AbstractInsnNode insn : method.instructions.toArray()) {
                if (insn.getOpcode() != Opcodes.GETFIELD || !((FieldInsnNode) insn).owner.equals("net/minecraftforge/fluids/FluidStack") || !((FieldInsnNode) insn).name.equals("fluidID")) continue;
                method.instructions.set(insn, new MethodInsnNode(Opcodes.INVOKEVIRTUAL, "net/minecraftforge/fluids/FluidStack", "getFluidID", "()I", false));
                found = true;
            }
            if (!found) return bytes;
            ClassWriter writer = new ClassWriter(0);
            node.accept(writer);
            return writer.toByteArray();
        }

        /** As Forge's transformer does for the events so annotated. */
        private static byte[] cancelable(byte[] bytes) {
            ClassNode event = read(bytes);
            if (event.visibleAnnotations == null || event.visibleAnnotations.stream().noneMatch(annotation -> annotation.desc.endsWith("/eventhandler/Cancelable;"))) return bytes;
            MethodVisitor method = event.visitMethod(Opcodes.ACC_PUBLIC, "isCancelable", "()Z", null, null);
            method.visitCode();
            method.visitInsn(Opcodes.ICONST_1);
            method.visitInsn(Opcodes.IRETURN);
            method.visitMaxs(1, 1);
            method.visitEnd();
            ClassWriter writer = new ClassWriter(0);
            event.accept(writer);
            return writer.toByteArray();
        }

    }

    /** Starts Mixin with the configs (args from the third, a category each) as the launch does, and returns their Mixin packages. */
    static List<String> setUp(String[] args) throws Exception {
        List<String> packages = new ArrayList<>();
        for (int i = 2; i < args.length; i++) {
            String json = new String(Files.readAllBytes(Paths.get(args[i])), StandardCharsets.UTF_8);
            packages.add(new com.google.gson.JsonParser().parse(json).getAsJsonObject().get("package").getAsString());
            configs.put("mixinverify" + i + ".json", stripConfig(json).getBytes(StandardCharsets.UTF_8));
        }

        // Mixin's global properties are LaunchWrapper's blackboard, which also wants its class loader there.
        Class<?> launch = Class.forName("net.minecraft.launchwrapper.Launch");
        launch.getField("blackboard").set(null, new HashMap<String, Object>());
        List<URL> urls = new ArrayList<>();
        for (String entry : System.getProperty("java.class.path").split(File.pathSeparator)) urls.add(new File(entry).toURI().toURL());
        launch.getField("classLoader").set(null, Class.forName("net.minecraft.launchwrapper.LaunchClassLoader")
                .getConstructor(URL[].class).newInstance((Object) urls.toArray(new URL[0])));
        System.setProperty("mixin.service", Service.class.getName());
        System.setProperty("mixin.bootstrapService", Bootstrap.class.getName());
        System.setProperty("mixin.env.disableRefMap", "true");

        MixinBootstrap.init();
        try {
            Class.forName("com.llamalad7.mixinextras.MixinExtrasBootstrap").getMethod("init").invoke(null);
        } catch (ClassNotFoundException e) {
            // A version without MixinExtras.
        }
        for (String config : configs.keySet()) Mixins.addConfiguration(config);
        MixinEnvironment.getCurrentEnvironment().setSide(MixinEnvironment.Side.CLIENT);
        Method gotoPhase = MixinEnvironment.class.getDeclaredMethod("gotoPhase", MixinEnvironment.Phase.class); // As the launch does.
        gotoPhase.setAccessible(true);
        gotoPhase.invoke(null, MixinEnvironment.Phase.INIT);
        gotoPhase.invoke(null, MixinEnvironment.Phase.DEFAULT);
        return packages;
    }

    /** Without the plugin (every mixin is applied) and the refmap, with the side lists in the common one, and with every mixin and handler required, which the game only logs. */
    static String stripConfig(String json) {
        com.google.gson.JsonObject object = new com.google.gson.JsonParser().parse(json).getAsJsonObject();
        object.remove("plugin");
        object.remove("refmap");
        object.addProperty("required", true);
        com.google.gson.JsonObject injectors = new com.google.gson.JsonObject();
        injectors.addProperty("defaultRequire", 1);
        object.add("injectors", injectors);
        com.google.gson.JsonArray all = object.has("mixins") ? object.getAsJsonArray("mixins") : new com.google.gson.JsonArray();
        for (String side : new String[]{"client", "server"}) {
            if (object.has(side)) for (com.google.gson.JsonElement mixin : object.getAsJsonArray(side)) all.add(mixin);
            object.remove(side);
        }
        object.add("mixins", all);
        return object.toString();
    }

    /**
     * Counts, for each handler a target class calls, the calls in each of its methods (the line before each, and the code around it in the class before
     * Mixin), and returns the methods the mixins wrote.
     */
    static List<MethodNode> countCalls(ClassNode node, ClassNode original, Map<String, Map<String, List<String>>> injected, Map<String, Map<String, List<String>>> sites) {
        List<MethodNode> written = new ArrayList<>();
        Map<String, String> merged = new HashMap<>(); // merged handler name and descriptor -> mixin#handler
        Map<String, String> mergedByName = new HashMap<>();
        for (MethodNode method : node.methods) {
            AnnotationNode info = annotation(method.visibleAnnotations, "Lorg/spongepowered/asm/mixin/transformer/meta/MixinMerged;");
            if (info == null) continue;
            written.add(method);
            String mixin = (String) value(info, "mixin");
            String name = method.name.substring(method.name.lastIndexOf('$') + 1);
            merged.put(method.name + method.desc, mixin + "#" + name);
            mergedByName.put(method.name, mixin + "#" + name);
        }
        for (MethodNode method : node.methods) {
            if (merged.containsKey(method.name + method.desc)) continue;
            if (method.name.contains(BRIDGE) && !method.name.startsWith(CALL_BRIDGE)) { // A handler's bridge; a call's bridge to a wrapped handler's bridge is read.
                written.add(method);
                continue;
            }
            int line = -1;
            Map<Integer, Integer> seen = new HashMap<>(); // line -> its line number entries so far (a loop's condition has two)
            boolean calls = false;
            for (AbstractInsnNode insn : method.instructions.toArray()) {
                if (insn instanceof LineNumberNode) seen.merge(line = ((LineNumberNode) insn).line, 1, Integer::sum);
                if (!(insn instanceof MethodInsnNode)) continue;
                MethodInsnNode call = (MethodInsnNode) insn;
                if (!call.owner.equals(node.name)) continue;
                int bridge = call.name.indexOf(BRIDGE); // MixinExtras calls a handler with sugar (@Local) through a bridge.
                String handler = bridge > 0 ? mergedByName.get(call.name.substring(0, bridge)) : merged.get(call.name + call.desc);
                if (handler == null) continue;
                calls = true;
                Object[] at = {method, line, seen.getOrDefault(line, 1)};
                for (Object[] up; ((MethodNode) at[0]).name.startsWith(CALL_BRIDGE) && (up = caller(node, (MethodNode) at[0])) != null; ) at = up;
                MethodNode where = (MethodNode) at[0];
                String key = node.name.replace('/', '.') + "." + where.name + where.desc;
                injected.computeIfAbsent(handler, k -> new TreeMap<>()).computeIfAbsent(key, k -> new ArrayList<>()).add(String.valueOf(at[1]));
                sites.computeIfAbsent(handler, k -> new TreeMap<>()).computeIfAbsent(key, k -> new ArrayList<>()).add(site(node, original, where, (int) at[1], (int) at[2]));
            }
            if (calls) written.add(method);
        }
        return written;
    }

    /**
     * The code of a line (its nth start in the method, -1 before the first) and of the lines just before and after it, in the class before Mixin, as JSON.
     * A method MixinExtras made is taken as the one it came from: the body @WrapMethod moved (name$mixinextras$wrapped$n, with the arguments and an
     * Object[]), or else the place that calls it (a bridge).
     */
    static String site(ClassNode node, ClassNode original, MethodNode method, int line, int nth) {
        MethodNode source = null;
        int wrapped = method.name.indexOf("$mixinextras$wrapped$");
        for (MethodNode m : original.methods) {
            if (m.name.equals(method.name) && m.desc.equals(method.desc)) source = m;
            if (wrapped > 0 && m.name.equals(method.name.substring(0, wrapped)) && method.desc.startsWith(m.desc.substring(0, m.desc.indexOf(')')))
                    && method.desc.endsWith(m.desc.substring(m.desc.indexOf(')')))) source = m;
        }
        if (source == null) {
            Object[] caller = caller(node, method);
            return caller == null ? "null" : site(node, original, (MethodNode) caller[0], (int) caller[1], (int) caller[2]);
        }
        List<Integer> lines = new ArrayList<>();
        List<List<AbstractInsnNode>> code = new ArrayList<>();
        lines.add(-1);
        code.add(new ArrayList<>());
        for (AbstractInsnNode insn : source.instructions.toArray()) {
            if (insn instanceof LineNumberNode) {
                lines.add(((LineNumberNode) insn).line);
                code.add(new ArrayList<>());
            } else if (insn.getOpcode() >= 0) code.get(code.size() - 1).add(insn);
        }

        int at = -1;
        for (int i = 0, n = 0; i < lines.size() && at < 0; i++) if (lines.get(i) == line && ++n == nth) at = i;
        if (at < 0) return "null";
        int before = at - 1, after = at + 1;
        while (before >= 0 && code.get(before).isEmpty()) before--;
        while (after < code.size() && code.get(after).isEmpty()) after++;

        StringBuilder s = new StringBuilder("{");
        String[] keys = {"before", "at", "after"};
        int[] indices = {before, at, after};
        for (int k = 0; k < 3; k++) {
            int i = indices[k];
            s.append(k > 0 ? ", " : "").append(quote(keys[k])).append(": ");
            if (i < 0 || i >= code.size()) {
                s.append("null");
                continue;
            }
            List<String> rendered = new ArrayList<>();
            for (AbstractInsnNode insn : code.get(i)) rendered.add(render(source, insn));
            s.append("{\"line\": ").append(lines.get(i)).append(", \"code\": ").append(quote(String.join(", ", rendered))).append("}");
        }
        return s.append("}").toString();
    }

    /** The first method that calls [method] or takes a handle of it (as a lambda), with the line and that line's nth start there; null when none. */
    static Object[] caller(ClassNode node, MethodNode method) {
        for (MethodNode caller : node.methods) {
            if (caller == method) continue;
            int line = -1;
            Map<Integer, Integer> seen = new HashMap<>();
            for (AbstractInsnNode insn : caller.instructions.toArray()) {
                if (insn instanceof LineNumberNode) seen.merge(line = ((LineNumberNode) insn).line, 1, Integer::sum);
                List<Object> refs = new ArrayList<>();
                if (insn instanceof MethodInsnNode) refs.add(insn);
                if (insn instanceof InvokeDynamicInsnNode) refs.addAll(java.util.Arrays.asList(((InvokeDynamicInsnNode) insn).bsmArgs));
                for (Object ref : refs) {
                    if (ref instanceof MethodInsnNode && ((MethodInsnNode) ref).owner.equals(node.name) && ((MethodInsnNode) ref).name.equals(method.name) && ((MethodInsnNode) ref).desc.equals(method.desc)
                            || ref instanceof Handle && ((Handle) ref).getOwner().equals(node.name) && ((Handle) ref).getName().equals(method.name) && ((Handle) ref).getDesc().equals(method.desc))
                        return new Object[]{caller, line, seen.getOrDefault(line, 1)};
                }
            }
        }
        return null;
    }

    static final String[] OPCODES = new String[256];

    static {
        for (Field field : Opcodes.class.getFields()) {
            if (field.getType() != int.class || field.getName().matches("(ACC|T|H|F)_.*|V.*|ASM.*|SOURCE.*")) continue;
            try {
                int value = field.getInt(null);
                if (value >= 0 && value < OPCODES.length && OPCODES[value] == null) OPCODES[value] = field.getName().toLowerCase();
            } catch (IllegalAccessException e) {
                throw new IllegalStateException(e);
            }
        }
    }

    /** An instruction as javap shows it, with the simple name of an owner and the name of a local. */
    static String render(MethodNode method, AbstractInsnNode insn) {
        String op = OPCODES[insn.getOpcode()];
        if (insn instanceof FieldInsnNode) return op + " " + simple(((FieldInsnNode) insn).owner) + "." + ((FieldInsnNode) insn).name;
        if (insn instanceof MethodInsnNode) return op + " " + simple(((MethodInsnNode) insn).owner) + "." + ((MethodInsnNode) insn).name;
        if (insn instanceof InvokeDynamicInsnNode) return op + " " + ((InvokeDynamicInsnNode) insn).name;
        if (insn instanceof TypeInsnNode) return op + " " + simple(((TypeInsnNode) insn).desc);
        if (insn instanceof MultiANewArrayInsnNode) return op + " " + simple(((MultiANewArrayInsnNode) insn).desc);
        if (insn instanceof LdcInsnNode) return op + " " + ((LdcInsnNode) insn).cst;
        if (insn instanceof IntInsnNode) return op + " " + ((IntInsnNode) insn).operand;
        if (insn instanceof VarInsnNode) return op + " " + local(method, insn, ((VarInsnNode) insn).var);
        if (insn instanceof IincInsnNode) return op + " " + local(method, insn, ((IincInsnNode) insn).var) + " " + ((IincInsnNode) insn).incr;
        return op;
    }

    static String simple(String type) {
        return type.substring(type.lastIndexOf('/') + 1);
    }

    /** A local's name from the method's table: the one in scope, or else the next one there (a store comes just before its scope), or else its index. */
    static String local(MethodNode method, AbstractInsnNode insn, int var) {
        if (method.localVariables == null) return "#" + var;
        int at = method.instructions.indexOf(insn), nextStart = Integer.MAX_VALUE;
        String next = "#" + var;
        for (LocalVariableNode local : method.localVariables) {
            if (local.index != var) continue;
            int start = method.instructions.indexOf(local.start);
            if (start <= at && at < method.instructions.indexOf(local.end)) return local.name;
            if (start > at && start < nextStart) {
                nextStart = start;
                next = local.name;
            }
        }
        return next;
    }

    /** Checks the methods as the JVM's verifier would; a method whose check needs a class not on the classpath is unverified. */
    static void verify(ClassNode node, List<MethodNode> methods, Map<String, List<String>> invalid, Map<String, List<String>> unverified) {
        String name = node.name.replace('/', '.');
        List<Type> interfaces = new ArrayList<>();
        for (String type : node.interfaces) interfaces.add(Type.getObjectType(type));
        ClassLoader generated = new ClassLoader(ClassLoader.getSystemClassLoader()) {
            @Override
            protected Class<?> findClass(String className) throws ClassNotFoundException {
                byte[] bytes = transformer.generateClass(MixinEnvironment.getCurrentEnvironment(), className);
                if (bytes == null) throw new ClassNotFoundException(className);
                return defineClass(className, bytes, 0, bytes.length);
            }
        };
        for (MethodNode method : methods) {
            SimpleVerifier verifier = new SimpleVerifier(Type.getObjectType(node.name), node.superName == null ? null : Type.getObjectType(node.superName),
                    interfaces, (node.access & Opcodes.ACC_INTERFACE) != 0);
            verifier.setClassLoader(generated);
            try {
                new Analyzer<BasicValue>(verifier).analyze(node.name, method);
            } catch (AnalyzerException | LinkageError e) { // Loading a class to compare types can fail on a supertype from a mod not there (IC2).
                boolean missingClass = false;
                for (Throwable cause = e; cause != null; cause = cause.getCause()) // Older ASM keeps only the message of a ClassNotFoundException.
                    missingClass |= cause instanceof ClassNotFoundException || cause instanceof LinkageError || String.valueOf(cause.getMessage()).contains("ClassNotFoundException");
                (missingClass ? unverified : invalid).computeIfAbsent(name, k -> new ArrayList<>()).add(method.name + method.desc + ": " + e.getMessage());
            }
        }
    }

    static List<String> mixinTargets(AnnotationNode mixin) {
        List<String> targets = new ArrayList<>();
        Object value = value(mixin, "value"), names = value(mixin, "targets");
        if (value != null) for (Object type : (List<?>) value) targets.add(((Type) type).getClassName());
        if (names != null) for (Object name : (List<?>) names) targets.add(((String) name).replace('/', '.'));
        return targets;
    }

    static AnnotationNode injector(MethodNode method) {
        for (List<AnnotationNode> list : java.util.Arrays.asList(method.visibleAnnotations, method.invisibleAnnotations)) {
            if (list == null) continue;
            for (AnnotationNode a : list)
                if (a.desc.startsWith("Lorg/spongepowered/asm/mixin/injection/") || a.desc.startsWith("Lcom/llamalad7/mixinextras/injector/"))
                    if (value(a, "method") != null) return a;
        }
        return null;
    }

    /** The values of the injector's @At, as HEAD or INVOKE (none for @WrapMethod, which takes the whole body), as a JSON list. */
    static String points(AnnotationNode injector) {
        Object at = value(injector, "at");
        List<String> points = new ArrayList<>();
        for (Object a : at instanceof List ? (List<?>) at : at == null ? Collections.emptyList() : Collections.singletonList(at)) points.add(quote((String) value((AnnotationNode) a, "value")));
        return "[" + String.join(", ", points) + "]";
    }

    static AnnotationNode annotation(List<AnnotationNode> list, String desc) {
        if (list != null) for (AnnotationNode a : list) if (a.desc.equals(desc)) return a;
        return null;
    }

    static Object value(AnnotationNode a, String key) {
        if (a.values != null) for (int i = 0; i < a.values.size(); i += 2) if (a.values.get(i).equals(key)) return a.values.get(i + 1);
        return null;
    }

    static ClassNode read(byte[] bytes) {
        ClassNode node = new ClassNode();
        new ClassReader(bytes).accept(node, 0);
        return node;
    }

    static byte[] readBytes(Path path) {
        try {
            return Files.readAllBytes(path);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    static byte[] resource(String name) {
        if (configs.containsKey(name)) return configs.get(name);
        try (InputStream in = ClassLoader.getSystemResourceAsStream(name)) {
            if (in == null) return null;
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            for (int n; (n = in.read(buffer)) > 0; ) out.write(buffer, 0, n);
            return out.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    static String describe(Throwable t) {
        StringBuilder message = new StringBuilder();
        for (Throwable cause = t; cause != null; cause = cause.getCause()) {
            if (message.length() > 0) message.append(" <- ");
            message.append(cause.getClass().getSimpleName()).append(": ").append(cause.getMessage());
        }
        return message.toString();
    }

    static String json(Map<String, List<String[]>> handlers, Map<String, Map<String, List<String>>> injected, Map<String, Map<String, List<String>>> sites,
                       Map<String, String> errors, Map<String, String> missing, Map<String, List<String>> invalid, Map<String, List<String>> unverified) {
        StringBuilder s = new StringBuilder("{\n  \"handlers\": {");
        String comma = "";
        for (Map.Entry<String, List<String[]>> mixin : handlers.entrySet()) {
            for (String[] handler : mixin.getValue()) {
                String key = mixin.getKey() + "#" + handler[0];
                s.append(comma).append("\n    ").append(quote(key)).append(": {\"injector\": ").append(quote(handler[1])).append(", \"at\": ").append(handler[2]).append(", \"targets\": {");
                comma = ",";
                String inner = "";
                for (Map.Entry<String, List<String>> target : injected.getOrDefault(key, Collections.emptyMap()).entrySet()) {
                    s.append(inner).append(quote(target.getKey())).append(": [").append(String.join(", ", target.getValue())).append("]");
                    inner = ", ";
                }
                s.append("}, \"sites\": {");
                inner = "";
                for (Map.Entry<String, List<String>> target : sites.getOrDefault(key, Collections.emptyMap()).entrySet()) {
                    s.append(inner).append("\n      ").append(quote(target.getKey())).append(": [");
                    String item = "";
                    for (String site : target.getValue()) {
                        s.append(item).append("\n        ").append(site);
                        item = ",";
                    }
                    s.append("]");
                    inner = ",";
                }
                s.append("}}");
            }
        }
        s.append("\n  },\n  \"errors\": ").append(map(errors)).append(",\n  \"missingTargets\": ").append(map(missing))
                .append(",\n  \"invalid\": ").append(lists(invalid)).append(",\n  \"unverified\": ").append(lists(unverified)).append("\n}\n");
        return s.toString();
    }

    static String map(Map<String, String> map) {
        StringBuilder s = new StringBuilder("{");
        String comma = "";
        for (Map.Entry<String, String> e : map.entrySet()) {
            s.append(comma).append("\n    ").append(quote(e.getKey())).append(": ").append(quote(e.getValue()));
            comma = ",";
        }
        return s.append(map.isEmpty() ? "}" : "\n  }").toString();
    }

    static String lists(Map<String, List<String>> map) {
        StringBuilder s = new StringBuilder("{");
        String comma = "";
        for (Map.Entry<String, List<String>> e : map.entrySet()) {
            s.append(comma).append("\n    ").append(quote(e.getKey())).append(": [");
            String inner = "";
            for (String item : e.getValue()) {
                s.append(inner).append(quote(item));
                inner = ", ";
            }
            s.append("]");
            comma = ",";
        }
        return s.append(map.isEmpty() ? "}" : "\n  }").toString();
    }

    static String quote(String text) {
        StringBuilder s = new StringBuilder("\"");
        for (char c : text.toCharArray()) {
            if (c == '"' || c == '\\') s.append('\\').append(c);
            else if (c < 0x20) s.append(String.format("\\u%04x", (int) c));
            else s.append(c);
        }
        return s.append('"').toString();
    }

    public static final class Bootstrap implements IMixinServiceBootstrap {

        @Override
        public String getName() {
            return "MixinVerify";
        }

        @Override
        public String getServiceClassName() {
            return Service.class.getName();
        }

        @Override
        public void bootstrap() {
        }

    }

    public static final class Service extends MixinServiceAbstract implements IClassProvider, IClassBytecodeProvider, ITransformerProvider, IClassTracker {

        @Override
        public String getName() {
            return "MixinVerify";
        }

        @Override
        public boolean isValid() {
            return true;
        }

        @Override
        public void offer(IMixinInternal internal) {
            if (internal instanceof IMixinTransformerFactory) transformer = ((IMixinTransformerFactory) internal).createTransformer();
            super.offer(internal);
        }

        @Override
        public IClassProvider getClassProvider() {
            return this;
        }

        @Override
        public IClassBytecodeProvider getBytecodeProvider() {
            return this;
        }

        @Override
        public ITransformerProvider getTransformerProvider() {
            return this;
        }

        @Override
        public IClassTracker getClassTracker() {
            return this;
        }

        @Override
        public IMixinAuditTrail getAuditTrail() {
            return null;
        }

        // CleanMix (1.12.2) only:
        //IAdviceProvider public org.spongepowered.asm.service.IAdviceProvider getAdviceProvider() { return org.spongepowered.asm.service.IAdviceProvider.GENERIC; }
        //IFeatureValidator public org.spongepowered.asm.service.IFeatureValidator getFeatureValidator() { return org.spongepowered.asm.service.IFeatureValidator.ALLOW_ALL; }

        @Override
        public Collection<String> getPlatformAgents() {
            return Collections.emptyList();
        }

        @Override
        public IContainerHandle getPrimaryContainer() {
            return new ContainerHandleVirtual(getName());
        }

        @Override
        public InputStream getResourceAsStream(String name) {
            byte[] bytes = resource(name);
            return bytes == null ? null : new java.io.ByteArrayInputStream(bytes);
        }

        // IClassProvider

        @Override
        @Deprecated
        public URL[] getClassPath() {
            return new URL[0];
        }

        @Override
        public Class<?> findClass(String name) throws ClassNotFoundException {
            return Class.forName(name);
        }

        @Override
        public Class<?> findClass(String name, boolean initialize) throws ClassNotFoundException {
            return Class.forName(name, initialize, ClassLoader.getSystemClassLoader());
        }

        @Override
        public Class<?> findAgentClass(String name, boolean initialize) throws ClassNotFoundException {
            return Class.forName(name, initialize, ClassLoader.getSystemClassLoader());
        }

        // IClassBytecodeProvider

        @Override
        public ClassNode getClassNode(String name) throws ClassNotFoundException, IOException {
            return getClassNode(name, true);
        }

        @Override
        public ClassNode getClassNode(String name, boolean runTransformers) throws ClassNotFoundException, IOException {
            return getClassNode(name, runTransformers, 0);
        }

        public ClassNode getClassNode(String name, boolean runTransformers, int readerFlags) throws ClassNotFoundException, IOException {
            byte[] bytes = resource(name.replace('.', '/') + ".class");
            if (bytes == null) throw new ClassNotFoundException(name);
            ClassNode node = new ClassNode();
            new ClassReader(bytes).accept(node, readerFlags);
            return node;
        }

        // ITransformerProvider

        @Override
        public Collection<ITransformer> getTransformers() {
            return Collections.emptyList();
        }

        @Override
        public Collection<ITransformer> getDelegatedTransformers() {
            return Collections.emptyList();
        }

        @Override
        public void addTransformerExclusion(String name) {
        }

        // IClassTracker

        @Override
        public void registerInvalidClass(String className) {
        }

        @Override
        public boolean isClassLoaded(String className) {
            return false;
        }

        @Override
        public String getClassRestrictions(String className) {
            return "";
        }

    }

}
