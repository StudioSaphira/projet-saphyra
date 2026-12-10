package net.saphyra.common.core.api.utilities;

import java.nio.file.Path;
import java.util.Objects;
import java.util.regex.Pattern;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FileUtil;

/** Converts resource identifiers into portable relative paths under a mod-owned namespace. */
public final class ResourcePaths {
    private static final Pattern WINDOWS_DEVICE = Pattern.compile("(?:con|prn|aux|nul|com[1-9]|lpt[1-9])(?:\\..*)?");

    private ResourcePaths() {}

    /**
     * Returns {@code namespace/path}. Rejects empty segments, dot segments, trailing dots and
     * reserved device names. The storage root and any symlinks in it must be controlled by the caller.
     */
    public static Path relative(Identifier id) {
        Objects.requireNonNull(id, "id");
        String namespace = id.getNamespace();
        checkSegment(namespace);
        Path relative = Path.of(namespace);
        for (String segment : id.getPath().split("/", -1)) {
            checkSegment(segment);
            relative = relative.resolve(segment);
        }
        return relative;
    }

    private static void checkSegment(String segment) {
        if (segment.isEmpty() || !FileUtil.isValidPathSegment(segment) || segment.endsWith(".")
                || WINDOWS_DEVICE.matcher(segment).matches()) {
            throw new IllegalArgumentException("Invalid storage path segment '" + segment + "'");
        }
    }
}
