package net.saphyra.common.data.api.generation;

import com.google.common.hash.HashCode;
import com.google.common.hash.Hashing;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.data.CachedOutput;
import net.minecraft.data.DataProvider;
import net.saphyra.common.core.api.utilities.ModNamespace;

/** Stages Minecraft's canonical JSON bytes before checking ownership and delegating to CachedOutput. */
final class GenerationFiles {
    private record Content(byte[] bytes, HashCode cacheHash) {}

    private final Path output;
    private final Path manifest;
    private final Path journal;
    private final List<Path> manual;
    private final Map<Path, JsonElement> documents = new TreeMap<>();
    private final Set<Path> required = new TreeSet<>();
    private boolean frozen;
    private CompletableFuture<?> running;

    GenerationFiles(Path output, ModNamespace owner, Path[] manualRoots) {
        this.output = output;
        manifest = output.resolve(".cache/datavia-" + owner.value() + ".json");
        journal = manifest.resolveSibling(manifest.getFileName() + ".pending");
        Path root = output.toAbsolutePath().normalize();
        manual = Arrays.stream(manualRoots).map(path -> path.toAbsolutePath().normalize()).toList();
        for (Path input : manual) {
            if (input.startsWith(root) || root.startsWith(input)) {
                throw new IllegalArgumentException("Manual and generated roots overlap: " + input + " / " + root);
            }
        }
    }

    synchronized void add(Path path, JsonElement json) {
        if (frozen) throw new IllegalStateException("Data plan has already run");
        if (documents.putIfAbsent(path, json) != null) {
            throw new IllegalArgumentException("Duplicate generated resource: " + path);
        }
    }

    synchronized void require(Path path) {
        if (frozen) throw new IllegalStateException("Data plan has already run");
        required.add(path);
    }

    synchronized CompletableFuture<?> run(CachedOutput cache) {
        Objects.requireNonNull(cache);
        if (running != null && !running.isDone()) {
            return CompletableFuture.failedFuture(new IllegalStateException("Generation already in progress"));
        }
        frozen = true;
        Map<Path, Content> staged = new ConcurrentHashMap<>();
        CachedOutput buffer = (path, bytes, hash) -> staged.put(path, new Content(bytes, hash));
        var rendering = documents.entrySet().stream()
                .map(entry -> DataProvider.saveStable(buffer, entry.getValue(), entry.getKey()))
                .toArray(CompletableFuture[]::new);
        running = CompletableFuture.allOf(rendering).thenCompose(done -> write(cache, staged));
        return running;
    }

    private boolean supplied(Path path) {
        Path relative = output.relativize(path);
        return manual.stream().anyMatch(input -> Files.exists(input.resolve(relative)));
    }

    private CompletableFuture<?> write(CachedOutput cache, Map<Path, Content> staged) {
        try {
            var issues = new ArrayList<String>();
            for (Path path : required) {
                if (!documents.containsKey(path) && !supplied(path)) issues.add("Missing reference: " + path);
            }

            JsonObject previous = readOwnership(manifest);
            JsonObject pending = readOwnership(journal);
            JsonObject next = new JsonObject();
            for (Path path : documents.keySet()) {
                if (supplied(path)) issues.add("Manual resource conflict: " + path);
                String key = output.relativize(path).toString().replace('\\', '/');
                Content content = Objects.requireNonNull(staged.get(path), "Failed to render " + path);
                String digest = Hashing.sha256().hashBytes(content.bytes()).toString();
                next.addProperty(key, digest);
                if (Files.exists(path, LinkOption.NOFOLLOW_LINKS)) {
                    String actual = Hashing.sha256().hashBytes(Files.readAllBytes(path)).toString();
                    if (Files.isSymbolicLink(path) || !(matches(previous, key, actual) || matches(pending, key, actual))) {
                        issues.add("Untracked or modified output: " + path);
                    }
                }
            }
            if (!issues.isEmpty()) throw new IllegalStateException(String.join("\n", issues));

            // A retry can recognize files written before a prior process or disk failure.
            saveJournal(next);
            for (Path path : documents.keySet()) {
                Content content = staged.get(path);
                writeChecked(cache, path, content.bytes(), content.cacheHash());
            }
            return DataProvider.saveStable((path, bytes, hash) -> {
                writeChecked(cache, path, bytes, hash);
                try {
                    Files.deleteIfExists(journal);
                } catch (IOException failure) {
                    throw new UncheckedIOException("Cannot retire generation journal " + journal, failure);
                }
            }, next, manifest);
        } catch (IOException failure) {
            throw new UncheckedIOException("Cannot inspect generation output " + output, failure);
        }
    }

    private static JsonObject readOwnership(Path path) throws IOException {
        if (Files.isSymbolicLink(path)) throw new IOException("Unexpected ownership symlink: " + path);
        if (!Files.exists(path)) return new JsonObject();
        return JsonParser.parseString(Files.readString(path)).getAsJsonObject();
    }

    private static boolean matches(JsonObject hashes, String key, String digest) {
        return hashes.has(key) && hashes.get(key).getAsString().equals(digest);
    }

    private void saveJournal(JsonObject next) throws IOException {
        Files.createDirectories(journal.getParent());
        Path temporary = Files.createTempFile(journal.getParent(), "datavia-", ".tmp");
        try {
            Files.writeString(temporary, next.toString());
            Files.move(temporary, journal, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    // The vanilla JSON writer logs checked I/O errors. Propagate them to the owning Gradle task.
    private static void writeChecked(CachedOutput cache, Path path, byte[] bytes, HashCode hash) {
        try {
            cache.writeIfNeeded(path, bytes, hash);
        } catch (IOException failure) {
            throw new UncheckedIOException("Cannot generate " + path, failure);
        }
    }
}
