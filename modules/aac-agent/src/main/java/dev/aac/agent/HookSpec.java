package dev.aac.agent;

/**
 * One bytecode edit: when {@code methodName + descriptor} executes at {@code point}, dispatch
 * the hook inline. Argument loads are JVM local-variable slots loaded as objects (for the
 * receiver use slot 0). All hooks take {@code (Ljava/lang/Object;...)V} or
 * {@code (Ljava/lang/Object;...)Z} so no game types leak into the agent's signatures.
 */
public final class HookSpec {
    public enum Point { ENTRY, BEFORE_RETURN }

    public final String owner;       // internal class name, e.g. "net/minecraft/client/Minecraft"
    public final String methodName;  // runtime name, e.g. "runTick" / "s" / "func_71407_l"
    public final String descriptor;  // runtime descriptor, e.g. "()V"
    public final Point point;
    public final String hookName;    // logical hook name
    public final String hookDescriptor;
    public final int[] objectArgs;   // local variable slots to pass as Object
    public final boolean returnsBoolean; // hook produces a boolean decision (ENTRY only)
    /** Uses the isolated chat Function<String, Boolean> entry protocol. */
    public final boolean chatSend;
    /** Property holding the entry decision Function, or null for a BiConsumer notification. */
    public final String cancelFunctionKey;
    /** Property holding the BiConsumer, or null for a cancellation decision. */
    public final String notificationKey;

    public HookSpec(String owner, String methodName, String descriptor, Point point,
                    String hookName, String hookDescriptor, int[] objectArgs, boolean returnsBoolean) {
        this(owner, methodName, descriptor, point, hookName, hookDescriptor, objectArgs, returnsBoolean, null);
    }

    private HookSpec(String owner, String methodName, String descriptor, Point point,
                     String hookName, String hookDescriptor, int[] objectArgs, boolean returnsBoolean,
                     String cancelFunctionKey) {
        this.owner = owner;
        this.methodName = methodName;
        this.descriptor = descriptor;
        this.point = point;
        this.hookName = hookName;
        this.hookDescriptor = hookDescriptor;
        this.objectArgs = objectArgs == null ? new int[0] : objectArgs;
        this.returnsBoolean = returnsBoolean;
        this.cancelFunctionKey = cancelFunctionKey;
        this.notificationKey = cancelFunctionKey == null ? Hooks.notificationKey(hookName) : null;
        this.chatSend = Hooks.CHAT_KEY.equals(cancelFunctionKey);
    }

    public static HookSpec chatSend(String owner, String methodName) {
        return new HookSpec(owner, methodName, "(Ljava/lang/String;)V", Point.ENTRY,
                "chatSend", "(Ljava/lang/String;)Z", new int[]{1}, true, Hooks.CHAT_KEY);
    }

    public static HookSpec packetCancel(String owner, String methodName, String descriptor) {
        if (!descriptor.startsWith("(L") || !descriptor.endsWith(";)V")
                || descriptor.indexOf(';') != descriptor.length() - 3) {
            throw new IllegalArgumentException("Expected one packet argument and void return: " + descriptor);
        }
        return new HookSpec(owner, methodName, descriptor, Point.ENTRY,
                Hooks.PACKET_CANCEL, "(Ljava/lang/Object;)Z", new int[]{1}, true, Hooks.PACKET_CANCEL_KEY);
    }

    public static HookSpec chatReceive(String owner, String methodName, String descriptor) {
        if (!descriptor.startsWith("(L") || !descriptor.endsWith(")V")
                || descriptor.indexOf(';') != descriptor.length() - 3) {
            throw new IllegalArgumentException("Expected one chat packet argument and void return: " + descriptor);
        }
        return new HookSpec(owner, methodName, descriptor, Point.ENTRY,
                Hooks.CHAT_RECEIVE, "(Ljava/lang/Object;)Z", new int[]{1}, true, Hooks.CHAT_RECEIVE_KEY);
    }

    static final String EXPOSE_SIDE = "exposeBlockSide";

    static HookSpec exposeSide(String owner, String name, String descriptor) {
        return new HookSpec(owner, name, descriptor, Point.ENTRY,
                EXPOSE_SIDE, "(Ljava/lang/Object;Ljava/lang/Object;)Z", new int[]{1, 2}, true, Hooks.BLOCK_CANCEL_KEY);
    }

    public static HookSpec renderBlockCancel(String owner, String methodName, String descriptor) {
        if (!descriptor.startsWith("(L") || !descriptor.endsWith(")Z")) {
            throw new IllegalArgumentException("Expected a block state argument and boolean return: " + descriptor);
        }
        return new HookSpec(owner, methodName, descriptor, Point.ENTRY,
                Hooks.RENDER_BLOCK_CANCEL, "(Ljava/lang/Object;)Z", new int[]{1}, true, Hooks.BLOCK_CANCEL_KEY);
    }

    public static HookSpec env(String owner, String methodName, String descriptor, String hookName, int... slots) {
        return new HookSpec(owner, methodName, descriptor, Point.ENTRY, hookName, "(Ljava/lang/Object;)V", slots, false);
    }

    public static HookSpec ret(String owner, String methodName, String descriptor, String hookName, int... slots) {
        return new HookSpec(owner, methodName, descriptor, Point.BEFORE_RETURN, hookName, "(Ljava/lang/Object;)V", slots, false);
    }

    /** Cancels a no-argument void method when the function stored under {@code key} returns true. */
    public static HookSpec cancelFocus(String owner, String methodName, String key) {
        return new HookSpec(owner, methodName, "()V", Point.ENTRY, Hooks.FOCUS_CANCEL,
                "(Ljava/lang/Object;)Z", new int[0], true, key);
    }
}
