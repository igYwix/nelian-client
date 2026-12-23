package nelian.overlay;

import org.objectweb.asm.*;
import org.objectweb.asm.commons.*;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/**
 * Gives an obfuscated Minecraft jar the official names from Mojang's own mapping file (the
 * "client_mappings" download of the version json), in memory.
 */
public final class Remap extends Remapper {
    private final Map<String, String> classes = new HashMap<>();
    /** obfuscated class -> "name desc" (methods, obfuscated descriptor) or "name" (fields) -> official name */
    private final Map<String, Map<String, String>> members = new HashMap<>();
    private final Map<String, String[]> parents = new HashMap<>();
    private final Map<String, String> found = new HashMap<>();

    public static Map<String, byte[]> jar(Map<String, byte[]> jar, Path mappings) throws IOException {
        Remap r = new Remap(mappings);
        for (Map.Entry<String, byte[]> e : jar.entrySet())
            if (e.getKey().endsWith(".class")) {
                ClassReader c = new ClassReader(e.getValue());
                String[] up = Arrays.copyOf(c.getInterfaces(), c.getInterfaces().length + 1);
                up[up.length - 1] = c.getSuperName();
                r.parents.put(c.getClassName(), up);
            }
        Map<String, byte[]> out = new TreeMap<>();
        for (Map.Entry<String, byte[]> e : jar.entrySet()) {
            if (!e.getKey().endsWith(".class")) {
                out.put(e.getKey(), e.getValue());
                continue;
            }
            ClassReader c = new ClassReader(e.getValue());
            ClassWriter w = new ClassWriter(0);
            c.accept(r.new Classes(w), 0);
            out.put(r.map(c.getClassName()) + ".class", w.toByteArray());
        }
        return out;
    }

    private Remap(Path mappings) throws IOException {
        List<String> lines = Files.readAllLines(mappings, StandardCharsets.UTF_8);
        Map<String, String> toObf = new HashMap<>();
        for (String l : lines)
            if (!l.startsWith("#") && !l.startsWith(" ") && l.endsWith(":")) {
                int a = l.indexOf(" -> ");
                String official = l.substring(0, a).replace('.', '/'), obf = l.substring(a + 4, l.length() - 1).replace('.', '/');
                classes.put(obf, official);
                toObf.put(official, obf);
            }
        Map<String, String> current = null;
        for (String l : lines) {
            if (l.startsWith("#") || l.trim().startsWith("#")) continue;
            if (!l.startsWith(" ")) {
                current = new HashMap<>();
                members.put(l.substring(l.indexOf(" -> ") + 4, l.length() - 1).replace('.', '/'), current);
                continue;
            }
            l = l.trim();
            int a = l.indexOf(" -> ");
            String obf = l.substring(a + 4), left = l.substring(0, a);
            left = left.substring(left.lastIndexOf(':') + 1);
            int s = left.indexOf(' ');
            String type = left.substring(0, s), name = left.substring(s + 1);
            int p = name.indexOf('(');
            if (p < 0) {
                current.put(obf + " " + descriptor(type, toObf), name);
                continue;
            }
            StringBuilder d = new StringBuilder("(");
            String args = name.substring(p + 1, name.length() - 1);
            if (!args.isEmpty()) for (String x : args.split(",")) d.append(descriptor(x, toObf));
            current.put(obf + " " + d.append(')').append(descriptor(type, toObf)), name.substring(0, p));
        }
    }

    private static String descriptor(String type, Map<String, String> toObf) {
        StringBuilder b = new StringBuilder();
        while (type.endsWith("[]")) {
            b.append('[');
            type = type.substring(0, type.length() - 2);
        }
        switch (type) {
            case "void": return b.append('V').toString();
            case "boolean": return b.append('Z').toString();
            case "byte": return b.append('B').toString();
            case "char": return b.append('C').toString();
            case "short": return b.append('S').toString();
            case "int": return b.append('I').toString();
            case "long": return b.append('J').toString();
            case "float": return b.append('F').toString();
            case "double": return b.append('D').toString();
            default:
                type = type.replace('.', '/');
                return b.append('L').append(toObf.getOrDefault(type, type)).append(';').toString();
        }
    }

    @Override
    public String map(String name) {
        return classes.getOrDefault(name, name);
    }

    @Override
    public String mapMethodName(String owner, String name, String desc) {
        return name.startsWith("<") ? name : member(owner, name, desc);
    }

    @Override
    public String mapFieldName(String owner, String name, String desc) {
        return member(owner, name, desc);
    }

    @Override
    public String mapRecordComponentName(String owner, String name, String desc) {
        return member(owner, name, desc);
    }

    private String member(String owner, String name, String desc) {
        String key = owner + " " + name + " " + desc, r = found.get(key);
        if (r == null) {
            r = search(owner, name + " " + desc);
            found.put(key, r = r == null ? name : r);
        }
        return r;
    }

    private String search(String owner, String member) {
        Map<String, String> m = members.get(owner);
        String r = m == null ? null : m.get(member);
        String[] up = r == null ? parents.get(owner) : null;
        if (up != null) for (int i = up.length - 1; i >= 0 && r == null; i--) if (up[i] != null) r = search(up[i], member);
        return r;
    }

    private final class Classes extends ClassRemapper {
        Classes(ClassVisitor v) {
            super(Opcodes.ASM9, v, Remap.this);
        }

        @Override
        public void visitSource(String source, String debug) {
            // Mojang strips the file names; stack traces are easier to read with them
            String n = map(className);
            n = n.substring(n.lastIndexOf('/') + 1);
            int d = n.indexOf('$', 1);
            super.visitSource((d < 0 ? n : n.substring(0, d)) + ".java", null);
        }

        @Override
        protected MethodVisitor createMethodRemapper(MethodVisitor v) {
            return new MethodRemapper(Opcodes.ASM9, v, Remap.this) {
                @Override
                public void visitLocalVariable(String n, String d, String s, Label a, Label b, int i) {
                }

                @Override
                public void visitParameter(String name, int access) {
                }

                @Override
                public void visitInvokeDynamicInsn(String name, String desc, Handle bsm, Object... args) {
                    Object[] mapped = new Object[args.length];
                    for (int i = 0; i < args.length; i++) mapped[i] = mapValue(args[i]);
                    if (bsm.getOwner().equals("java/lang/invoke/LambdaMetafactory")) {
                        // the interface method a lambda implements
                        name = mapMethodName(Type.getReturnType(desc).getInternalName(), name, ((Type) args[0]).getDescriptor());
                    } else if (bsm.getOwner().equals("java/lang/runtime/ObjectMethods") && args.length > 1) {
                        // record toString(): component names as text, in the order of the getter handles
                        StringBuilder b = new StringBuilder();
                        for (int i = 2; i < mapped.length; i++) b.append(i > 2 ? ";" : "").append(((Handle) mapped[i]).getName());
                        mapped[1] = b.toString();
                    }
                    mv.visitInvokeDynamicInsn(name, mapDesc(desc), (Handle) mapValue(bsm), mapped);
                }
            };
        }
    }
}
