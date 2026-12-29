import com.sun.tools.attach.VirtualMachine;

/** Loads a Java agent into an already running JVM. */
public final class Attach {
    private Attach() {
    }

    public static void main(String[] args) {
        int exitCode = run(args);
        System.exit(exitCode);
    }

    private static int run(String[] args) {
        if (args.length < 2 || args.length > 3) {
            System.err.println("usage: java -cp <build> Attach <pid> <agentJar> [args]");
            System.err.println("exit code: 2");
            return 2;
        }

        String pid = args[0];
        String agentJar = args[1];
        String agentArgs = args.length == 3 ? args[2] : null;
        VirtualMachine vm = null;
        try {
            System.out.println("attaching pid=" + pid + " jar=" + agentJar);
            vm = VirtualMachine.attach(pid);
            vm.loadAgent(agentJar, agentArgs);
            System.out.println("attach succeeded: pid=" + pid + " jar=" + agentJar);
            System.out.println("exit code: 0");
            return 0;
        } catch (Throwable t) {
            System.err.println("attach failed: " + t.getClass().getName() + ": " + t.getMessage());
            t.printStackTrace(System.err);
            System.err.println("exit code: 1");
            return 1;
        } finally {
            if (vm != null) {
                try {
                    vm.detach();
                } catch (Throwable t) {
                    System.err.println("warning: detach failed: " + t.getClass().getName() + ": " + t.getMessage());
                }
            }
        }
    }
}
