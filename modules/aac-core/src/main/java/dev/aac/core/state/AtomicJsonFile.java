package dev.aac.core.state;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;

/** Serializes complete read/modify/write transactions, including recovery, across AAC clients. */
final class AtomicJsonFile {
    interface Validator {
        // Bad data may be recovered. Unsupported formats and I/O failures must propagate.
        void check(Map<String, Object> root) throws IOException;
    }

    private final Path file;
    private final Path backup;
    private final Validator validator;

    AtomicJsonFile(Path path, Validator validator) {
        file = path.toAbsolutePath().normalize();
        backup = file.resolveSibling(file.getFileName() + ".bak");
        this.validator = validator;
    }

    Map<String, Object> read() throws IOException {
        if (Files.notExists(file) && Files.notExists(backup)) return null;
        return locked(() -> {
            Snapshot current = recover();
            return current == null ? null : current.root;
        });
    }

    void update(Consumer<Map<String, Object>> edit) throws IOException {
        locked(() -> {
            Snapshot current = recover();
            Map<String, Object> root = current == null ? new LinkedHashMap<>() : current.root;
            edit.accept(root);
            byte[] bytes = Json.stringify(root, true).getBytes(StandardCharsets.UTF_8);
            validate(bytes);
            if (current != null) {
                if (Arrays.equals(bytes, current.bytes)) return null;
                replace(backup, current.bytes);
            }
            replace(file, bytes);
            return null;
        });
    }

    boolean delete() throws IOException {
        return locked(() -> {
            boolean removed = Files.deleteIfExists(backup);
            return Files.deleteIfExists(file) || removed;
        });
    }

    private interface Operation<T> {
        T run() throws IOException;
    }

    private <T> T locked(Operation<T> operation) throws IOException {
        // File locks overlap within a JVM. Keep a stable sibling lock across file replacement.
        synchronized (AtomicJsonFile.class) {
            Files.createDirectories(file.getParent());
            Path lock = file.resolveSibling(file.getFileName() + ".lock");
            try (FileChannel channel = FileChannel.open(lock, StandardOpenOption.CREATE, StandardOpenOption.WRITE);
                 FileLock ignored = channel.lock()) {
                return operation.run();
            }
        }
    }

    private Snapshot recover() throws IOException {
        if (!Files.notExists(file)) {
            try {
                return validate(Files.readAllBytes(file));
            } catch (IllegalArgumentException invalid) {
                if (Files.notExists(backup)) throw invalid;
            }
        } else if (Files.notExists(backup)) {
            return null;
        }
        Snapshot previous = validate(Files.readAllBytes(backup));
        replace(file, previous.bytes);
        return previous;
    }

    static Map<String, Object> decode(byte[] bytes) {
        try {
            Object value = Json.parse(StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString());
            if (!(value instanceof Map)) throw new IllegalArgumentException("Expected a JSON object");
            return Json.asObject(value);
        } catch (CharacterCodingException e) {
            throw new IllegalArgumentException("Invalid UTF-8", e);
        }
    }

    private Snapshot validate(byte[] bytes) throws IOException {
        Map<String, Object> root = decode(bytes);
        validator.check(root);
        return new Snapshot(bytes, root);
    }

    private static final class Snapshot {
        final byte[] bytes;
        final Map<String, Object> root;

        Snapshot(byte[] bytes, Map<String, Object> root) {
            this.bytes = bytes;
            this.root = root;
        }
    }

    private static void replace(Path target, byte[] bytes) throws IOException {
        Path tmp = Files.createTempFile(target.getParent(), "aac-", ".tmp");
        try {
            try (FileChannel channel = FileChannel.open(tmp, StandardOpenOption.WRITE)) {
                ByteBuffer buffer = ByteBuffer.wrap(bytes);
                while (buffer.hasRemaining()) channel.write(buffer);
                channel.force(true);
            }
            // Fail closed if the filesystem cannot atomically replace an existing target.
            Files.move(tmp, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(tmp);
        }
    }
}
