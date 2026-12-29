package dev.aac.mapping;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Name table for one (version, namespace) pair: MCP names in, JVM runtime names out.
 * The table is a plain text TSV so new versions can be added without code changes.
 */
public final class MappingTable {
    private final Map<String, String> classes = new LinkedHashMap<>();
    private final Map<String, String> reverseClasses = new HashMap<>();
    private final Map<String, String[]> hierarchy = new HashMap<>();
    private final Map<String, Map<String, String>> fields = new HashMap<>();
    private final Map<String, Map<String, String>> methods = new HashMap<>();

    public void addClass(String named, String runtime) {
        classes.put(named, runtime);
        reverseClasses.put(runtime, named);
    }

    public void addHierarchy(String named, String superName, String[] interfaces) {
        hierarchy.put(named, new String[]{superName, String.join(",", interfaces)});
    }

    public void addField(String owner, String mcpName, String runtimeName) {
        fields.computeIfAbsent(owner, k -> new HashMap<>()).put(mcpName, runtimeName);
    }

    public void addMethod(String owner, String mcpName, String namedDesc, String runtimeName) {
        methods.computeIfAbsent(owner, k -> new HashMap<>()).put(mcpName + namedDesc, runtimeName);
    }

    public String className(String namedInternal) {
        return classes.get(namedInternal);
    }

    public String namedClassName(String runtimeInternal) {
        return reverseClasses.get(runtimeInternal);
    }

    public int size() { return classes.size(); }

    /**
     * Resolve a method name declared on {@code owner} (or inherited). {@code namedDesc} is the
     * JVM descriptor written in MCP type names (as produced by the mapping generator).
     */
    public String methodName(String owner, String mcpName, String namedDesc) {
        String key = mcpName + namedDesc;
        for (String type : hierarchyOf(owner)) {
            Map<String, String> m = methods.get(type);
            if (m != null) {
                String n = m.get(key);
                if (n != null) return n;
            }
        }
        return null;
    }

    public String fieldName(String owner, String mcpName) {
        for (String type : hierarchyOf(owner)) {
            Map<String, String> f = fields.get(type);
            if (f != null) {
                String n = f.get(mcpName);
                if (n != null) return n;
            }
        }
        return null;
    }

    /** Owner first, then super-classes and interfaces breadth-first. */
    private List<String> hierarchyOf(String owner) {
        List<String> out = new ArrayList<>();
        out.add(owner);
        for (int i = 0; i < out.size(); i++) {
            String[] h = hierarchy.get(out.get(i));
            if (h == null) continue;
            if (h[0] != null && !h[0].isEmpty() && !out.contains(h[0])) out.add(h[0]);
            if (!h[1].isEmpty()) {
                for (String itf : h[1].split(",")) {
                    if (!itf.isEmpty() && !out.contains(itf)) out.add(itf);
                }
            }
        }
        return out;
    }

    public Map<String, String> classesView() { return Collections.unmodifiableMap(classes); }

    /** All method declarations for inspection/testing. */
    public Map<String, Map<String, String>> methodsView() { return Collections.unmodifiableMap(methods); }

    public Map<String, Map<String, String>> fieldsView() { return Collections.unmodifiableMap(fields); }
}
