package net.saphyra.common.diagnostics.reports;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.resources.Identifier;
import net.saphyra.common.core.api.utilities.ModNamespace;
import net.saphyra.common.diagnostics.api.debug.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class DiagnosticReportTest {
    @Test void failingProbeDoesNotHideHealthyProbeOrExportExceptionDetails() {
        var ns = new ModNamespace("sample");
        Map<Identifier, Supplier<DiagnosticResult>> probes = new HashMap<>();
        probes.put(ns.id("b"), () -> new DiagnosticResult(DiagnosticResult.Severity.OK, "Available"));
        probes.put(ns.id("a"), () -> { throw new IllegalStateException("private data"); });
        var snapshot = Diagnostics.inspect(probes);
        var report = new DiagnosticReport(Instant.EPOCH, snapshot);
        var json = report.toJson();
        assertEquals(1, json.get("format_version").getAsInt());
        assertEquals("sample:a", json.getAsJsonArray("checks").get(0).getAsJsonObject().get("id").getAsString());
        assertEquals(DiagnosticResult.Severity.ERROR, snapshot.get(ns.id("a")).severity());
        assertFalse(json.toString().contains("private data"));
        assertEquals(2, json.getAsJsonArray("checks").size());
        json.remove("checks");
        assertTrue(report.toJson().has("checks"));
    }
}
