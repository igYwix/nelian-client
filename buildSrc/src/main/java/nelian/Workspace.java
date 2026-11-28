package nelian;

import com.github.difflib.DiffUtils;
import com.github.difflib.UnifiedDiffUtils;
import com.github.difflib.patch.Patch;
import com.github.difflib.patch.PatchFailedException;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.Enumeration;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Builds the Nelian source tree from a clean MCP 1.8.9 + OptiFine base and the files in this repository,
 * and turns an edited tree back into patches.
 *
 * Repository layout (relative to the project dir):
 *   patches/&lt;path&gt;.patch   unified diff of a base file. "--- a/X" is the base file, "+++ b/Y" the result;
 *                           X != Y means the base file was copied to a new place (e.g. client/Nelian/Render/venom).
 *   patches/removed.txt     base files that are deleted
 *   src/Nelian/             client/Nelian/** (Nelian's own code)
 *   src/java/               other Nelian files in vanilla packages
 *   src/resources/          Nelian's own assets
 *
 * Text is handled as ISO-8859-1 so any byte survives a round trip; line endings become LF.
 */
public final class Workspace {

    private static final Set<String> TEXT = new HashSet<String>(Arrays.asList(
            "java", "json", "txt", "lang", "properties", "fsh", "vsh", "frag", "glsl", "cfg", "mcmeta", "md", "xml", "csv"));
    private static final String STATE = ".nelian-state";
    private static final String NELIAN = "client/Nelian/";

    private Workspace() {}

    // ------------------------------------------------------------------ base

    public static void download(String url, Path out) throws IOException {
        if (Files.isRegularFile(out)) return;
        Files.createDirectories(out.getParent());
        Path tmp = out.resolveSibling(out.getFileName() + ".part");
        System.out.println("Downloading " + url);
        try (InputStream in = open(url)) {
            Files.copy(in, tmp, StandardCopyOption.REPLACE_EXISTING);
        }
        Files.move(tmp, out, StandardCopyOption.REPLACE_EXISTING);
    }

    /** Extracts the folder {@code subdir} (the one holding net/minecraft/client/Minecraft.java) from the base zip. */
    public static void extractBase(Path zip, String subdir, Path out) throws IOException {
        String marker = subdir + "/net/minecraft/client/Minecraft.java";
        deleteTree(out);
        try (ZipFile zf = new ZipFile(zip.toFile())) {
            String prefix = null;
            for (Enumeration<? extends ZipEntry> e = zf.entries(); e.hasMoreElements(); ) {
                String n = e.nextElement().getName();
                if (n.endsWith("/" + marker) || n.equals(marker)) {
                    prefix = n.substring(0, n.length() - "net/minecraft/client/Minecraft.java".length());
                    break;
                }
            }
            if (prefix == null) throw new IOException("No " + marker + " in " + zip);
            int count = 0;
            for (Enumeration<? extends ZipEntry> e = zf.entries(); e.hasMoreElements(); ) {
                ZipEntry entry = e.nextElement();
                String n = entry.getName();
                if (entry.isDirectory() || !n.startsWith(prefix)) continue;
                String rel = n.substring(prefix.length());
                // editor backup files that ended up in the base repository
                if (rel.endsWith("~") || rel.endsWith("#")) continue;
                byte[] data;
                try (InputStream in = zf.getInputStream(entry)) {
                    data = readAll(in);
                }
                if (isText(rel)) data = lf(data);
                Path p = out.resolve(rel);
                Files.createDirectories(p.getParent());
                Files.write(p, data);
                count++;
            }
            System.out.println("Base: " + count + " files");
        }
    }

    // ----------------------------------------------------------------- setup

    public static void setup(Path base, Path project, Path work, boolean force) throws IOException {
        if (Files.exists(work) && !force) {
            List<String> changed = changedSinceSetup(work);
            if (changed == null) {
                throw new IllegalStateException(work + " already exists and was not made by setup. "
                        + "Run rebuildPatches to keep your changes, or setup -Pforce to overwrite it.");
            }
            if (!changed.isEmpty()) {
                throw new IllegalStateException(changed.size() + " file(s) in " + work + " changed since the last setup (e.g. "
                        + changed.get(0) + "). Run rebuildPatches first, or setup -Pforce to throw them away.");
            }
        }
        deleteTree(work);
        Map<String, String> secrets = secrets(project);

        Map<String, Path> baseFiles = walk(base);
        for (Map.Entry<String, Path> e : baseFiles.entrySet()) {
            copy(e.getValue(), work.resolve(e.getKey()));
        }

        Path patches = project.resolve("patches");
        Path removed = patches.resolve("removed.txt");
        if (Files.isRegularFile(removed)) {
            for (String line : Files.readAllLines(removed, StandardCharsets.UTF_8)) {
                line = line.trim();
                if (!line.isEmpty() && !line.startsWith("#")) Files.deleteIfExists(work.resolve(line));
            }
        }

        List<String> failed = new ArrayList<String>();
        int applied = 0;
        for (Map.Entry<String, Path> e : walk(patches).entrySet()) {
            if (!e.getKey().endsWith(".patch")) continue;
            List<String> diff = lines(Files.readAllBytes(e.getValue()));
            // the file's final newline is not a diff line
            while (!diff.isEmpty() && diff.get(diff.size() - 1).isEmpty()) diff.remove(diff.size() - 1);
            String[] files = header(diff, e.getKey());
            Path source = base.resolve(files[0]);
            if (!Files.isRegularFile(source)) {
                failed.add(e.getKey() + ": base file " + files[0] + " not found");
                continue;
            }
            try {
                Patch<String> patch = UnifiedDiffUtils.parseUnifiedDiff(diff);
                List<String> result = DiffUtils.patch(lines(Files.readAllBytes(source)), patch);
                write(work.resolve(files[1]), unredact(join(result), secrets));
                applied++;
            } catch (PatchFailedException | RuntimeException ex) {
                failed.add(e.getKey() + ": " + ex.getMessage());
            }
        }

        int own = 0;
        own += overlay(project.resolve("src/Nelian"), work.resolve(NELIAN), secrets);
        own += overlay(project.resolve("src/java"), work, secrets);
        own += overlay(project.resolve("src/resources"), work, secrets);

        writeState(work);
        System.out.println("Work tree: " + baseFiles.size() + " base files, " + applied + " patches, " + own + " Nelian files -> " + work);
        if (!secrets.isEmpty()) System.out.println("Filled in " + secrets.size() + " value(s) from secrets.properties");
        if (!failed.isEmpty()) {
            for (String f : failed) System.err.println("FAILED " + f);
            throw new IllegalStateException(failed.size() + " patch(es) did not apply");
        }
    }

    private static int overlay(Path from, Path to, Map<String, String> secrets) throws IOException {
        int n = 0;
        for (Map.Entry<String, Path> e : walk(from).entrySet()) {
            byte[] data = Files.readAllBytes(e.getValue());
            if (isText(e.getKey())) data = unredact(lf(data), secrets);
            write(to.resolve(e.getKey()), data);
            n++;
        }
        return n;
    }

    // ------------------------------------------------------- rebuildPatches

    public static void rebuild(Path base, Path project, Path work) throws IOException {
        if (!Files.isDirectory(work)) throw new IllegalStateException(work + " does not exist; run setup first");
        Map<String, String> secrets = secrets(project);
        Path patches = project.resolve("patches");

        // existing "moved" patches (base file X becomes Y) keep their source
        Map<String, String> moved = new TreeMap<String, String>();
        for (Map.Entry<String, Path> e : walk(patches).entrySet()) {
            if (!e.getKey().endsWith(".patch")) continue;
            String[] files = header(lines(Files.readAllBytes(e.getValue())), e.getKey());
            if (!files[0].equals(files[1])) moved.put(files[1], files[0]);
        }

        Map<String, Path> baseFiles = walk(base);
        Map<String, Path> workFiles = walk(work);
        workFiles.remove(STATE);

        Map<String, byte[]> outPatches = new TreeMap<String, byte[]>();
        Map<String, byte[]> outOwn = new TreeMap<String, byte[]>();
        for (Map.Entry<String, Path> e : workFiles.entrySet()) {
            String rel = e.getKey();
            String src = moved.containsKey(rel) ? moved.get(rel) : baseFiles.containsKey(rel) ? rel : null;
            byte[] data = Files.readAllBytes(e.getValue());
            if (src != null && baseFiles.containsKey(src) && isText(rel)) {
                List<String> a = lines(Files.readAllBytes(baseFiles.get(src)));
                List<String> b = lines(redact(lf(data), secrets));
                if (a.equals(b) && src.equals(rel)) continue;
                List<String> diff = UnifiedDiffUtils.generateUnifiedDiff("a/" + src, "b/" + rel, a, DiffUtils.diff(a, b), 3);
                if (diff.isEmpty()) diff = Arrays.asList("--- a/" + src, "+++ b/" + rel);
                outPatches.put(rel + ".patch", (String.join("\n", diff) + "\n").getBytes(StandardCharsets.ISO_8859_1));
            } else if (src != null && baseFiles.containsKey(src) && Arrays.equals(Files.readAllBytes(baseFiles.get(src)), data)) {
                if (!src.equals(rel)) outOwn.put(ownPath(rel), data);
            } else {
                outOwn.put(ownPath(rel), isText(rel) ? redact(lf(data), secrets) : data);
            }
        }
        Set<String> removed = new TreeSet<String>();
        for (String rel : baseFiles.keySet()) if (!workFiles.containsKey(rel)) removed.add(rel);

        deleteTree(patches);
        deleteTree(project.resolve("src/Nelian"));
        deleteTree(project.resolve("src/java"));
        deleteTree(project.resolve("src/resources"));
        for (Map.Entry<String, byte[]> e : outPatches.entrySet()) write(patches.resolve(e.getKey()), e.getValue());
        if (!removed.isEmpty()) {
            write(patches.resolve("removed.txt"), (String.join("\n", removed) + "\n").getBytes(StandardCharsets.UTF_8));
        }
        for (Map.Entry<String, byte[]> e : outOwn.entrySet()) write(project.resolve(e.getKey()), e.getValue());

        writeState(work);
        System.out.println(outPatches.size() + " patches, " + removed.size() + " removed, " + outOwn.size() + " Nelian files");
    }

    private static String ownPath(String rel) {
        if (rel.startsWith(NELIAN)) return "src/Nelian/" + rel.substring(NELIAN.length());
        if (rel.endsWith(".java")) return "src/java/" + rel;
        return "src/resources/" + rel;
    }

    // --------------------------------------------------------------- assets

    /** Downloads a vanilla asset index and its objects (sounds, languages) for runClient. */
    public static void downloadAssets(String indexUrl, String indexId, Path assets, int threads) throws Exception {
        Path index = assets.resolve("indexes/" + indexId + ".json");
        download(indexUrl, index);
        String json = new String(Files.readAllBytes(index), StandardCharsets.UTF_8);
        Matcher m = Pattern.compile("\"hash\"\\s*:\\s*\"([0-9a-f]{40})\"").matcher(json);
        Set<String> hashes = new TreeSet<String>();
        while (m.find()) hashes.add(m.group(1));
        List<String> missing = new ArrayList<String>();
        for (String h : hashes) if (!Files.isRegularFile(assets.resolve("objects/" + h.substring(0, 2) + "/" + h))) missing.add(h);
        if (missing.isEmpty()) return;
        System.out.println("Downloading " + missing.size() + " asset objects to " + assets);
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        AtomicInteger done = new AtomicInteger();
        try {
            List<Future<?>> jobs = new ArrayList<Future<?>>();
            for (String h : missing) {
                jobs.add(pool.submit(() -> {
                    String p = h.substring(0, 2) + "/" + h;
                    try {
                        download("https://resources.download.minecraft.net/" + p, assets.resolve("objects/" + p));
                    } catch (IOException e) {
                        throw new UncheckedIOException(e);
                    }
                    int d = done.incrementAndGet();
                    if (d % 200 == 0) System.out.println("  " + d + "/" + missing.size());
                }));
            }
            for (Future<?> f : jobs) f.get();
        } finally {
            pool.shutdownNow();
        }
    }

    // -------------------------------------------------------------- helpers

    static boolean isText(String rel) {
        int i = rel.lastIndexOf('.');
        return i >= 0 && TEXT.contains(rel.substring(i + 1).toLowerCase());
    }

    private static String[] header(List<String> diff, String name) {
        String from = null, to = null;
        for (String l : diff) {
            if (from == null && l.startsWith("--- ")) from = strip(l.substring(4));
            else if (from != null && l.startsWith("+++ ")) { to = strip(l.substring(4)); break; }
        }
        if (from == null || to == null) throw new IllegalStateException("Bad patch header: " + name);
        return new String[] {from, to};
    }

    private static String strip(String path) {
        int tab = path.indexOf('\t');
        if (tab >= 0) path = path.substring(0, tab);
        path = path.trim();
        return path.startsWith("a/") || path.startsWith("b/") ? path.substring(2) : path;
    }

    /** Lines of a file; a trailing newline gives a last empty line, so "no newline at end" survives. */
    static List<String> lines(byte[] data) {
        return new ArrayList<String>(Arrays.asList(new String(lf(data), StandardCharsets.ISO_8859_1).split("\n", -1)));
    }

    private static byte[] join(List<String> lines) {
        return String.join("\n", lines).getBytes(StandardCharsets.ISO_8859_1);
    }

    static byte[] lf(byte[] data) {
        int n = 0;
        byte[] out = new byte[data.length];
        for (int i = 0; i < data.length; i++) {
            if (data[i] == '\r' && i + 1 < data.length && data[i + 1] == '\n') continue;
            out[n++] = data[i];
        }
        return n == data.length ? data : Arrays.copyOf(out, n);
    }

    /** secrets.properties: TOKEN=value. The repository holds @TOKEN@, the work tree the real value. */
    private static Map<String, String> secrets(Path project) throws IOException {
        Map<String, String> map = new LinkedHashMap<String, String>();
        Path f = project.resolve("secrets.properties");
        if (!Files.isRegularFile(f)) return map;
        Properties p = new Properties();
        try (InputStream in = Files.newInputStream(f)) {
            p.load(new java.io.InputStreamReader(in, StandardCharsets.UTF_8));
        }
        List<String> keys = new ArrayList<String>(p.stringPropertyNames());
        // longest value first so overlapping values are replaced correctly
        keys.sort(Comparator.comparingInt((String k) -> -p.getProperty(k).length()));
        for (String k : keys) if (!p.getProperty(k).isEmpty()) map.put("@" + k + "@", p.getProperty(k));
        return map;
    }

    private static byte[] redact(byte[] data, Map<String, String> secrets) {
        if (secrets.isEmpty()) return data;
        String s = new String(data, StandardCharsets.ISO_8859_1);
        for (Map.Entry<String, String> e : secrets.entrySet()) s = s.replace(latin(e.getValue()), e.getKey());
        return s.getBytes(StandardCharsets.ISO_8859_1);
    }

    private static byte[] unredact(byte[] data, Map<String, String> secrets) {
        if (secrets.isEmpty()) return data;
        String s = new String(data, StandardCharsets.ISO_8859_1);
        for (Map.Entry<String, String> e : secrets.entrySet()) s = s.replace(e.getKey(), latin(e.getValue()));
        return s.getBytes(StandardCharsets.ISO_8859_1);
    }

    /** UTF-8 bytes of a value as an ISO-8859-1 string, to match how files are read. */
    private static String latin(String value) {
        return new String(value.getBytes(StandardCharsets.UTF_8), StandardCharsets.ISO_8859_1);
    }

    static Map<String, Path> walk(Path root) throws IOException {
        Map<String, Path> map = new TreeMap<String, Path>();
        if (!Files.isDirectory(root)) return map;
        try (Stream<Path> s = Files.walk(root)) {
            s.filter(Files::isRegularFile).forEach(p -> map.put(root.relativize(p).toString().replace('\\', '/'), p));
        }
        return map;
    }

    private static void copy(Path from, Path to) throws IOException {
        Files.createDirectories(to.getParent());
        Files.copy(from, to, StandardCopyOption.REPLACE_EXISTING);
    }

    private static void write(Path to, byte[] data) throws IOException {
        Files.createDirectories(to.getParent());
        Files.write(to, data);
    }

    static void deleteTree(Path root) throws IOException {
        if (!Files.exists(root)) return;
        try (Stream<Path> s = Files.walk(root)) {
            List<Path> all = new ArrayList<Path>();
            s.forEach(all::add);
            Collections.reverse(all);
            for (Path p : all) Files.delete(p);
        }
    }

    private static void writeState(Path work) throws IOException {
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, Path> e : walk(work).entrySet()) {
            if (e.getKey().equals(STATE)) continue;
            sb.append(e.getKey()).append('\t').append(sha1(Files.readAllBytes(e.getValue()))).append('\n');
        }
        Files.write(work.resolve(STATE), sb.toString().getBytes(StandardCharsets.UTF_8));
    }

    /** Files added, removed or changed since setup/rebuildPatches; null if there is no state file. */
    private static List<String> changedSinceSetup(Path work) throws IOException {
        Path state = work.resolve(STATE);
        if (!Files.isRegularFile(state)) return null;
        Map<String, String> before = new TreeMap<String, String>();
        for (String line : Files.readAllLines(state, StandardCharsets.UTF_8)) {
            int t = line.indexOf('\t');
            if (t > 0) before.put(line.substring(0, t), line.substring(t + 1));
        }
        List<String> changed = new ArrayList<String>();
        Map<String, Path> now = walk(work);
        now.remove(STATE);
        for (Map.Entry<String, Path> e : now.entrySet()) {
            String h = before.remove(e.getKey());
            if (h == null || !h.equals(sha1(Files.readAllBytes(e.getValue())))) changed.add(e.getKey());
        }
        changed.addAll(before.keySet());
        return changed;
    }

    private static String sha1(byte[] data) {
        try {
            byte[] d = MessageDigest.getInstance("SHA-1").digest(data);
            StringBuilder sb = new StringBuilder();
            for (byte b : d) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static InputStream open(String url) throws IOException {
        for (int redirects = 0; redirects < 5; redirects++) {
            HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
            c.setRequestProperty("User-Agent", "nelian-client-build");
            c.setConnectTimeout(30000);
            c.setReadTimeout(60000);
            int code = c.getResponseCode();
            if (code / 100 == 3) {
                url = new URL(new URL(url), c.getHeaderField("Location")).toString();
                continue;
            }
            if (code != 200) throw new IOException("HTTP " + code + " for " + url);
            return c.getInputStream();
        }
        throw new IOException("Too many redirects: " + url);
    }

    private static byte[] readAll(InputStream in) throws IOException {
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        byte[] buf = new byte[65536];
        int n;
        while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        return out.toByteArray();
    }
}
