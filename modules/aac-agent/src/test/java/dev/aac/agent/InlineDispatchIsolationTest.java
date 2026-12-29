package dev.aac.agent;

import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.FieldVisitor;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.ArrayList;

import static org.junit.jupiter.api.Assertions.*;

class InlineDispatchIsolationTest {
    private static final String OWNER = "test/InlineDispatchFixture";

    @Test
    void inlineDispatchReferencesOnlyJdkTypesAndPreservesFixture() throws Exception {
        byte[] originalBytes = fixtureBytes();
        byte[] originalSnapshot = originalBytes.clone();
        List<HookSpec> specs = Arrays.asList(
                HookSpec.chatSend(OWNER, "sendChatMessage"),
                HookSpec.env(OWNER, "accept", "(Ljava/lang/Object;)V", "fixtureEntry", 1));

        byte[] patched = BytecodePatcher.patch(originalBytes, specs);
        assertNotNull(patched);
        assertArrayEquals(originalSnapshot, originalBytes, "patch must not mutate its input");
        assertNotSame(originalBytes, patched);
        assertTrue(BytecodePatcher.isPatched(patched));

        // Every UTF8 constant-pool entry is present in the class-file byte sequence.
        assertFalse(new String(patched, StandardCharsets.ISO_8859_1).contains("dev/aac"));
        ReferenceScan scan = scanReferences(patched);
        assertTrue(scan.stringConstants.stream().noneMatch(value -> value.startsWith("aac.")), scan.stringConstants.toString());
        assertTrue(scan.classNames.stream().noneMatch(n -> n.startsWith("dev/aac")), scan.classNames.toString());
        assertTrue(scan.memberOwners.stream().noneMatch(n -> n.startsWith("dev/aac")), scan.memberOwners.toString());
        assertTrue(scan.descriptors.stream().noneMatch(n -> n.contains("dev/aac")), scan.descriptors.toString());

        assertEquals(2, scan.fieldReads.getOrDefault("calls", 0));
        assertEquals(2, scan.fieldWrites.getOrDefault("calls", 0));
        assertTrue(scan.methodCalls.contains("java/lang/Object.<init>()V"));

        // The patcher is deterministic for repeated patches of the same original bytes/spec.
        byte[] repeated = BytecodePatcher.patch(originalBytes, specs);
        assertArrayEquals(patched, repeated);
        assertArrayEquals(originalSnapshot, originalBytes, "repeated patch must not mutate its input");

        final List<String> dispatches = new ArrayList<String>();
        Object previous = System.getProperties().get(BytecodePatcher.RUNTIME_KEY);
        try {
            ClassLoader loader = new ClassLoader(null) {
                @Override
                protected Class<?> findClass(String name) throws ClassNotFoundException {
                    if ((OWNER.replace('/', '.')).equals(name)) return defineClass(name, patched, 0, patched.length);
                    throw new ClassNotFoundException(name);
                }
            };
            Class<?> fixture = Class.forName(OWNER.replace('/', '.'), true, loader);
            Object instance = fixture.getDeclaredConstructor().newInstance();
            System.getProperties().put(BytecodePatcher.RUNTIME_KEY,
                    (java.util.function.BiConsumer<Object, Object>) (name, arg) -> dispatches.add(name + ":" + (arg == null ? "null" : arg.getClass().getName())));
            fixture.getMethod("sendChatMessage", String.class).invoke(instance, "hello");
            Object payload = new Object();
            fixture.getMethod("accept", Object.class).invoke(instance, payload);

            assertEquals(Arrays.asList("fixtureEntry:" + payload.getClass().getName()), dispatches);
            assertEquals(2, fixture.getField("calls").getInt(null), "both original method bodies must still run");
        } finally {
            if (previous == null) System.getProperties().remove(BytecodePatcher.RUNTIME_KEY);
            else System.getProperties().put(BytecodePatcher.RUNTIME_KEY, previous);
        }
    }

    private static ReferenceScan scanReferences(byte[] bytes) {
        final ReferenceScan scan = new ReferenceScan();
        new ClassReader(bytes).accept(new ClassVisitor(Opcodes.ASM9) {
            @Override
            public void visit(int version, int access, String name, String signature, String superName, String[] interfaces) {
                scan.addClass(name);
                scan.addClass(superName);
                if (interfaces != null) for (String itf : interfaces) scan.addClass(itf);
                scan.addDescriptor(signature);
            }

            @Override
            public FieldVisitor visitField(int access, String name, String descriptor, String signature, Object value) {
                scan.addDescriptor(descriptor);
                scan.addDescriptor(signature);
                return null;
            }

            @Override
            public MethodVisitor visitMethod(int access, String name, String descriptor, String signature, String[] exceptions) {
                scan.addDescriptor(descriptor);
                scan.addDescriptor(signature);
                if (exceptions != null) for (String exception : exceptions) scan.addClass(exception);
                return new MethodVisitor(Opcodes.ASM9) {
                    @Override public void visitTypeInsn(int opcode, String type) { scan.addClass(type); }
                    @Override public void visitFieldInsn(int opcode, String owner, String fieldName, String desc) {
                        scan.addClass(owner); scan.memberOwners.add(owner); scan.addDescriptor(desc);
                        if (opcode == Opcodes.GETFIELD || opcode == Opcodes.GETSTATIC) scan.fieldReads.merge(fieldName, 1, Integer::sum);
                        if (opcode == Opcodes.PUTFIELD || opcode == Opcodes.PUTSTATIC) scan.fieldWrites.merge(fieldName, 1, Integer::sum);
                    }
                    @Override public void visitMethodInsn(int opcode, String owner, String methodName, String desc, boolean itf) {
                        scan.addClass(owner); scan.memberOwners.add(owner); scan.addDescriptor(desc); scan.methodCalls.add(owner + "." + methodName + desc);
                    }
                    @Override public void visitLdcInsn(Object value) {
                        if (value instanceof String) scan.stringConstants.add((String) value);
                        if (value instanceof Type) scan.addDescriptor(((Type) value).getDescriptor());
                    }
                };
            }
        }, 0);
        return scan;
    }

    private static byte[] fixtureBytes() {
        org.objectweb.asm.ClassWriter cw = new org.objectweb.asm.ClassWriter(0);
        cw.visit(Opcodes.V1_8, Opcodes.ACC_PUBLIC, OWNER, null, "java/lang/Object", null);
        cw.visitField(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "calls", "I", null, null).visitEnd();
        MethodVisitor ctor = cw.visitMethod(Opcodes.ACC_PUBLIC, "<init>", "()V", null, null);
        ctor.visitCode();
        ctor.visitVarInsn(Opcodes.ALOAD, 0);
        ctor.visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/Object", "<init>", "()V", false);
        ctor.visitInsn(Opcodes.RETURN);
        ctor.visitMaxs(1, 1);
        ctor.visitEnd();
        addCounterMethod(cw, "sendChatMessage", "(Ljava/lang/String;)V", 2);
        addCounterMethod(cw, "accept", "(Ljava/lang/Object;)V", 2);
        cw.visitEnd();
        return cw.toByteArray();
    }

    private static void addCounterMethod(org.objectweb.asm.ClassWriter cw, String name, String desc, int locals) {
        MethodVisitor mv = cw.visitMethod(Opcodes.ACC_PUBLIC, name, desc, null, null);
        mv.visitCode();
        mv.visitFieldInsn(Opcodes.GETSTATIC, OWNER, "calls", "I");
        mv.visitInsn(Opcodes.ICONST_1);
        mv.visitInsn(Opcodes.IADD);
        mv.visitFieldInsn(Opcodes.PUTSTATIC, OWNER, "calls", "I");
        mv.visitInsn(Opcodes.RETURN);
        mv.visitMaxs(2, locals);
        mv.visitEnd();
    }

    private static final class ReferenceScan {
        final List<String> classNames = new ArrayList<String>();
        final List<String> memberOwners = new ArrayList<String>();
        final List<String> descriptors = new ArrayList<String>();
        final List<String> methodCalls = new ArrayList<String>();
        final List<String> stringConstants = new ArrayList<String>();
        final java.util.Map<String, Integer> fieldReads = new java.util.HashMap<String, Integer>();
        final java.util.Map<String, Integer> fieldWrites = new java.util.HashMap<String, Integer>();

        void addClass(String name) { if (name != null) classNames.add(name); }
        void addDescriptor(String value) { if (value != null) descriptors.add(value); }
    }
}
