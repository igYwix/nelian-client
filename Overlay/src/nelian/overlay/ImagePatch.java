package nelian.overlay;

import java.io.*;

/** A picture made from one of Mojang's: runs of pixels to keep, and the pixels that differ. */
public final class ImagePatch {
    private ImagePatch() {
    }

    static Png apply(Png base, DataInputStream in) throws IOException {
        boolean grey = in.readBoolean();
        int[] p = base.pixels.clone();
        for (int i = 0; i < p.length; ) {
            i += Io.varint(in);
            for (int n = Io.varint(in); n > 0; n--) p[i++] = in.readInt();
        }
        return new Png(base.width, base.height, grey, p);
    }

    public static byte[] make(String baseName, Png base, Png target) throws IOException {
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        DataOutputStream out = new DataOutputStream(b);
        out.writeUTF(baseName);
        out.writeBoolean(target.grey);
        int n = target.pixels.length;
        for (int i = 0; i < n; ) {
            int s = i;
            while (i < n && base.pixels[i] == target.pixels[i]) i++;
            int e = i;
            while (e < n && base.pixels[e] != target.pixels[e]) e++;
            Io.varint(out, i - s);
            Io.varint(out, e - i);
            for (; i < e; i++) out.writeInt(target.pixels[i]);
        }
        return b.toByteArray();
    }
}
