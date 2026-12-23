package nelian.overlay;

import org.objectweb.asm.Handle;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.*;

import java.util.*;

/**
 * A method body as a flat list of instructions and stack map frames. Labels and line numbers are not
 * tokens: a label is the index of the token that follows it.
 */
public final class Tokens {
    public final MethodNode method;
    public final List<AbstractInsnNode> list = new ArrayList<>();
    /** Token index of every label. */
    public final Map<LabelNode, Integer> at = new IdentityHashMap<>();
    /** token index, line, token index, line ... */
    public final List<int[]> lines = new ArrayList<>();

    public Tokens(MethodNode m) {
        method = m;
        for (AbstractInsnNode n = m.instructions.getFirst(); n != null; n = n.getNext()) {
            if (n instanceof LabelNode) at.put((LabelNode) n, list.size());
            else if (n instanceof LineNumberNode) lines.add(new int[]{list.size(), ((LineNumberNode) n).line});
            else list.add(n);
        }
    }

    public int size() {
        return list.size();
    }

    /** Local variable a token uses, or -1. */
    public static int var(AbstractInsnNode n) {
        return n instanceof VarInsnNode ? ((VarInsnNode) n).var : n instanceof IincInsnNode ? ((IincInsnNode) n).var : -1;
    }

    /** Everything but the variable index and jump targets. */
    public String key(int i) {
        AbstractInsnNode n = list.get(i);
        int op = n.getOpcode();
        switch (n.getType()) {
            case AbstractInsnNode.INT_INSN: return op + " " + ((IntInsnNode) n).operand;
            case AbstractInsnNode.VAR_INSN: return op + " v";
            case AbstractInsnNode.TYPE_INSN: return op + " " + ((TypeInsnNode) n).desc;
            case AbstractInsnNode.FIELD_INSN: {
                FieldInsnNode f = (FieldInsnNode) n;
                return op + " " + f.owner + "." + f.name + " " + f.desc;
            }
            case AbstractInsnNode.METHOD_INSN: {
                MethodInsnNode f = (MethodInsnNode) n;
                return op + " " + f.owner + "." + f.name + f.desc + f.itf;
            }
            case AbstractInsnNode.INVOKE_DYNAMIC_INSN: {
                InvokeDynamicInsnNode d = (InvokeDynamicInsnNode) n;
                return op + " " + d.name + d.desc + handle(d.bsm) + constants(d.bsmArgs);
            }
            case AbstractInsnNode.LDC_INSN: return op + " " + constant(((LdcInsnNode) n).cst);
            case AbstractInsnNode.IINC_INSN: return op + " v" + ((IincInsnNode) n).incr;
            case AbstractInsnNode.TABLESWITCH_INSN: return op + " " + ((TableSwitchInsnNode) n).min + " " + ((TableSwitchInsnNode) n).max;
            case AbstractInsnNode.LOOKUPSWITCH_INSN: return op + " " + ((LookupSwitchInsnNode) n).keys;
            case AbstractInsnNode.MULTIANEWARRAY_INSN: return op + " " + ((MultiANewArrayInsnNode) n).desc + ((MultiANewArrayInsnNode) n).dims;
            case AbstractInsnNode.FRAME: return "F " + frame(((FrameNode) n).local) + "|" + frame(((FrameNode) n).stack);
            default: return String.valueOf(op);
        }
    }

    private String frame(List<Object> types) {
        if (types == null) return "";
        StringBuilder b = new StringBuilder();
        // an uninitialized type names the position of its NEW; positions move, so compare those separately
        for (Object o : types) b.append(o instanceof LabelNode ? "new" : String.valueOf(o)).append(',');
        return b.toString();
    }

    public static String handle(Handle h) {
        return h.getTag() + h.getOwner() + "." + h.getName() + h.getDesc() + h.isInterface();
    }

    public static String constants(Object[] a) {
        StringBuilder b = new StringBuilder();
        for (Object o : a) b.append(' ').append(constant(o));
        return b.toString();
    }

    public static String constant(Object o) {
        String s = o instanceof Handle ? handle((Handle) o)
                : o instanceof Float ? "" + Float.floatToRawIntBits((Float) o)
                : o instanceof Double ? "" + Double.doubleToRawLongBits((Double) o) : String.valueOf(o);
        return (o == null ? "" : o.getClass().getSimpleName()) + ":" + s;
    }

    /** Labels a token refers to, in a fixed order. */
    public static List<LabelNode> refs(AbstractInsnNode n) {
        List<LabelNode> r = new ArrayList<>(2);
        if (n instanceof JumpInsnNode) r.add(((JumpInsnNode) n).label);
        else if (n instanceof TableSwitchInsnNode) {
            r.add(((TableSwitchInsnNode) n).dflt);
            r.addAll(((TableSwitchInsnNode) n).labels);
        } else if (n instanceof LookupSwitchInsnNode) {
            r.add(((LookupSwitchInsnNode) n).dflt);
            r.addAll(((LookupSwitchInsnNode) n).labels);
        } else if (n instanceof FrameNode) {
            for (List<Object> l : Arrays.asList(((FrameNode) n).local, ((FrameNode) n).stack))
                if (l != null) for (Object o : l) if (o instanceof LabelNode) r.add((LabelNode) o);
        }
        return r;
    }

    /** Copy of a token with the variable index and the labels replaced (labels in {@link #refs} order). */
    public static AbstractInsnNode copy(AbstractInsnNode n, int var, Iterator<LabelNode> labels) {
        if (n instanceof VarInsnNode) return new VarInsnNode(n.getOpcode(), var);
        if (n instanceof IincInsnNode) return new IincInsnNode(var, ((IincInsnNode) n).incr);
        if (n instanceof JumpInsnNode) return new JumpInsnNode(n.getOpcode(), labels.next());
        if (n instanceof TableSwitchInsnNode) {
            TableSwitchInsnNode t = (TableSwitchInsnNode) n;
            LabelNode d = labels.next();
            LabelNode[] l = new LabelNode[t.labels.size()];
            for (int i = 0; i < l.length; i++) l[i] = labels.next();
            return new TableSwitchInsnNode(t.min, t.max, d, l);
        }
        if (n instanceof LookupSwitchInsnNode) {
            LookupSwitchInsnNode t = (LookupSwitchInsnNode) n;
            LabelNode d = labels.next();
            LabelNode[] l = new LabelNode[t.labels.size()];
            int[] k = new int[l.length];
            for (int i = 0; i < l.length; i++) {
                l[i] = labels.next();
                k[i] = t.keys.get(i);
            }
            return new LookupSwitchInsnNode(d, k, l);
        }
        if (n instanceof FrameNode) {
            FrameNode f = (FrameNode) n;
            Object[] lo = types(f.local, labels), st = types(f.stack, labels);
            return new FrameNode(Opcodes.F_NEW, lo.length, lo, st.length, st);
        }
        return n.clone(Collections.<LabelNode, LabelNode>emptyMap());
    }

    private static Object[] types(List<Object> l, Iterator<LabelNode> labels) {
        Object[] r = l == null ? new Object[0] : l.toArray();
        for (int i = 0; i < r.length; i++) if (r[i] instanceof LabelNode) r[i] = labels.next();
        return r;
    }
}
