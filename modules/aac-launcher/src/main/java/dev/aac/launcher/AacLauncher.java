package dev.aac.launcher;

import com.sun.tools.attach.AgentInitializationException;
import com.sun.tools.attach.AgentLoadException;
import com.sun.tools.attach.AttachNotSupportedException;
import com.sun.tools.attach.VirtualMachine;
import com.sun.tools.attach.VirtualMachineDescriptor;

import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/** Command line launcher for hot-attaching the AAC agent to a running JVM. */
public final class AacLauncher {
    private static final String VERSION = "0.1.0-SNAPSHOT";
    private static final String DEFAULT_AGENT_ARGS = "";

    private AacLauncher() {
    }

    public enum Command {
        LIST,
        ATTACH,
        AUTO,
        VERSION,
        HELP
    }

    /** Java 8 compatible parsed command value used by the launcher and its tests. */
    public static final class ParsedArgs {
        private final Command command;
        private final String pid;
        private final Path jar;
        private final String agentArgs;

        private ParsedArgs(Command command, String pid, Path jar, String agentArgs) {
            this.command = command;
            this.pid = pid;
            this.jar = jar;
            this.agentArgs = agentArgs;
        }

        public Command command() {
            return command;
        }

        public String pid() {
            return pid;
        }

        public Path jar() {
            return jar;
        }

        public String agentArgs() {
            return agentArgs;
        }

        public Command getCommand() {
            return command;
        }

        public String getPid() {
            return pid;
        }

        public Path getJar() {
            return jar;
        }

        public String getAgentArgs() {
            return agentArgs;
        }
    }

    public static ParsedArgs parse(String[] args) {
        if (args == null || args.length == 0) {
            return new ParsedArgs(Command.HELP, null, null, DEFAULT_AGENT_ARGS);
        }

        String command = args[0];
        if ("help".equals(command) || "--help".equals(command) || "-h".equals(command)) {
            requireLength(args, 1, "help does not accept arguments");
            return new ParsedArgs(Command.HELP, null, null, DEFAULT_AGENT_ARGS);
        }
        if ("list".equals(command)) {
            requireLength(args, 1, "list does not accept arguments");
            return new ParsedArgs(Command.LIST, null, null, DEFAULT_AGENT_ARGS);
        }
        if ("version".equals(command)) {
            requireLength(args, 1, "version does not accept arguments");
            return new ParsedArgs(Command.VERSION, null, null, DEFAULT_AGENT_ARGS);
        }
        if ("attach".equals(command)) {
            if (args.length < 2) {
                throw new IllegalArgumentException("attach requires <pid>");
            }
            validatePid(args[1]);
            ParsedOptions options = parseOptions(args, 2, true);
            return new ParsedArgs(Command.ATTACH, args[1], options.jar, options.agentArgs);
        }
        if ("auto".equals(command)) {
            ParsedOptions options = parseOptions(args, 1, false);
            return new ParsedArgs(Command.AUTO, null, options.jar, DEFAULT_AGENT_ARGS);
        }
        throw new IllegalArgumentException("unknown command: " + command);
    }

    public static void main(String[] args) {
        int exitCode = run(args, System.out, System.err);
        if (exitCode != 0) {
            System.exit(exitCode);
        }
    }

    public static int run(String[] args, java.io.PrintStream out, java.io.PrintStream err) {
        final ParsedArgs parsed;
        try {
            parsed = parse(args);
        } catch (IllegalArgumentException e) {
            err.println("error: " + e.getMessage());
            err.println(helpText());
            return 1;
        }

        switch (parsed.command()) {
            case HELP:
                out.println(helpText());
                return 0;
            case VERSION:
                out.println("AAC launcher " + VERSION);
                return 0;
            case LIST:
                return list(out, err);
            case ATTACH:
                return attach(parsed.pid(), parsed.jar(), parsed.agentArgs(), out, err);
            case AUTO:
                return auto(parsed.jar(), out, err);
            default:
                throw new AssertionError(parsed.command());
        }
    }

    private static int list(java.io.PrintStream out, java.io.PrintStream err) {
        final List<VirtualMachineDescriptor> descriptors;
        try {
            descriptors = sortedDescriptors(VirtualMachine.list());
        } catch (LinkageError e) {
            return unavailable(err, e);
        } catch (SecurityException e) {
            return unavailable(err, e);
        } catch (UnsupportedOperationException e) {
            return unavailable(err, e);
        }

        for (VirtualMachineDescriptor descriptor : descriptors) {
            String displayName = descriptor.displayName();
            out.print(descriptor.id());
            out.print('\t');
            out.print(displayName);
            if (ProcessClassifier.isLikelyMinecraft(displayName, displayName)) {
                out.print("\t[Minecraft candidate]");
            }
            out.println();
        }
        return 0;
    }

    private static int auto(Path explicitJar, java.io.PrintStream out, java.io.PrintStream err) {
        final List<VirtualMachineDescriptor> descriptors;
        try {
            descriptors = sortedDescriptors(VirtualMachine.list());
        } catch (LinkageError e) {
            return unavailable(err, e);
        } catch (SecurityException e) {
            return unavailable(err, e);
        } catch (UnsupportedOperationException e) {
            return unavailable(err, e);
        }

        List<VirtualMachineDescriptor> candidates = new ArrayList<VirtualMachineDescriptor>();
        for (VirtualMachineDescriptor descriptor : descriptors) {
            String displayName = descriptor.displayName();
            if (ProcessClassifier.isLikelyMinecraft(displayName, displayName)) {
                candidates.add(descriptor);
            }
        }
        if (candidates.size() != 1) {
            if (candidates.isEmpty()) {
                out.println("no likely Minecraft process found");
            } else {
                out.println("multiple likely Minecraft processes found:");
                for (VirtualMachineDescriptor candidate : candidates) {
                    out.println(candidate.id() + "\t" + candidate.displayName());
                }
            }
            return 5;
        }
        return attach(candidates.get(0).id(), explicitJar, DEFAULT_AGENT_ARGS, out, err);
    }

    private static int attach(String pid, Path explicitJar, String agentArgs,
                              java.io.PrintStream out, java.io.PrintStream err) {
        final List<VirtualMachineDescriptor> descriptors;
        try {
            descriptors = VirtualMachine.list();
        } catch (LinkageError e) {
            return unavailable(err, e);
        } catch (SecurityException e) {
            return unavailable(err, e);
        } catch (UnsupportedOperationException e) {
            return unavailable(err, e);
        }

        if (!containsPid(descriptors, pid)) {
            err.println("process not found: " + pid);
            return 2;
        }

        Path agentJar = AgentLocator.resolveAgentJar(launcherLocation(),
                System.getProperty("aac.agent.jar"), System.getenv("AAC_AGENT_JAR"), explicitJar);
        if (agentJar == null) {
            err.println("agent jar not found; use --jar, aac.agent.jar, or AAC_AGENT_JAR");
            return 4;
        }

        VirtualMachine vm = null;
        try {
            vm = VirtualMachine.attach(pid);
            try {
                vm.loadAgent(agentJar.toString(), agentArgs == null ? DEFAULT_AGENT_ARGS : agentArgs);
            } catch (AgentLoadException e) {
                // The agent's agentmain has already run (and logged to ~/.aac/logs/agent.log)
                // when loadAgent reports this; it means "return code non-zero", not failure.
                if (!alreadyInstalled()) throw e;
            }
            out.println("attached to " + pid + " -> " + agentJar + " (ok)");
            return 0;
        } catch (AttachNotSupportedException e) {
            err.println("attach failed for " + pid + ": " + message(e));
            return 3;
        } catch (AgentLoadException e) {
            err.println("attach failed for " + pid + ": " + message(e));
            return 3;
        } catch (AgentInitializationException e) {
            err.println("attach failed for " + pid + ": " + message(e));
            return 3;
        } catch (IOException e) {
            err.println("attach failed for " + pid + ": " + message(e));
            return 3;
        } catch (LinkageError e) {
            return unavailable(err, e);
        } catch (SecurityException e) {
            err.println("attach failed for " + pid + ": " + message(e));
            return 3;
        } finally {
            if (vm != null) {
                try {
                    vm.detach();
                } catch (IOException e) {
                    err.println("warning: detach failed for " + pid + ": " + message(e));
                }
            }
        }
    }

    private static List<VirtualMachineDescriptor> sortedDescriptors(List<VirtualMachineDescriptor> descriptors) {
        List<VirtualMachineDescriptor> sorted = new ArrayList<VirtualMachineDescriptor>(descriptors);
        Collections.sort(sorted, new Comparator<VirtualMachineDescriptor>() {
            @Override
            public int compare(VirtualMachineDescriptor left, VirtualMachineDescriptor right) {
                return left.id().compareTo(right.id());
            }
        });
        return sorted;
    }

    /** Recent agent log contains an install line younger than the attach attempt (2 s slack). */
    private static boolean alreadyInstalled() {
        java.io.File log = new java.io.File(System.getProperty("user.home", "."), ".aac/logs/agent.log");
        if (!log.isFile()) return false;
        long age = System.currentTimeMillis() - log.lastModified();
        return age >= 0 && age < 5000L;
    }

    private static boolean containsPid(List<VirtualMachineDescriptor> descriptors, String pid) {
        for (VirtualMachineDescriptor descriptor : descriptors) {
            if (pid.equals(descriptor.id())) {
                return true;
            }
        }
        return false;
    }

    private static int unavailable(java.io.PrintStream err, Throwable cause) {
        err.println("JDK attach API is unavailable; run this launcher with a full JDK: " + message(cause));
        return 3;
    }

    private static String message(Throwable throwable) {
        String message = throwable.getMessage();
        return message == null || message.isEmpty() ? throwable.getClass().getSimpleName() : message;
    }

    private static Path launcherLocation() {
        try {
            return Paths.get(AacLauncher.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        } catch (URISyntaxException | RuntimeException e) {
            return Paths.get(".").toAbsolutePath().normalize();
        }
    }

    private static ParsedOptions parseOptions(String[] args, int start, boolean allowAgentArgs) {
        Path jar = null;
        String agentArgs = DEFAULT_AGENT_ARGS;
        for (int index = start; index < args.length; index++) {
            String option = args[index];
            if ("--jar".equals(option)) {
                if (jar != null || index + 1 >= args.length) {
                    throw new IllegalArgumentException("--jar requires exactly one path");
                }
                jar = parsePath(args[++index], "--jar");
            } else if ("--agent-args".equals(option) && allowAgentArgs) {
                if (index + 1 >= args.length) {
                    throw new IllegalArgumentException("--agent-args requires a value");
                }
                agentArgs = args[++index];
            } else {
                throw new IllegalArgumentException("unknown option for " + args[0] + ": " + option);
            }
        }
        return new ParsedOptions(jar, agentArgs);
    }

    private static Path parsePath(String value, String option) {
        if (value == null || value.isEmpty()) {
            throw new IllegalArgumentException(option + " requires a path");
        }
        try {
            return Paths.get(value);
        } catch (RuntimeException e) {
            throw new IllegalArgumentException("invalid path for " + option + ": " + value, e);
        }
    }

    private static void validatePid(String pid) {
        try {
            if (pid == null || Long.parseLong(pid) <= 0) {
                throw new IllegalArgumentException("pid must be a positive integer");
            }
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("pid must be a positive integer: " + pid, e);
        }
    }

    private static void requireLength(String[] args, int expected, String message) {
        if (args.length != expected) {
            throw new IllegalArgumentException(message);
        }
    }

    private static String helpText() {
        return "Usage:\n"
                + "  aac-launcher list\n"
                + "  aac-launcher attach <pid> [--jar <path>] [--agent-args <s>]\n"
                + "  aac-launcher auto [--jar <path>]\n"
                + "  aac-launcher version\n"
                + "  aac-launcher help";
    }

    private static final class ParsedOptions {
        private final Path jar;
        private final String agentArgs;

        private ParsedOptions(Path jar, String agentArgs) {
            this.jar = jar;
            this.agentArgs = agentArgs;
        }
    }
}
