package net.saphyra.common.diagnostics.api.debug;

import java.util.Collections;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.function.Supplier;
import net.minecraft.resources.Identifier;

/** Runs caller-selected probes synchronously on the caller's thread. No global collection or background work. */
public final class Diagnostics {
    private Diagnostics() {}

    /**
     * Executes each probe once in identifier order and returns an immutable snapshot. A runtime
     * exception becomes an ERROR naming its type; exception messages and stack traces are not exported.
     * JVM errors propagate. Call from the owning game thread for world-sensitive checks.
     */
    public static Map<Identifier, DiagnosticResult> inspect(Map<Identifier, ? extends Supplier<DiagnosticResult>> checks) {
        var results = new TreeMap<Identifier, DiagnosticResult>();
        new TreeMap<>(checks).forEach((id, probe) -> {
            DiagnosticResult result;
            try {
                result = Objects.requireNonNull(probe.get(), "Diagnostic returned null");
            } catch (RuntimeException failure) {
                result = new DiagnosticResult(DiagnosticResult.Severity.ERROR,
                        "Check failed with " + failure.getClass().getName());
            }
            results.put(id, result);
        });
        return Collections.unmodifiableMap(results);
    }
}
