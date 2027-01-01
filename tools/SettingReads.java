/* JDK 21 source launcher helper for audit_settings.py. No class files or annotation processors. */
import com.sun.source.tree.*;
import com.sun.source.util.*;
import javax.lang.model.element.*;
import javax.tools.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

public final class SettingReads extends TreePathScanner<Void, Void> {
    private static final String MODULES = "dev.aac.core.modules.";
    private static final String SETTING = "dev.aac.core.state.Setting";
    private static final Set<String> HOOKS = Set.of("onEnable()", "onDisable()", "onTick(dev.aac.core.game.GameApi)",
            "onWorldJoin(dev.aac.core.game.GameApi)", "onWorldLeave(dev.aac.core.game.GameApi)",
            "onAttack(dev.aac.core.game.GameApi)", "onDamage(dev.aac.core.game.GameApi)");
    private final Trees trees;
    private final Map<Element, String> fields = new HashMap<>();
    private ExecutableElement method;
    private boolean visibility;

    private SettingReads(JavacTask task) {
        trees = Trees.instance(task);
    }

    private static void emit(String... columns) {
        System.out.println(String.join("\t", columns));
    }

    private String location() {
        CompilationUnitTree unit = getCurrentPath().getCompilationUnit();
        long offset = trees.getSourcePositions().getStartPosition(unit, getCurrentPath().getLeaf());
        Path file = Path.of("").toAbsolutePath().relativize(Path.of(unit.getSourceFile().toUri()));
        return file.toString().replace('\\', '/') + ":" + unit.getLineMap().getLineNumber(offset);
    }

    private static String signature(ExecutableElement m) {
        return m.getEnclosingElement() + "#" + m;
    }

    private static boolean module(String owner) {
        return owner.startsWith(MODULES) && owner.endsWith("Module");
    }

    @Override public Void visitMethod(MethodTree tree, Void unused) {
        var outer = method;
        method = (ExecutableElement) trees.getElement(getCurrentPath());
        String owner = method.getEnclosingElement().toString();
        if (module(owner) && HOOKS.contains(method.toString())) emit("hook", signature(method), location());
        super.visitMethod(tree, unused);
        method = outer;
        return null;
    }

    @Override public Void visitReturn(ReturnTree tree, Void unused) {
        if (method != null && method.getSimpleName().contentEquals("id")
                && module(method.getEnclosingElement().toString())
                && tree.getExpression() instanceof LiteralTree id) {
            emit("module", method.getEnclosingElement().toString(), id.getValue().toString());
        }
        return super.visitReturn(tree, unused);
    }

    @Override public Void visitNewClass(NewClassTree tree, Void unused) {
        if (method != null && signature(method).equals(MODULES + "Modules#createAll()")) {
            String owner = trees.getElement(getCurrentPath()).getEnclosingElement().toString();
            if (module(owner)) emit("registered", owner);
        }
        call();
        return super.visitNewClass(tree, unused);
    }

    private void declaration(MethodInvocationTree tree) {
        TreePath path = getCurrentPath();
        while (path.getLeaf().getKind() != Tree.Kind.CLASS) {
            Tree node = path.getLeaf();
            if (node instanceof MethodInvocationTree invocation
                    && trees.getElement(path).getSimpleName().contentEquals("add")) {
                if (!(tree.getArguments().get(0) instanceof LiteralTree literal)) {
                    throw new IllegalArgumentException("Nonliteral setting ID at " + location());
                }
                String id = (String) literal.getValue();
                TreePath parent = path.getParentPath();
                if (parent.getLeaf() instanceof VariableTree) fields.put(trees.getElement(parent), id);
                if (parent.getLeaf() instanceof AssignmentTree a) {
                    fields.put(trees.getElement(new TreePath(parent, a.getVariable())), id);
                }
                while (!(path.getLeaf() instanceof ClassTree)) path = path.getParentPath();
                emit("setting", trees.getElement(path).toString(), id, location());
                return;
            }
            path = path.getParentPath();
        }
    }

    private void read(String owner, String id) {
        emit(visibility ? "visibility" : "read", owner, id,
                method == null ? "<initializer>" : signature(method), location());
    }

    private void lookup(String owner, ExpressionTree key) {
        if (key instanceof LiteralTree literal) read(owner, (String) literal.getValue());
        else if (key instanceof ConditionalExpressionTree choice) {
            lookup(owner, choice.getTrueExpression());
            lookup(owner, choice.getFalseExpression());
        } else throw new IllegalArgumentException("Dynamic setting ID at " + location());
    }

    private void valueRead(MemberSelectTree select) {
        TreePath receiver = new TreePath(new TreePath(getCurrentPath(), select), select.getExpression());
        Element field = trees.getElement(receiver);
        if (fields.containsKey(field)) {
            read(field.getEnclosingElement().toString(), fields.get(field));
        } else if (receiver.getLeaf() instanceof MethodInvocationTree get
                && field.getSimpleName().contentEquals("setting")) {
            String owner = method == null ? "" : method.getEnclosingElement().toString();
            if (get.getMethodSelect() instanceof MemberSelectTree access) {
                var target = new TreePath(new TreePath(receiver, access), access.getExpression());
                owner = trees.getTypeMirror(target).toString();
            }
            lookup(owner, get.getArguments().get(0));
        }
    }

    private void call() {
        if (method == null || visibility) return;
        var target = (ExecutableElement) trees.getElement(getCurrentPath());
        if (target == null) return;
        String owner = target.getEnclosingElement().toString();
        if (module(owner) || owner.startsWith("dev.aac.game.")) {
            emit("call", signature(target), signature(method), location());
        }
    }

    @Override public Void visitMemberReference(MemberReferenceTree tree, Void unused) {
        call();
        return super.visitMemberReference(tree, unused);
    }

    @Override public Void visitMethodInvocation(MethodInvocationTree tree, Void unused) {
        var target = (ExecutableElement) trees.getElement(getCurrentPath());
        boolean previous = visibility;
        if (target.getEnclosingElement().toString().equals(SETTING)) {
            String name = target.getSimpleName().toString();
            if (target.getModifiers().contains(Modifier.STATIC)) declaration(tree);
            else if (name.equals("visibleWhen")) visibility = true;
            else if (name.startsWith("as") && tree.getMethodSelect() instanceof MemberSelectTree select) {
                valueRead(select);
            }
        } else call();
        super.visitMethodInvocation(tree, unused);
        visibility = previous;
        return null;
    }

    public static void main(String[] args) throws Exception {
        JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        var diagnostics = new DiagnosticCollector<JavaFileObject>();
        try (var manager = compiler.getStandardFileManager(diagnostics, Locale.ROOT, StandardCharsets.UTF_8)) {
            List<Path> files = new ArrayList<>();
            for (String dir : args) {
                try (var paths = Files.walk(Path.of(dir))) {
                    paths.filter(p -> p.toString().endsWith(".java")).sorted().forEach(files::add);
                }
            }
            var task = (JavacTask) compiler.getTask(null, manager, diagnostics,
                    List.of("-proc:none", "--release", "8"), null, manager.getJavaFileObjectsFromPaths(files));
            var units = task.parse();
            task.analyze();
            for (var d : diagnostics.getDiagnostics()) {
                if (d.getKind() == Diagnostic.Kind.ERROR) {
                    throw new IllegalStateException(d.getCode() + " at " + d.getSource().getName() + ":" + d.getLineNumber());
                }
            }
            var scanner = new SettingReads(task);
            for (var unit : units) scanner.scan(unit, null);
        }
    }
}
