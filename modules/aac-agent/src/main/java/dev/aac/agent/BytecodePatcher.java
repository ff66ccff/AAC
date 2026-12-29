package dev.aac.agent;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Label;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Applies {@link HookSpec}s to a class file. Uses {@code COMPUTE_MAXS} only: the injected
 * calls do not change the control flow or the stack map frames of existing methods, so the
 * existing frames of the host class (which may have been produced by another obfuscator or
 * Mixin) are kept untouched. This is the least invasive way to edit classes of Lunar /
 * CheatBreaker.
 *
 * <p>Class-loader independence: patched methods do not reference any AAC class. Each patched
 * class receives one private synthetic static helper {@code aac$dispatch(String, Object)}
 * that reads the runtime object from {@code System.getProperties()} key {@code "aac.runtime"}
 * and calls it as a {@link java.util.function.BiConsumer} (a JDK type visible to every class
 * loader). This keeps hooks working even when the host uses a self-first class loader that
 * bakes or hides foreign classes (Lunar's Genesis loader caches transformed classes).</p>
 */
public final class BytecodePatcher {
    /** Name of the synthetic dispatcher added to every patched class; also the patch marker. */
    public static final String DISPATCH = "aac$dispatch";
    private static final String DISPATCH_DESC = "(Ljava/lang/String;Ljava/lang/Object;)V";
    private static final String RUNTIME_KEY = "aac.runtime";

    private BytecodePatcher() {}

    public static boolean isPatched(byte[] bytes) {
        if (bytes == null || bytes.length == 0) return false;
        return containsAscii(bytes, DISPATCH);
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
        final boolean[] helper = {false};
        final List<HookSpec> local = new ArrayList<HookSpec>(specs);
        ClassVisitor cv = new ClassVisitor(Opcodes.ASM9, writer) {
            private String owner;
            private boolean helperDeclared;

            @Override
            public void visit(int version, int access, String name, String signature, String superName, String[] interfaces) {
                this.owner = name;
                super.visit(version, access, name, signature, superName, interfaces);
            }

            @Override
            public MethodVisitor visitMethod(int access, String name, String desc, String signature, String[] exceptions) {
                if (DISPATCH.equals(name)) helperDeclared = true;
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
                            if (h.point == HookSpec.Point.ENTRY) emit(h);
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
                        helper[0] = true;
                        super.visitLdcInsn(h.hookName);
                        if (h.objectArgs.length > 0) {
                            super.visitVarInsn(Opcodes.ALOAD, h.objectArgs[0]);
                        } else {
                            super.visitInsn(Opcodes.ACONST_NULL);
                        }
                        super.visitMethodInsn(Opcodes.INVOKESTATIC, owner, DISPATCH, DISPATCH_DESC, false);
                    }
                };
            }

            @Override
            public void visitEnd() {
                if (helper[0] && !helperDeclared) {
                    emitDispatchHelper();
                }
                super.visitEnd();
            }

            /**
             * {@code private static synthetic void aac$dispatch(String hook, Object arg)}:
             * looks up the runtime object in the system properties and calls it as a
             * BiConsumer; any failure is swallowed so a hook can never break the game.
             */
            private void emitDispatchHelper() {
                MethodVisitor mv = super.visitMethod(
                        Opcodes.ACC_PRIVATE | Opcodes.ACC_STATIC | Opcodes.ACC_SYNTHETIC,
                        DISPATCH, DISPATCH_DESC, null, null);
                mv.visitCode();
                Label start = new Label();
                Label end = new Label();
                Label handler = new Label();
                mv.visitTryCatchBlock(start, end, handler, "java/lang/Throwable");
                mv.visitLabel(start);
                mv.visitMethodInsn(Opcodes.INVOKESTATIC, "java/lang/System", "getProperties", "()Ljava/util/Properties;", false);
                mv.visitLdcInsn(RUNTIME_KEY);
                mv.visitMethodInsn(Opcodes.INVOKEVIRTUAL, "java/util/Properties", "get", "(Ljava/lang/Object;)Ljava/lang/Object;", false);
                mv.visitTypeInsn(Opcodes.CHECKCAST, "java/util/function/BiConsumer");
                mv.visitVarInsn(Opcodes.ALOAD, 0);
                mv.visitVarInsn(Opcodes.ALOAD, 1);
                mv.visitMethodInsn(Opcodes.INVOKEINTERFACE, "java/util/function/BiConsumer", "accept",
                        "(Ljava/lang/Object;Ljava/lang/Object;)V", true);
                mv.visitLabel(end);
                mv.visitInsn(Opcodes.RETURN);
                mv.visitLabel(handler);
                mv.visitFrame(Opcodes.F_SAME1, 0, null, 1, new Object[]{"java/lang/Throwable"});
                mv.visitInsn(Opcodes.POP);
                mv.visitInsn(Opcodes.RETURN);
                mv.visitMaxs(0, 0);
                mv.visitEnd();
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
