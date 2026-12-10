package net.saphyra.common.diagnostics.reports;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.time.Instant;
import java.util.Collections;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import net.minecraft.resources.Identifier;
import net.saphyra.common.diagnostics.api.debug.DiagnosticResult;

/** Immutable, timestamped diagnostic snapshot with a versioned JSON representation. */
public record DiagnosticReport(Instant capturedAt, Map<Identifier, DiagnosticResult> checks) {
    public DiagnosticReport {
        Objects.requireNonNull(capturedAt, "capturedAt");
        checks = Collections.unmodifiableMap(new TreeMap<>(Map.copyOf(checks)));
    }

    /** Creates a new JSON tree for export; the caller owns the destination and retention policy. */
    public JsonObject toJson() {
        var root = new JsonObject();
        root.addProperty("format_version", 1);
        root.addProperty("captured_at", capturedAt.toString());
        var entries = new JsonArray();
        checks.forEach((id, result) -> {
            var entry = new JsonObject();
            entry.addProperty("id", id.toString());
            entry.addProperty("severity", result.severity().name());
            entry.addProperty("message", result.message());
            entries.add(entry);
        });
        root.add("checks", entries);
        return root;
    }
}
