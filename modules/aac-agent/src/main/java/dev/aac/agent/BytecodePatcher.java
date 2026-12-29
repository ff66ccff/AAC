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
 * calls do not change the control flow or the stack map frames, so the existing frames of
 * the host class (which may have been produced by another obfuscator or Mixin) are kept
 * untouched. This is the least invasive way to edit classes of Lunar / CheatBreaker.
 */
public final class BytecodePatcher {
    private static final String HOOKS = "dev/aac/agent/Hooks";

    private BytecodePatcher() {}

    public static boolean isPatched(byte[] bytes) {
        if (bytes == null || bytes.length == 0) return false;
        // Marker scan: an already transformed class mentions the Hooks owner.
        int n = bytes.length - HOOKS.length();
        outer:
        for (int i = 0; i <= n; i++) {
            if (bytes[i] != 'd') continue;
            for (int j = 0; j < HOOKS.length(); j++) {
                if (bytes[i + j] != HOOKS.charAt(j)) continue outer;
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
        ClassWriter writer = new ClassWriter(reader, ClassWriter.COMPUTE_MAXS);
        final boolean[] changed = {false};
        final List<HookSpec> local = new ArrayList<>(specs);
        ClassVisitor cv = new ClassVisitor(Opcodes.ASM9, writer) {
            @Override
            public MethodVisitor visitMethod(int access, String name, String desc, String signature, String[] exceptions) {
                MethodVisitor mv = super.visitMethod(access, name, desc, signature, exceptions);
                List<HookSpec> mine = null;
                for (HookSpec s : local) {
                    if (s.methodName.equals(name) && (s.descriptor.equals(desc) || "*".equals(s.descriptor))) {
                        if (mine == null) mine = new ArrayList<>();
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
                        for (int slot : h.objectArgs) super.visitVarInsn(Opcodes.ALOAD, slot);
                        super.visitMethodInsn(Opcodes.INVOKESTATIC, HOOKS, h.hookName, h.hookDescriptor, false);
                    }
                };
            }
        };
        reader.accept(cv, 0);
        return changed[0] ? writer.toByteArray() : null;
    }

    /** Specs for a single class owner. */
    public static List<HookSpec> forOwner(List<HookSpec> all, String owner) {
        List<HookSpec> out = new ArrayList<>();
        for (HookSpec s : all) if (s.owner.equals(owner)) out.add(s);
        return out.isEmpty() ? Collections.<HookSpec>emptyList() : out;
    }
}
