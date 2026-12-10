package net.saphyra.common.diagnostics.api.debug;

import java.util.Objects;

/** Developer-facing outcome of one check. Specify a short, non-sensitive message in English. */
public record DiagnosticResult(Severity severity, String message) {
    public enum Severity { OK, WARNING, ERROR }

    public DiagnosticResult {
        Objects.requireNonNull(severity, "severity");
        if (Objects.requireNonNull(message, "message").isBlank()) {
            throw new IllegalArgumentException("Diagnostic message must not be blank");
        }
    }
}
