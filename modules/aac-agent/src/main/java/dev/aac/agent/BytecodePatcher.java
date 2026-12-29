package dev.aac.agent;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Applies {@link HookSpec}s to a class file. Uses {@code COMPUTE_MAXS} only: the injected
 * code does not change the control flow or the stack map frames of existing methods, so the
 * existing frames of the host class (which may have been produced by another obfuscator or
 * Mixin) are kept untouched. No methods, fields or exception handlers are added, which keeps
 * the class legal for hot {@code retransformClasses} (HotSpot rejects schema changes there).
 *
 * <p>Class-loader independence: patched methods do not reference any AAC class. The hook call
 * is inlined as {@code ((BiConsumer) System.getProperties().get("aac.runtime")).accept(hook,
 * this)} using only JDK types visible to every class loader. This keeps hooks working when
 * the host uses a self-first class loader that hides or caches foreign classes (Lunar's
 * Genesis loader bakes classes). The agent always publishes a runtime (or a no-op) under
 * {@code aac.runtime} before any patched class can run.</p>
 */
public final class BytecodePatcher {
    /** Property key holding the dispatch target; also the patch marker in class files. */
    public static final String RUNTIME_KEY = "aac.runtime";
    public static final String CHAT_KEY = "aac.chat";
    private static final String BICONSUMER = "java/util/function/BiConsumer";
    private static final String FUNCTION = "java/util/function/Function";

    private BytecodePatcher() {}

    public static boolean isPatched(byte[] bytes) {
        if (bytes == null || bytes.length == 0) return false;
        return containsAscii(bytes, RUNTIME_KEY) || containsAscii(bytes, CHAT_KEY);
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
     * @return the rewritten class bytes, or {@code null} if no spec matched a method.
     */
    public static byte[] patch(byte[] bytes, List<HookSpec> specs) {
        if (bytes == null || bytes.length < 10) return null;
        final ClassReader reader;
        try {
            reader = new ClassReader(bytes);
        } catch (RuntimeException notAClass) {
            return null;
        }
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
                return new MethodVisitor(Opcodes.ASM9, mv) {
                    @Override
                    public void visitCode() {
                        super.visitCode();
                        for (HookSpec h : hooks) {
                            if (h.chatSend) emitChat(h);
                            else if (h.point == HookSpec.Point.ENTRY) emit(h);
                        }
                    }

                    @Override
                    public void visitInsn(int opcode) {
                        if (opcode >= Opcodes.IRETURN && opcode <= Opcodes.RETURN) {
                            for (HookSpec h : hooks) {
                                if (h.point == HookSpec.Point.BEFORE_RETURN) emit(h);
                            }
                        }
                        super.visitInsn(opcode);
                    }

                    private void emit(HookSpec h) {
                        super.visitMethodInsn(Opcodes.INVOKESTATIC, "java/lang/System", "getProperties",
                                "()Ljava/util/Properties;", false);
                        super.visitLdcInsn(RUNTIME_KEY);
                        super.visitMethodInsn(Opcodes.INVOKEVIRTUAL, "java/util/Properties", "get",
                                "(Ljava/lang/Object;)Ljava/lang/Object;", false);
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

                    private void emitChat(HookSpec h) {
                        org.objectweb.asm.Label start = new org.objectweb.asm.Label();
                        org.objectweb.asm.Label end = new org.objectweb.asm.Label();
                        org.objectweb.asm.Label handler = new org.objectweb.asm.Label();
                        org.objectweb.asm.Label proceed = new org.objectweb.asm.Label();
                        super.visitTryCatchBlock(start, end, handler, "java/lang/Throwable");
                        super.visitLabel(start);
                        super.visitMethodInsn(Opcodes.INVOKESTATIC, "java/lang/System", "getProperties",
                                "()Ljava/util/Properties;", false);
                        super.visitLdcInsn(CHAT_KEY);
                        super.visitMethodInsn(Opcodes.INVOKEVIRTUAL, "java/util/Properties", "get",
                                "(Ljava/lang/Object;)Ljava/lang/Object;", false);
                        super.visitTypeInsn(Opcodes.CHECKCAST, FUNCTION);
                        super.visitJumpInsn(Opcodes.IFNULL, proceed);
                        super.visitMethodInsn(Opcodes.INVOKESTATIC, "java/lang/System", "getProperties",
                                "()Ljava/util/Properties;", false);
                        super.visitLdcInsn(CHAT_KEY);
                        super.visitMethodInsn(Opcodes.INVOKEVIRTUAL, "java/util/Properties", "get",
                                "(Ljava/lang/Object;)Ljava/lang/Object;", false);
                        super.visitTypeInsn(Opcodes.CHECKCAST, FUNCTION);
                        super.visitVarInsn(Opcodes.ALOAD, h.objectArgs[0]);
                        super.visitMethodInsn(Opcodes.INVOKEINTERFACE, FUNCTION, "apply",
                                "(Ljava/lang/Object;)Ljava/lang/Object;", true);
                        super.visitFieldInsn(Opcodes.GETSTATIC, "java/lang/Boolean", "TRUE", "Ljava/lang/Boolean;");
                        super.visitInsn(Opcodes.SWAP);
                        super.visitMethodInsn(Opcodes.INVOKEVIRTUAL, "java/lang/Boolean", "equals",
                                "(Ljava/lang/Object;)Z", false);
                        super.visitLabel(end);
                        super.visitJumpInsn(Opcodes.IFEQ, proceed);
                        super.visitInsn(Opcodes.RETURN);
                        super.visitLabel(handler);
                        super.visitFrame(Opcodes.F_SAME1, 0, null, 1, new Object[]{"java/lang/Throwable"});
                        super.visitInsn(Opcodes.POP);
                        super.visitJumpInsn(Opcodes.GOTO, proceed);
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

    /** Specs for a single class owner. */
    public static List<HookSpec> forOwner(List<HookSpec> all, String owner) {
        List<HookSpec> out = new ArrayList<HookSpec>();
        for (HookSpec s : all) if (s.owner.equals(owner)) out.add(s);
        return out.isEmpty() ? Collections.<HookSpec>emptyList() : out;
    }
}
