package nelian.overlay;

import java.io.*;
import java.util.zip.*;

/**
 * Small PNG reader/writer with the same result on every Java: ImageIO's colour conversion and zlib's output
 * differ between versions, and the finished client jar must be byte for byte the same everywhere.
 */
public final class Png {
    public final int width, height;
    /** ARGB, not premultiplied. */
    public final int[] pixels;
    /** Stored as grey: ImageIO (1.8.9) shows those lighter than RGB with the same numbers, so it has to stay that way. */
    public final boolean grey;

    public Png(int width, int height, boolean grey, int[] pixels) {
        this.width = width;
        this.height = height;
        this.grey = grey;
        this.pixels = pixels;
    }

    /** Null for what it does not read (16 bit, interlaced). */
    public static Png read(byte[] b) throws IOException {
        DataInputStream in = new DataInputStream(new ByteArrayInputStream(b));
        if (b.length < 33 || in.readLong() != 0x89504E470D0A1A0AL) return null;
        int w = 0, h = 0, depth = 0, type = 0;
        byte[] palette = null, alpha = null;
        ByteArrayOutputStream data = new ByteArrayOutputStream();
        while (true) {
            byte[] c = new byte[in.readInt()];
            int name = in.readInt();
            in.readFully(c);
            in.readInt();
            if (name == 0x49484452) { // IHDR
                DataInputStream d = new DataInputStream(new ByteArrayInputStream(c));
                w = d.readInt();
                h = d.readInt();
                depth = c[8];
                type = c[9];
                if (depth == 16 || c[12] != 0) return null;
            } else if (name == 0x504C5445) palette = c;
            else if (name == 0x74524E53) alpha = c;
            else if (name == 0x49444154) data.write(c);
            else if (name == 0x49454E44) break;
        }
        int channels = type == 2 ? 3 : type == 4 ? 2 : type == 6 ? 4 : 1, row = (w * channels * depth + 7) / 8, step = Math.max(1, channels * depth / 8);
        byte[] raw = new byte[(row + 1) * h];
        try (InputStream z = new InflaterInputStream(new ByteArrayInputStream(data.toByteArray()))) {
            new DataInputStream(z).readFully(raw);
        }
        byte[] prev = new byte[row], line = new byte[row];
        int[] p = new int[w * h];
        for (int y = 0; y < h; y++) {
            int o = y * (row + 1), filter = raw[o];
            for (int i = 0; i < row; i++) {
                int a = i >= step ? line[i - step] & 255 : 0, u = prev[i] & 255, c = i >= step ? prev[i - step] & 255 : 0, add = 0;
                if (filter == 1) add = a;
                else if (filter == 2) add = u;
                else if (filter == 3) add = (a + u) / 2;
                else if (filter == 4) {
                    int q = a + u - c, pa = Math.abs(q - a), pb = Math.abs(q - u), pc = Math.abs(q - c);
                    add = pa <= pb && pa <= pc ? a : pb <= pc ? u : c;
                }
                line[i] = (byte) (raw[o + 1 + i] + add);
            }
            for (int x = 0; x < w; x++) {
                int v;
                if (type == 6) v = argb(line[x * 4 + 3], line[x * 4], line[x * 4 + 1], line[x * 4 + 2]);
                else if (type == 2) {
                    v = argb(-1, line[x * 3], line[x * 3 + 1], line[x * 3 + 2]);
                    if (alpha != null && (v >> 16 & 255) == (alpha[1] & 255) && (v >> 8 & 255) == (alpha[3] & 255) && (v & 255) == (alpha[5] & 255)) v &= 0xFFFFFF;
                } else if (type == 4) v = argb(line[x * 2 + 1], line[x * 2], line[x * 2], line[x * 2]);
                else {
                    int s = line[x * depth / 8] >> 8 - depth - x * depth % 8 & (1 << depth) - 1;
                    if (type == 3) v = argb(alpha != null && s < alpha.length ? alpha[s] : -1, palette[s * 3], palette[s * 3 + 1], palette[s * 3 + 2]);
                    else {
                        int g = s * 255 / ((1 << depth) - 1);
                        v = argb(alpha != null && s == (alpha[1] & 255) ? 0 : -1, g, g, g);
                    }
                }
                p[y * w + x] = v;
            }
            byte[] t = prev;
            prev = line;
            line = t;
        }
        return new Png(w, h, type == 0 || type == 4, p);
    }

    private static int argb(int a, int r, int g, int b) {
        return (a & 255) << 24 | (r & 255) << 16 | (g & 255) << 8 | b & 255;
    }

    /** RGBA or grey + alpha, no filter, no compression. */
    public byte[] write() throws IOException {
        byte[] raw = new byte[(width * (grey ? 2 : 4) + 1) * height];
        for (int y = 0, o = 0; y < height; y++) {
            raw[o++] = 0;
            for (int x = 0; x < width; x++) {
                int v = pixels[y * width + x];
                if (!grey) {
                    raw[o++] = (byte) (v >> 16);
                    raw[o++] = (byte) (v >> 8);
                }
                raw[o++] = (byte) v;
                raw[o++] = (byte) (v >>> 24);
            }
        }
        ByteArrayOutputStream z = new ByteArrayOutputStream(raw.length + 1024);
        z.write(0x78);
        z.write(1);
        for (int o = 0; o < raw.length; o += 65535) {
            int n = Math.min(65535, raw.length - o);
            z.write(o + n == raw.length ? 1 : 0);
            z.write(n);
            z.write(n >> 8);
            z.write(~n);
            z.write(~n >> 8);
            z.write(raw, o, n);
        }
        Adler32 sum = new Adler32();
        sum.update(raw, 0, raw.length);
        new DataOutputStream(z).writeInt((int) sum.getValue());

        ByteArrayOutputStream out = new ByteArrayOutputStream(raw.length + 1200);
        DataOutputStream d = new DataOutputStream(out);
        d.writeLong(0x89504E470D0A1A0AL);
        ByteArrayOutputStream head = new ByteArrayOutputStream();
        DataOutputStream h = new DataOutputStream(head);
        h.writeInt(width);
        h.writeInt(height);
        h.write(new byte[]{8, (byte) (grey ? 4 : 6), 0, 0, 0});
        chunk(d, "IHDR", head.toByteArray());
        chunk(d, "IDAT", z.toByteArray());
        chunk(d, "IEND", new byte[0]);
        return out.toByteArray();
    }

    private static void chunk(DataOutputStream d, String name, byte[] c) throws IOException {
        byte[] n = name.getBytes("US-ASCII");
        CRC32 crc = new CRC32();
        crc.update(n, 0, 4);
        crc.update(c, 0, c.length);
        d.writeInt(c.length);
        d.write(n);
        d.write(c);
        d.writeInt((int) crc.getValue());
    }

    /** The game cannot tell them apart. */
    public boolean same(Png o) {
        return o != null && width == o.width && height == o.height && grey == o.grey && java.util.Arrays.equals(pixels, o.pixels);
    }

    /** Share of the visible pixels that are the same; both pictures must have the same size. */
    public double sameShare(Png o) {
        int same = 0, all = 0;
        for (int i = 0; i < pixels.length; i++) {
            boolean a = pixels[i] >>> 24 != 0, b = o.pixels[i] >>> 24 != 0;
            if (!a && !b) continue;
            all++;
            if (pixels[i] == o.pixels[i]) same++;
        }
        return all == 0 ? 1 : same / (double) all;
    }
}
