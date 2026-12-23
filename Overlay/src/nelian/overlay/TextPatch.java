package nelian.overlay;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** A text file made from one of Mojang's: lines to keep and lines that differ. Line ends come out as \n. */
public final class TextPatch {
    private TextPatch() {
    }

    static byte[] apply(byte[] base, DataInputStream in) throws IOException {
        String[] old = lines(base);
        List<String> r = new ArrayList<>();
        int at = 0;
        for (int i = Io.varint(in); i > 0; i--) {
            at += Io.varint(in);
            for (int n = Io.varint(in); n > 0; n--) r.add(old[at++]);
            for (int n = Io.varint(in); n > 0; n--) r.add(in.readUTF());
        }
        return String.join("\n", r).getBytes(StandardCharsets.UTF_8);
    }

    private static String[] lines(byte[] b) {
        return new String(b, StandardCharsets.UTF_8).replace("\r", "").split("\n", -1);
    }

    /** Null when less than a tenth of the lines are Mojang's. */
    public static byte[] make(String baseName, byte[] base, byte[] target) throws IOException {
        String[] a = lines(base), b = lines(target);
        int[][] same = new int[a.length + 1][b.length + 1];
        for (int i = a.length - 1; i >= 0; i--)
            for (int j = b.length - 1; j >= 0; j--)
                same[i][j] = a[i].equals(b[j]) ? same[i + 1][j + 1] + 1 : Math.max(same[i + 1][j], same[i][j + 1]);
        if (same[0][0] * 10 < b.length) return null;
        int[] match = new int[b.length];
        for (int i = 0, j = 0; j < b.length; ) {
            if (i < a.length && a[i].equals(b[j])) match[j++] = i++;
            else if (i < a.length && same[i + 1][j] >= same[i][j + 1]) i++;
            else match[j++] = -1;
        }
        ByteArrayOutputStream r = new ByteArrayOutputStream(), h = new ByteArrayOutputStream();
        DataOutputStream out = new DataOutputStream(r), o = new DataOutputStream(h);
        int hunks = 0, at = 0;
        for (int j = 0; j < b.length; hunks++) {
            int s = j;
            while (j < b.length && match[j] >= 0 && (j == s || match[j] == match[j - 1] + 1)) j++;
            int copy = j - s, first = copy > 0 ? match[s] : at, from = j;
            while (j < b.length && match[j] < 0) j++;
            Io.varint(o, first - at);
            Io.varint(o, copy);
            Io.varint(o, j - from);
            for (int k = from; k < j; k++) o.writeUTF(b[k]);
            at = first + copy;
        }
        out.writeUTF(baseName);
        Io.varint(out, hunks);
        h.writeTo(out);
        return r.toByteArray();
    }

    public static boolean sameText(byte[] a, byte[] b) {
        return Arrays.equals(lines(a), lines(b));
    }
}
