package dev.aac.agent;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Label;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Applies {@link HookSpec}s with {@code COMPUTE_MAXS}. Guarded entry hooks supply their own
 * handler and branch frames, preserving the host's frames and class schema for hot
 * {@code retransformClasses}.
 *
 * <p>Class-loader independence: patched methods do not reference any AAC class. The hook call
 * is inlined using a BiConsumer for notifications or a Function for decisions, using
 * only JDK types visible to every class loader. This keeps hooks working when
 * the host uses a self-first class loader that hides or caches foreign classes (Lunar's
 * Genesis loader bakes classes). Ordinary notifications require the shared runtime property.
 * Packet notifications use independent, optional listeners.</p>
 */
public final class BytecodePatcher {
    /** Property keys double as patch markers in class files. */
    public static final String RUNTIME_KEY = Hooks.RUNTIME_KEY;
    public static final String CHAT_KEY = Hooks.CHAT_KEY;
    public static final String BLOCK_CANCEL_KEY = Hooks.BLOCK_CANCEL_KEY;
    public static final String PACKET_SEND_KEY = Hooks.PACKET_SEND_KEY;
    public static final String PACKET_CANCEL_KEY = Hooks.PACKET_CANCEL_KEY;
    public static final String PACKET_RECEIVE_KEY = Hooks.PACKET_RECEIVE_KEY;
    public static final String CHAT_RECEIVE_KEY = Hooks.CHAT_RECEIVE_KEY;
    private static final String BICONSUMER = "java/util/function/BiConsumer";
    private static final String FUNCTION = "java/util/function/Function";
    private static final List<String> INLINE_KEYS = Collections.unmodifiableList(Arrays.asList(
            RUNTIME_KEY, CHAT_KEY, BLOCK_CANCEL_KEY, PACKET_SEND_KEY, PACKET_CANCEL_KEY, PACKET_RECEIVE_KEY,
            CHAT_RECEIVE_KEY, Hooks.FOCUS_KEY));

    private BytecodePatcher() {}

    public static boolean isPatched(byte[] bytes) {
        if (bytes == null || bytes.length == 0) return false;
        return containsInlineKeyBuilder(bytes)
                || containsAscii(bytes, RUNTIME_KEY) || containsAscii(bytes, CHAT_KEY)
                || containsAscii(bytes, BLOCK_CANCEL_KEY) || containsAscii(bytes, PACKET_SEND_KEY)
                || containsAscii(bytes, PACKET_CANCEL_KEY) || containsAscii(bytes, PACKET_RECEIVE_KEY)
                || containsAscii(bytes, CHAT_RECEIVE_KEY);
    }

    private static boolean containsInlineKeyBuilder(byte[] bytes) {
        if (!containsAscii(bytes, "(C)Ljava/lang/StringBuilder;")
                || !containsAscii(bytes, "java/lang/System")
                || !containsAscii(bytes, "getProperties")) return false;
        final boolean[] found = {false};
        try {
            new ClassReader(bytes).accept(new ClassVisitor(Opcodes.ASM9) {
                @Override
                public MethodVisitor visitMethod(int access, String name, String desc,
                                                  String signature, String[] exceptions) {
                    return new MethodVisitor(Opcodes.ASM9) {
                        private int state;
                        private int charIndex;
                        private List<String> candidates = Collections.emptyList();

                        @Override
                        public void visitTypeInsn(int opcode, String type) {
                            if (opcode == Opcodes.NEW && "java/lang/StringBuilder".equals(type)) {
                                state = 1;
                                charIndex = 0;
                                candidates = INLINE_KEYS;
                            } else {
                                reset();
                            }
                        }

                        @Override
                        public void visitInsn(int opcode) {
                            if (state == 1 && opcode == Opcodes.DUP) {
                                state = 2;
                            } else {
                                reset();
                            }
                        }

                        @Override
                        public void visitIntInsn(int opcode, int operand) {
                            if (state != 3 || (opcode != Opcodes.BIPUSH && opcode != Opcodes.SIPUSH)) {
                                reset();
                                return;
                            }
                            List<String> next = new ArrayList<>();
                            for (String key : candidates) {
                                if (charIndex < key.length() && key.charAt(charIndex) == operand) {
                                    next.add(key);
                                }
                            }
                            if (next.isEmpty()) {
                                reset();
                            } else {
                                candidates = next;
                                state = 4;
                            }
                        }

                        @Override
                        public void visitMethodInsn(int opcode, String owner, String name,
                                                    String desc, boolean isInterface) {
                            if (state == 2 && opcode == Opcodes.INVOKESPECIAL
                                    && "java/lang/StringBuilder".equals(owner)
                                    && "<init>".equals(name) && "()V".equals(desc)) {
                                state = 3;
                                return;
                            }
                            if (state == 4 && opcode == Opcodes.INVOKEVIRTUAL
                                    && "java/lang/StringBuilder".equals(owner)
                                    && "append".equals(name) && "(C)Ljava/lang/StringBuilder;".equals(desc)) {
                                charIndex++;
                                List<String> next = new ArrayList<>();
                                boolean complete = false;
                                for (String key : candidates) {
                                    if (charIndex < key.length()) next.add(key);
                                    else complete = true;
                                }
                                candidates = next;
                                state = complete ? 5 : 3;
                                return;
                            }
                            if (state == 5 && opcode == Opcodes.INVOKEVIRTUAL
                                    && "java/lang/StringBuilder".equals(owner)
                                    && "toString".equals(name) && "()Ljava/lang/String;".equals(desc)) {
                                found[0] = true;
                            } else {
                                reset();
                            }
                        }

                        @Override
                        public void visitVarInsn(int opcode, int var) { reset(); }

                        @Override
                        public void visitFieldInsn(int opcode, String owner, String name, String desc) { reset(); }

                        @Override
                        public void visitJumpInsn(int opcode, Label label) { reset(); }

                        @Override
                        public void visitLabel(Label label) { reset(); }

                        @Override
                        public void visitLdcInsn(Object value) { reset(); }

                        @Override
                        public void visitIincInsn(int var, int increment) { reset(); }

                        @Override
                        public void visitTableSwitchInsn(int min, int max, Label dflt, Label... labels) { reset(); }

                        @Override
                        public void visitLookupSwitchInsn(Label dflt, int[] keys, Label[] labels) { reset(); }

                        @Override
                        public void visitMultiANewArrayInsn(String desc, int dims) { reset(); }

                        private void reset() {
                            state = 0;
                            charIndex = 0;
                            candidates = Collections.emptyList();
                        }
                    };
                }
            }, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
        } catch (RuntimeException ignored) {
            return false;
        }
        return found[0];
    }

    private static boolean containsAscii(byte[] bytes, String needle) {
        int n = bytes.length - needle.length();
        outer:
        for (int i = 0; i <= n; i++) {
            if (bytes[i] != needle.charAt(0)) continue;
            for (int j = 0; j < needle.length(); j++) {
                if (bytes[i + j] != needle.charAt(j)) continue outer;
            }
            return true;
        }
        return false;
    }

    /**
     * @return the rewritten class bytes, or {@code null} if already patched or no spec matched.
     */
    public static byte[] patch(byte[] bytes, List<HookSpec> specs) {
        if (bytes == null || bytes.length < 10 || isPatched(bytes)) return null;
        final ClassReader reader;
        try {
            reader = new ClassReader(bytes);
        } catch (RuntimeException notAClass) {
            return null;
        }
        final String selfName = reader.getClassName();
        final ClassWriter writer = new ClassWriter(reader, ClassWriter.COMPUTE_MAXS);
        final boolean[] changed = {false};
        final List<HookSpec> local = new ArrayList<HookSpec>(specs);
        ClassVisitor cv = new ClassVisitor(Opcodes.ASM9, writer) {
            @Override
            public MethodVisitor visitMethod(int access, String name, String desc, String signature, String[] exceptions) {
                MethodVisitor mv = super.visitMethod(access, name, desc, signature, exceptions);
                List<HookSpec> mine = null;
                for (HookSpec s : local) {
                    if (s.methodName.equals(name) && (s.descriptor.equals(desc) || "*".equals(s.descriptor))) {
                        if (mine == null) mine = new ArrayList<HookSpec>();
                        mine.add(s);
                    }
                }
                if (mine == null) return mv;
                changed[0] = true;
                final List<HookSpec> hooks = mine;
                final int methodAccess = access;
                final String methodDesc = desc;
                boolean returnHooks = false;
                for (HookSpec h : hooks) {
                    if (h.point == HookSpec.Point.BEFORE_RETURN) {
                        returnHooks = true;
                        break;
                    }
                }
                final boolean bufferFrames = returnHooks;
                HookSpec entityExit = null;
                boolean worldPass = false;
                for (HookSpec h : hooks) {
                    if (h.point == HookSpec.Point.BEFORE_RETURN && Hooks.RENDER_ENTITY_RETURN.equals(h.hookName)
                            && h.objectArgs.length == 1 && h.objectArgs[0] == 1 && desc.startsWith("(L")
                            && (access & Opcodes.ACC_STATIC) == 0) entityExit = h;
                    if (Hooks.WORLD_RENDER.equals(h.hookName) && "(IFJ)V".equals(desc)
                            && (access & Opcodes.ACC_STATIC) == 0) worldPass = true;
                }
                final HookSpec cleanup = entityExit;
                final boolean world = worldPass;
                return new MethodVisitor(Opcodes.ASM9, mv) {
                    private final Map<Integer, Integer> argArrayIndex = new HashMap<Integer, Integer>();
                    private final Map<Integer, Object> argFrameType = new HashMap<Integer, Object>();
                    private final Set<Integer> neededArgSlots = new HashSet<Integer>();
                    private final Label body = new Label();
                    private boolean framePending;
                    private int pendingFrameType;
                    private int pendingNumLocal;
                    private Object[] pendingLocals;
                    private int pendingNumStack;
                    private Object[] pendingStack;

                    {
                        if (bufferFrames) {
                            int slot = 0;
                            int arr = 0;
                            if ((methodAccess & Opcodes.ACC_STATIC) == 0) {
                                argArrayIndex.put(Integer.valueOf(0), Integer.valueOf(0));
                                argFrameType.put(Integer.valueOf(0), selfName);
                                slot = 1;
                                arr = 1;
                            }
                            for (Type t : Type.getArgumentTypes(methodDesc)) {
                                argArrayIndex.put(Integer.valueOf(slot), Integer.valueOf(arr));
                                argFrameType.put(Integer.valueOf(slot), frameTypeFor(t));
                                slot += t.getSize();
                                arr++;
                            }
                            for (HookSpec h : hooks) {
                                if (h.point != HookSpec.Point.BEFORE_RETURN) continue;
                                for (int arg : h.objectArgs) neededArgSlots.add(Integer.valueOf(arg));
                            }
                        }
                    }

                    private Object frameTypeFor(Type type) {
                        switch (type.getSort()) {
                            case Type.BOOLEAN:
                            case Type.BYTE:
                            case Type.CHAR:
                            case Type.SHORT:
                            case Type.INT:
                                return Opcodes.INTEGER;
                            case Type.FLOAT:
                                return Opcodes.FLOAT;
                            case Type.LONG:
                                return Opcodes.LONG;
                            case Type.DOUBLE:
                                return Opcodes.DOUBLE;
                            case Type.ARRAY:
                                return type.getDescriptor();
                            case Type.OBJECT:
                                return type.getInternalName();
                            default:
                                return Opcodes.TOP;
                        }
                    }

                    @Override
                    public void visitFrame(int type, int numLocal, Object[] local, int numStack, Object[] stack) {
                        if (!bufferFrames) {
                            super.visitFrame(type, numLocal, local, numStack, stack);
                            return;
                        }
                        flushFrame(false);
                        framePending = true;
                        pendingFrameType = type;
                        pendingNumLocal = numLocal;
                        pendingLocals = local == null ? null : local.clone();
                        pendingNumStack = numStack;
                        pendingStack = stack == null ? null : stack.clone();
                    }

                    private void flushFrame(boolean beforeReturn) {
                        if (!framePending) return;
                        framePending = false;
                        int type = pendingFrameType;
                        int numLocal = pendingNumLocal;
                        Object[] locals = pendingLocals;
                        int numStack = pendingNumStack;
                        Object[] stack = pendingStack;
                        if (beforeReturn && type == Opcodes.F_FULL && !neededArgSlots.isEmpty()) {
                            int origLen = locals == null ? 0 : Math.min(locals.length, numLocal);
                            int needLen = 0;
                            for (Integer needed : neededArgSlots) {
                                Integer idx = argArrayIndex.get(needed);
                                if (idx != null && idx.intValue() + 1 > needLen) needLen = idx.intValue() + 1;
                            }
                            if (needLen > 0) {
                                Object[] adjusted = new Object[Math.max(origLen, needLen)];
                                for (int i = 0; i < adjusted.length; i++) {
                                    Object value = i < origLen && locals != null ? locals[i] : null;
                                    adjusted[i] = value == null ? Opcodes.TOP : value;
                                }
                                boolean changedLocals = false;
                                for (Integer needed : neededArgSlots) {
                                    Integer idx = argArrayIndex.get(needed);
                                    if (idx == null || idx.intValue() >= adjusted.length) continue;
                                    Object existing = idx.intValue() < origLen && locals != null
                                            ? locals[idx.intValue()] : null;
                                    if (existing == null || existing == Opcodes.TOP) {
                                        Object typed = argFrameType.get(needed);
                                        if (typed != null) {
                                            adjusted[idx.intValue()] = typed;
                                            changedLocals = true;
                                        }
                                    }
                                }
                                if (changedLocals) {
                                    type = Opcodes.F_FULL;
                                    numLocal = adjusted.length;
                                    locals = adjusted;
                                }
                            }
                        }
                        super.visitFrame(type, numLocal, locals, numStack, stack);
                    }

                    @Override
                    public void visitCode() {
                        super.visitCode();
                        for (HookSpec h : hooks) {
                            if (h.point != HookSpec.Point.ENTRY) continue;
                            if (h.cancelFunctionKey != null) emitDecision(h);
                            else if (RUNTIME_KEY.equals(h.notificationKey)) emit(h);
                            else emitOptionalNotification(h);
                        }
                        if (cleanup != null) super.visitLabel(body);
                    }

                    @Override
                    public void visitLabel(Label label) {
                        flushFrame(false);
                        super.visitLabel(label);
                    }

                    @Override
                    public void visitInsn(int opcode) {
                        boolean isReturn = opcode >= Opcodes.IRETURN && opcode <= Opcodes.RETURN;
                        flushFrame(isReturn);
                        if (isReturn) {
                            for (HookSpec h : hooks) {
                                if (h.point == HookSpec.Point.BEFORE_RETURN) emit(h);
                            }
                        }
                        super.visitInsn(opcode);
                    }

                    @Override
                    public void visitIntInsn(int opcode, int operand) {
                        flushFrame(false);
                        super.visitIntInsn(opcode, operand);
                    }

                    @Override
                    public void visitVarInsn(int opcode, int var) {
                        flushFrame(false);
                        super.visitVarInsn(opcode, var);
                    }

                    @Override
                    public void visitTypeInsn(int opcode, String type) {
                        flushFrame(false);
                        super.visitTypeInsn(opcode, type);
                    }

                    @Override
                    public void visitFieldInsn(int opcode, String owner, String fieldName, String descriptor) {
                        flushFrame(false);
                        super.visitFieldInsn(opcode, owner, fieldName, descriptor);
                    }

                    @Override
                    public void visitMethodInsn(int opcode, String owner, String methodName,
                                                String descriptor, boolean isInterface) {
                        flushFrame(false);
                        super.visitMethodInsn(opcode, owner, methodName, descriptor, isInterface);
                    }

                    @Override
                    public void visitInvokeDynamicInsn(String methodName, String descriptor,
                                                       org.objectweb.asm.Handle bootstrapMethodHandle,
                                                       Object... bootstrapMethodArguments) {
                        flushFrame(false);
                        super.visitInvokeDynamicInsn(methodName, descriptor, bootstrapMethodHandle,
                                bootstrapMethodArguments);
                    }

                    @Override
                    public void visitJumpInsn(int opcode, Label label) {
                        flushFrame(false);
                        super.visitJumpInsn(opcode, label);
                    }

                    @Override
                    public void visitLdcInsn(Object value) {
                        flushFrame(false);
                        // Keep the original world entry for camera setup. The hand profiler
                        // section precedes the hand depth clear in the 1.8.9 world pass.
                        if (world && "hand".equals(value)) {
                            loadProperty(RUNTIME_KEY);
                            super.visitTypeInsn(Opcodes.CHECKCAST, BICONSUMER);
                            super.visitLdcInsn("worldGeometry");
                            super.visitVarInsn(Opcodes.FLOAD, 2);
                            super.visitMethodInsn(Opcodes.INVOKESTATIC, "java/lang/Float", "valueOf",
                                    "(F)Ljava/lang/Float;", false);
                            super.visitMethodInsn(Opcodes.INVOKEINTERFACE, BICONSUMER, "accept",
                                    "(Ljava/lang/Object;Ljava/lang/Object;)V", true);
                        }
                        super.visitLdcInsn(value);
                    }

                    @Override
                    public void visitIincInsn(int var, int increment) {
                        flushFrame(false);
                        super.visitIincInsn(var, increment);
                    }

                    @Override
                    public void visitTableSwitchInsn(int min, int max, Label dflt, Label... labels) {
                        flushFrame(false);
                        super.visitTableSwitchInsn(min, max, dflt, labels);
                    }

                    @Override
                    public void visitLookupSwitchInsn(Label dflt, int[] keys, Label[] labels) {
                        flushFrame(false);
                        super.visitLookupSwitchInsn(dflt, keys, labels);
                    }

                    @Override
                    public void visitMultiANewArrayInsn(String descriptor, int numDimensions) {
                        flushFrame(false);
                        super.visitMultiANewArrayInsn(descriptor, numDimensions);
                    }

                    @Override
                    public void visitTryCatchBlock(Label start, Label end, Label handler, String type) {
                        flushFrame(false);
                        super.visitTryCatchBlock(start, end, handler, type);
                    }

                    @Override
                    public void visitMaxs(int maxStack, int maxLocals) {
                        flushFrame(false);
                        if (cleanup != null) {
                            // Last handler: preserve the host's catch clauses and rethrow
                            // the original failure left on the stack below the notification.
                            Label handler = new Label();
                            super.visitTryCatchBlock(body, handler, handler, null);
                            super.visitLabel(handler);
                            super.visitFrame(Opcodes.F_FULL, 2,
                                    new Object[]{Opcodes.TOP, "java/lang/Object"},
                                    1, new Object[]{"java/lang/Throwable"});
                            emit(cleanup);
                            super.visitInsn(Opcodes.ATHROW);
                        }
                        super.visitMaxs(maxStack, maxLocals);
                    }

                    @Override
                    public void visitEnd() {
                        flushFrame(false);
                        super.visitEnd();
                    }

                    private void loadProperty(String key) {
                        super.visitMethodInsn(Opcodes.INVOKESTATIC, "java/lang/System", "getProperties",
                                "()Ljava/util/Properties;", false);
                        emitKeyString(super.mv, key);
                        super.visitMethodInsn(Opcodes.INVOKEVIRTUAL, "java/util/Properties", "get",
                                "(Ljava/lang/Object;)Ljava/lang/Object;", false);
                    }

                    private void emit(HookSpec h) {
                        loadProperty(h.notificationKey);
                        emitAccept(h);
                    }

                    // Packet listeners may be absent throughout the connection. Guard only the
                    // injected entry call so exceptions from the original method still propagate.
                    private void emitOptionalNotification(HookSpec h) {
                        Label start = new Label();
                        Label end = new Label();
                        Label discard = new Label();
                        Label proceed = new Label();
                        super.visitTryCatchBlock(start, end, discard, "java/lang/Throwable");
                        super.visitLabel(start);
                        loadProperty(h.notificationKey);
                        super.visitInsn(Opcodes.DUP);
                        super.visitTypeInsn(Opcodes.INSTANCEOF, BICONSUMER);
                        super.visitJumpInsn(Opcodes.IFEQ, discard);
                        emitAccept(h);
                        super.visitLabel(end);
                        super.visitJumpInsn(Opcodes.GOTO, proceed);
                        // Both an unusable property and a caught Throwable leave one object.
                        super.visitLabel(discard);
                        super.visitFrame(Opcodes.F_SAME1, 0, null, 1, new Object[]{"java/lang/Object"});
                        super.visitInsn(Opcodes.POP);
                        super.visitLabel(proceed);
                        super.visitFrame(Opcodes.F_SAME, 0, null, 0, null);
                    }

                    private void emitAccept(HookSpec h) {
                        super.visitTypeInsn(Opcodes.CHECKCAST, BICONSUMER);
                        super.visitLdcInsn(h.hookName);
                        if (h.objectArgs.length > 0) {
                            super.visitVarInsn(Opcodes.ALOAD, h.objectArgs[0]);
                        } else {
                            super.visitInsn(Opcodes.ACONST_NULL);
                        }
                        super.visitMethodInsn(Opcodes.INVOKEINTERFACE, BICONSUMER, "accept",
                                "(Ljava/lang/Object;Ljava/lang/Object;)V", true);
                    }

                    private void emitDecision(HookSpec h) {
                        Label start = new Label();
                        Label end = new Label();
                        Label apply = new Label();
                        Label handler = new Label();
                        Label proceed = new Label();
                        super.visitTryCatchBlock(start, end, handler, "java/lang/Throwable");
                        super.visitLabel(start);
                        boolean side = HookSpec.EXPOSE_SIDE.equals(h.hookName);
                        String callback = side ? "java/util/function/BiPredicate" : FUNCTION;
                        loadProperty(h.cancelFunctionKey);
                        super.visitTypeInsn(Opcodes.CHECKCAST, callback);
                        super.visitInsn(Opcodes.DUP);
                        super.visitJumpInsn(Opcodes.IFNONNULL, apply);
                        super.visitInsn(Opcodes.POP);
                        super.visitJumpInsn(Opcodes.GOTO, proceed);
                        super.visitLabel(apply);
                        super.visitFrame(Opcodes.F_SAME1, 0, null, 1, new Object[]{callback});
                        if (h.objectArgs.length > 0) {
                            super.visitVarInsn(Opcodes.ALOAD, h.objectArgs[0]);
                        } else {
                            super.visitInsn(Opcodes.ACONST_NULL);
                        }
                        if (side) {
                            super.visitVarInsn(Opcodes.ALOAD, h.objectArgs[1]);
                            super.visitMethodInsn(Opcodes.INVOKEINTERFACE, callback, "test",
                                    "(Ljava/lang/Object;Ljava/lang/Object;)Z", true);
                        } else {
                            super.visitMethodInsn(Opcodes.INVOKEINTERFACE, FUNCTION, "apply",
                                    "(Ljava/lang/Object;)Ljava/lang/Object;", true);
                            super.visitFieldInsn(Opcodes.GETSTATIC, "java/lang/Boolean", "TRUE", "Ljava/lang/Boolean;");
                            super.visitInsn(Opcodes.SWAP);
                            super.visitMethodInsn(Opcodes.INVOKEVIRTUAL, "java/lang/Boolean", "equals",
                                    "(Ljava/lang/Object;)Z", false);
                        }
                        super.visitLabel(end);
                        super.visitJumpInsn(Opcodes.IFEQ, proceed);
                        if (h.descriptor.endsWith(")V")) {
                            super.visitInsn(Opcodes.RETURN);
                        } else {
                            super.visitInsn(side ? Opcodes.ICONST_1 : Opcodes.ICONST_0);
                            super.visitInsn(Opcodes.IRETURN);
                        }
                        super.visitLabel(handler);
                        super.visitFrame(Opcodes.F_SAME1, 0, null, 1, new Object[]{"java/lang/Throwable"});
                        super.visitInsn(Opcodes.POP);
                        // The continuation preserves the original entry locals and has an empty stack.
                        super.visitLabel(proceed);
                        super.visitFrame(Opcodes.F_SAME, 0, null, 0, null);
                    }
                };
            }
        };
        reader.accept(cv, 0);
        return changed[0] ? writer.toByteArray() : null;
    }

    private static void emitKeyString(MethodVisitor mv, String key) {
        mv.visitTypeInsn(Opcodes.NEW, "java/lang/StringBuilder");
        mv.visitInsn(Opcodes.DUP);
        mv.visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/StringBuilder", "<init>", "()V", false);
        for (int i = 0; i < key.length(); i++) {
            int c = key.charAt(i);
            if (c <= Byte.MAX_VALUE) mv.visitIntInsn(Opcodes.BIPUSH, c);
            else mv.visitIntInsn(Opcodes.SIPUSH, c);
            mv.visitMethodInsn(Opcodes.INVOKEVIRTUAL, "java/lang/StringBuilder", "append",
                    "(C)Ljava/lang/StringBuilder;", false);
        }
        mv.visitMethodInsn(Opcodes.INVOKEVIRTUAL, "java/lang/StringBuilder", "toString",
                "()Ljava/lang/String;", false);
    }

    /** Specs for a single class owner. */
    public static List<HookSpec> forOwner(List<HookSpec> all, String owner) {
        List<HookSpec> out = new ArrayList<HookSpec>();
        for (HookSpec s : all) if (s.owner.equals(owner)) out.add(s);
        return out.isEmpty() ? Collections.<HookSpec>emptyList() : out;
    }
}
