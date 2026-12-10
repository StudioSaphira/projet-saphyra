package net.saphyra.common.diagnostics.api.logging;

import net.minecraft.resources.Identifier;
import net.saphyra.common.core.api.utilities.ModNamespace;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/** Stable logger categories shared by both loaders. Filtering and formatting belong to Log4j. */
public final class SaphyraLog {

    private SaphyraLog() {}

    /** Returns the logger named after the owning mod. */
    public static Logger forMod(ModNamespace owner) {
        return LogManager.getLogger(owner.value());
    }

    /** Returns the logger named after a fully qualified subsystem, for example studio:network. */
    public static Logger forComponent(Identifier component) {
        return LogManager.getLogger(component.toString());
    }
}
