package nelian.overlay;

import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.*;

import java.io.*;
import java.util.*;

/**
 * Applies one class patch. A patch is a "shell" class followed by a script:
 *  - the shell holds the class header, the fields and method headers that differ from the original, and as
 *    method bodies only the instructions that are not in the original class (one after another, not runnable);
 *  - the script says, member by member, what to take from the original class and where the new
 *    instructions go.
 * Written by nelian.overlay.build.ClassDiff.
 */
public final class ClassPatch {
    public static final int COPY = 0, SHELL = 1, PATCH = 2;

    private ClassPatch() {
    }

    public static ClassNode apply(ClassNode base, DataInputStream in) throws IOException {
        byte[] b = new byte[Io.varint(in)];
        in.readFully(b);
        ClassNode shell = Io.node(b);
        List<FieldNode> shellFields = shell.fields;
        List<MethodNode> shellMethods = shell.methods;
        shell.fields = new ArrayList<>();
        shell.methods = new ArrayList<>();
        for (int i = Io.varint(in); i > 0; i--) {
            int kind = in.readUnsignedByte(), index = Io.varint(in);
            shell.fields.add(kind == COPY ? base.fields.get(index) : shellFields.get(index));
        }
        for (int i = Io.varint(in); i > 0; i--) {
            int kind = in.readUnsignedByte(), index = Io.varint(in);
            MethodNode m;
            if (kind == COPY) m = base.methods.get(index);
            else if (kind == SHELL) m = shellMethods.get(index);
            else m = method(base.methods.get(Io.varint(in)), shellMethods.get(index), in);
            lines(m, in);
            shell.methods.add(m);
        }
        return shell;
    }

    /** Replaces the line numbers when the script has a table for this method. */
    private static void lines(MethodNode m, DataInputStream in) throws IOException {
        int n = Io.varint(in);
        if (n == 0) return;
        Tokens t = new Tokens(m);
        for (AbstractInsnNode i = m.instructions.getFirst(); i != null; ) {
            AbstractInsnNode next = i.getNext();
            if (i instanceof LineNumberNode) m.instructions.remove(i);
            i = next;
        }
        int pos = 0, line = 0;
        for (int i = 1; i < n; i++) {
            pos += Io.varint(in);
            line += Io.zag(Io.varint(in));
            LabelNode l = new LabelNode();
            m.instructions.insertBefore(t.list.get(pos), l);
            m.instructions.insertBefore(t.list.get(pos), new LineNumberNode(line, l));
        }
    }

    private static MethodNode method(MethodNode base, MethodNode shell, DataInputStream in) throws IOException {
        List<AbstractInsnNode> old = new Tokens(base).list, added = new Tokens(shell).list;
        Map<LabelNode, Integer> oldAt = new Tokens(base).at;
        shell.maxStack = Io.varint(in);
        shell.maxLocals = Io.varint(in);

        Map<Integer, Integer> vars = new HashMap<>();
        for (int i = Io.varint(in); i > 0; i--) {
            int from = Io.varint(in);
            vars.put(from, Io.varint(in));
        }

        // where every token comes from
        List<AbstractInsnNode> from = new ArrayList<>();
        List<Integer> origin = new ArrayList<>(); // index in the original, or -1
        int[] moved = new int[old.size() + 1];
        Arrays.fill(moved, -1);
        int nextAdded = 0, cursor = 0;
        for (int i = Io.varint(in); i > 0; i--) {
            int skip = Io.zag(Io.varint(in)), copy = Io.varint(in), insns = Io.varint(in);
            cursor += skip;
            for (int k = 0; k < copy; k++, cursor++) {
                moved[cursor] = from.size();
                from.add(old.get(cursor));
                origin.add(cursor);
            }
            while (insns > 0) {
                int frames = Io.varint(in); // instructions before the next frame (or all that are left)
                for (int k = 0; k < frames; k++, insns--) {
                    from.add(added.get(nextAdded++));
                    origin.add(-1);
                }
                if (insns > 0) {
                    from.add(frame(in));
                    origin.add(-1);
                    insns--;
                }
            }
        }
        int size = from.size();
        moved[old.size()] = size;
        LabelNode[] labels = new LabelNode[size + 1];

        InsnList out = new InsnList();
        List<AbstractInsnNode> result = new ArrayList<>();
        for (int i = 0; i < size; i++) {
            AbstractInsnNode n = from.get(i);
            int o = origin.get(i);
            List<LabelNode> to = new ArrayList<>();
            for (LabelNode r : Tokens.refs(n)) {
                int target = Io.varint(in);
                to.add(label(labels, target > 0 ? target - 1 : moved[oldAt.get(r)]));
            }
            int var = Tokens.var(n);
            if (o >= 0 && vars.containsKey(var)) var = vars.get(var);
            result.add(Tokens.copy(n, var, to.iterator()));
        }

        shell.tryCatchBlocks = new ArrayList<>();
        for (int i = Io.varint(in); i > 0; i--) {
            LabelNode s = label(labels, Io.varint(in)), e = label(labels, Io.varint(in)), h = label(labels, Io.varint(in));
            String type = in.readUTF();
            shell.tryCatchBlocks.add(new TryCatchBlockNode(s, e, h, type.isEmpty() ? null : type));
        }

        for (int i = 0; i <= size; i++) {
            if (labels[i] != null) out.add(labels[i]);
            if (i < size) out.add(result.get(i));
        }
        shell.instructions = out;
        return shell;
    }

    private static LabelNode label(LabelNode[] all, int i) {
        return all[i] != null ? all[i] : (all[i] = new LabelNode());
    }

    private static FrameNode frame(DataInputStream in) throws IOException {
        Object[] l = types(in), s = types(in);
        return new FrameNode(Opcodes.F_NEW, l.length, l, s.length, s);
    }

    private static Object[] types(DataInputStream in) throws IOException {
        Object[] r = new Object[Io.varint(in)];
        for (int i = 0; i < r.length; i++) {
            int k = in.readUnsignedByte();
            r[i] = k == 7 ? in.readUTF() : k == 8 ? new LabelNode() : (Object) Integer.valueOf(k);
        }
        return r;
    }
}
