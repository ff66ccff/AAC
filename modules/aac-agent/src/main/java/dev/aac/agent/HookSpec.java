package dev.aac.agent;

/**
 * One bytecode edit: when {@code methodName + descriptor} executes at {@code point}, call
 * the static hook. Argument loads are JVM local-variable slots loaded as objects (for the
 * receiver use slot 0). All hooks take {@code (Ljava/lang/Object;...)V} or
 * {@code (Ljava/lang/Object;...)Z} so no game types leak into the agent's signatures.
 */
public final class HookSpec {
    public enum Point { ENTRY, BEFORE_RETURN }

    public final String owner;       // internal class name, e.g. "net/minecraft/client/Minecraft"
    public final String methodName;  // runtime name, e.g. "runTick" / "s" / "func_71407_l"
    public final String descriptor;  // runtime descriptor, e.g. "()V"
    public final Point point;
    public final String hookName;    // method on dev/aac/agent/Hooks
    public final String hookDescriptor;
    public final int[] objectArgs;   // local variable slots to pass as Object
    public final boolean returnsBoolean; // hook returns Z and original method should return it (ENTRY only)
    /** Uses the isolated aac.chat Function<String, Boolean> entry protocol. */
    public final boolean chatSend;

    public HookSpec(String owner, String methodName, String descriptor, Point point,
                    String hookName, String hookDescriptor, int[] objectArgs, boolean returnsBoolean) {
        this.owner = owner;
        this.methodName = methodName;
        this.descriptor = descriptor;
        this.point = point;
        this.hookName = hookName;
        this.hookDescriptor = hookDescriptor;
        this.objectArgs = objectArgs == null ? new int[0] : objectArgs;
        this.returnsBoolean = returnsBoolean;
        this.chatSend = false;
    }

    private HookSpec(String owner, String methodName, String descriptor) {
        this.owner = owner;
        this.methodName = methodName;
        this.descriptor = descriptor;
        this.point = Point.ENTRY;
        this.hookName = "chatSend";
        this.hookDescriptor = "(Ljava/lang/String;)Z";
        this.objectArgs = new int[]{1};
        this.returnsBoolean = true;
        this.chatSend = true;
    }

    public static HookSpec chatSend(String owner, String methodName) {
        return new HookSpec(owner, methodName, "(Ljava/lang/String;)V");
    }

    public static HookSpec env(String owner, String methodName, String descriptor, String hookName, int... slots) {
        return new HookSpec(owner, methodName, descriptor, Point.ENTRY, hookName, "(Ljava/lang/Object;)V", slots, false);
    }

    public static HookSpec ret(String owner, String methodName, String descriptor, String hookName, int... slots) {
        return new HookSpec(owner, methodName, descriptor, Point.BEFORE_RETURN, hookName, "(Ljava/lang/Object;)V", slots, false);
    }
}
