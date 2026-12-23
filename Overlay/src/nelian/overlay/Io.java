package nelian.overlay;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.tree.ClassNode;

import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.*;
import java.util.zip.*;

public final class Io {
    private Io() {
    }

    public static Map<String, byte[]> readJar(Path p) throws IOException {
        Map<String, byte[]> r = new TreeMap<>();
        try (ZipFile z = new ZipFile(p.toFile())) {
            for (Enumeration<? extends ZipEntry> e = z.entries(); e.hasMoreElements(); ) {
                ZipEntry n = e.nextElement();
                if (!n.isDirectory()) try (InputStream in = z.getInputStream(n)) {
                    r.put(n.getName(), readAll(in));
                }
            }
        }
        return r;
    }

    public static byte[] readAll(InputStream in) throws IOException {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        byte[] b = new byte[1 << 16];
        for (int n; (n = in.read(b)) > 0; ) o.write(b, 0, n);
        return o.toByteArray();
    }

    /** Same entries in, same bytes out on every machine: sorted, no compression (zlib versions differ), fixed time. */
    public static void writeStored(Path p, SortedMap<String, byte[]> entries) throws IOException {
        try (ZipOutputStream z = new ZipOutputStream(new BufferedOutputStream(Files.newOutputStream(p), 1 << 20))) {
            z.setMethod(ZipOutputStream.STORED);
            for (Map.Entry<String, byte[]> e : entries.entrySet()) {
                ZipEntry n = new ZipEntry(e.getKey());
                CRC32 c = new CRC32();
                c.update(e.getValue());
                n.setSize(e.getValue().length);
                n.setCompressedSize(e.getValue().length);
                n.setCrc(c.getValue());
                fixTime(n);
                z.putNextEntry(n);
                z.write(e.getValue());
                z.closeEntry();
            }
        }
    }

    /** setTimeLocal-free constant DOS time: 1980-01-01 00:00 in whatever zone this machine uses. */
    public static void fixTime(ZipEntry n) {
        n.setTime(new GregorianCalendar(1980, Calendar.FEBRUARY, 1, 0, 0, 0).getTimeInMillis());
    }

    public static String hash(String algorithm, Path p) throws IOException {
        try (InputStream in = new BufferedInputStream(Files.newInputStream(p), 1 << 20)) {
            MessageDigest d = MessageDigest.getInstance(algorithm);
            byte[] b = new byte[1 << 16];
            for (int n; (n = in.read(b)) > 0; ) d.update(b, 0, n);
            StringBuilder s = new StringBuilder();
            for (byte x : d.digest()) s.append(String.format("%02x", x));
            return s.toString();
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IOException(e);
        }
    }

    /** Frames expanded (their meaning no longer depends on the previous frame), local variable tables dropped. */
    public static ClassNode node(byte[] b) {
        ClassNode n = new ClassNode();
        new ClassReader(b).accept(n, ClassReader.EXPAND_FRAMES);
        for (org.objectweb.asm.tree.MethodNode m : n.methods) {
            m.localVariables = null;
            m.parameters = null;
        }
        return n;
    }

    public static byte[] bytes(ClassNode n) {
        ClassWriter w = new ClassWriter(0);
        n.accept(w);
        return w.toByteArray();
    }

    public static void varint(DataOutput o, int v) throws IOException {
        while ((v & ~127) != 0) {
            o.writeByte(v & 127 | 128);
            v >>>= 7;
        }
        o.writeByte(v);
    }

    public static int varint(DataInput in) throws IOException {
        int v = 0;
        for (int s = 0; ; s += 7) {
            int b = in.readUnsignedByte();
            v |= (b & 127) << s;
            if (b < 128) return v;
        }
    }

    public static int zig(int v) {
        return v << 1 ^ v >> 31;
    }

    public static int zag(int v) {
        return v >>> 1 ^ -(v & 1);
    }
}
