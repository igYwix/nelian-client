package nelian.overlay;

import org.objectweb.asm.tree.ClassNode;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/**
 * Builds the runnable client on the player's machine from their vanilla Minecraft jar:
 * <pre>java -cp Nelian-overlay.jar nelian.overlay.Main --base 1.8.9.jar --out Nelian.jar
 *      [--mappings client.txt] [--source 1.21.11=1.21.11.jar] [--objects .minecraft/assets/objects]</pre>
 * Mojang's files are only read. The result is the same bytes on every machine and must have the SHA-256
 * written in overlay.properties when the overlay was built; anything else is deleted and reported.
 * The launcher reads overlay.properties and objects.txt to know which of Mojang's files are needed.
 */
public final class Main {
    /** What the overlay needs and what it must produce. */
    public static final String INFO = "overlay.properties";
    /** Our own files, as they are. */
    public static final String FILES = "files/";
    /** Changes to Mojang's classes ({@link ClassPatch}) and pictures ({@link ImagePatch}). */
    public static final String PATCHES = "patches/", IMAGES = "images/", TEXTS = "texts/";
    /** "file TAB vanilla file": a Mojang file used under another name; "file TAB": a vanilla file left out. */
    public static final String COPIES = "copies.txt";
    /** "file TAB sha1 TAB size": files of Mojang's asset server. */
    public static final String OBJECTS = "objects.txt";

    private Main() {
    }

    public static void main(String[] a) {
        try {
            Map<String, String> o = new HashMap<>();
            Map<String, Path> sources = new HashMap<>();
            for (int i = 0; i + 1 < a.length; i += 2) {
                if (a[i].equals("--source")) sources.put(a[i + 1].split("=", 2)[0], Paths.get(a[i + 1].split("=", 2)[1]));
                else o.put(a[i], a[i + 1]);
            }
            Path self = Paths.get(Main.class.getProtectionDomain().getCodeSource().getLocation().toURI());
            long t = System.currentTimeMillis();
            run(o.containsKey("--overlay") ? Paths.get(o.get("--overlay")) : self, Paths.get(o.get("--base")), path(o, "--mappings"), sources, path(o, "--objects"), Paths.get(o.get("--out")));
            System.out.println("OK " + (System.currentTimeMillis() - t) + " ms");
        } catch (Throwable e) {
            System.err.println("ERROR " + e);
            e.printStackTrace();
            System.exit(1);
        }
    }

    private static Path path(Map<String, String> o, String name) {
        return o.containsKey(name) ? Paths.get(o.get(name)) : null;
    }

    static void run(Path overlay, Path base, Path mappings, Map<String, Path> sources, Path objects, Path out) throws IOException {
        Map<String, byte[]> own = Io.readJar(overlay);
        Properties info = new Properties();
        info.load(new ByteArrayInputStream(own.get(INFO)));
        check("SHA-1", base, info.getProperty("base.sha1"));
        String map = info.getProperty("mappings.sha1", "");
        if (!map.isEmpty()) check("SHA-1", mappings, map);
        Map<String, Map<String, byte[]>> extra = new HashMap<>();
        for (String v : info.getProperty("sources", "").split(" ")) {
            if (v.isEmpty()) continue;
            if (!sources.containsKey(v)) throw new IOException("Minecraft " + v + " is needed (--source)");
            check("SHA-1", sources.get(v), info.getProperty("source." + v + ".sha1"));
            extra.put(v, Io.readJar(sources.get(v)));
        }

        Path temp = out.resolveSibling(out.getFileName() + "." + Long.toHexString(System.nanoTime()) + ".tmp");
        try {
            Io.writeStored(temp, build(own, Io.readJar(base), map.isEmpty() ? null : mappings, extra, objects));
            check("SHA-256", temp, info.getProperty("output.sha256"));
            Files.move(temp, out, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    private static void check(String algorithm, Path file, String expected) throws IOException {
        if (file == null) throw new IOException("A file of Mojang's is missing on the command line");
        String got = Io.hash(algorithm, file);
        if (!got.equalsIgnoreCase(expected))
            throw new IOException(algorithm + " of " + file.getFileName() + " is " + got + ", expected " + expected);
    }

    private static String[] lines(Map<String, byte[]> overlay, String name) {
        byte[] b = overlay.get(name);
        return b == null || b.length == 0 ? new String[0] : new String(b, StandardCharsets.UTF_8).split("\n");
    }

    /** A vanilla file by "path" (base jar) or "version:path" (another version's jar). */
    private static byte[] vanilla(Map<String, byte[]> base, Map<String, Map<String, byte[]>> extra, String ref) throws IOException {
        int c = ref.indexOf(':');
        byte[] b = c < 0 ? base.get(ref) : extra.get(ref.substring(0, c)).get(ref.substring(c + 1));
        if (b == null) throw new IOException("Not in the vanilla jar: " + ref);
        return b;
    }

    /** The complete client jar in memory: vanilla (renamed when there is a mapping file), patches, our own files. */
    public static SortedMap<String, byte[]> build(Map<String, byte[]> overlay, Map<String, byte[]> vanilla, Path mappings,
                                                  Map<String, Map<String, byte[]>> extra, Path objects) throws IOException {
        Map<String, byte[]> base = new TreeMap<>(vanilla);
        base.keySet().removeIf(n -> n.startsWith("META-INF/")); // Mojang's signature does not cover the result
        if (mappings != null) base = Remap.jar(base, mappings);
        SortedMap<String, byte[]> jar = new TreeMap<>(base);
        for (String l : lines(overlay, COPIES)) {
            String[] p = l.split("\t", -1);
            if (p[1].isEmpty()) jar.remove(p[0]);
            else jar.put(p[0], vanilla(base, extra, p[1]));
        }
        for (String l : lines(overlay, OBJECTS)) {
            String[] p = l.split("\t");
            Path f = objects.resolve(p[1].substring(0, 2)).resolve(p[1]);
            check("SHA-1", f, p[1]);
            jar.put(p[0], Files.readAllBytes(f));
        }
        for (Map.Entry<String, byte[]> e : overlay.entrySet()) {
            String n = e.getKey();
            if (n.startsWith(FILES)) jar.put(n.substring(FILES.length()), e.getValue());
            else if (n.startsWith(PATCHES)) {
                DataInputStream in = new DataInputStream(new ByteArrayInputStream(e.getValue()));
                ClassNode r = ClassPatch.apply(Io.node(vanilla(base, extra, in.readUTF() + ".class")), in);
                jar.put(r.name + ".class", Io.bytes(r));
            } else if (n.startsWith(IMAGES)) {
                DataInputStream in = new DataInputStream(new ByteArrayInputStream(e.getValue()));
                jar.put(n.substring(IMAGES.length(), n.length() - 4), ImagePatch.apply(Png.read(vanilla(base, extra, in.readUTF())), in).write());
            } else if (n.startsWith(TEXTS)) {
                DataInputStream in = new DataInputStream(new ByteArrayInputStream(e.getValue()));
                jar.put(n.substring(TEXTS.length(), n.length() - 4), TextPatch.apply(vanilla(base, extra, in.readUTF()), in));
            }
        }
        return jar;
    }
}
