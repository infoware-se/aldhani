package se.infoware.domino.aldhani;

import java.io.IOException;
import java.nio.file.Path;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Last aldhani.json that parsed. A later save that does not parse keeps this one,
 * so the caller token stays valid while the file is broken.
 *
 * <p>NSFs created through Aldhani stay allowlisted across a config reload in this
 * process. A servlet restart reads {@code allowedNsf} from {@code aldhani.json} again.
 */
final class ActiveConfig {
    private static final ActiveConfig SHARED = new ActiveConfig();
    private volatile AldhaniConfig current;
    private final Set<String> created = new LinkedHashSet<>();

    static ActiveConfig shared() {
        return SHARED;
    }

    void remember(AldhaniConfig config) {
        current = config;
    }

    AldhaniConfig open(Path file) throws IOException {
        return open(() -> AldhaniConfig.load(file));
    }

    AldhaniConfig open(Loader loader) throws IOException {
        try {
            AldhaniConfig loaded = loader.load();
            current = loaded;
            return loaded;
        } catch (RuntimeException | IOException ex) {
            AldhaniConfig kept = current;
            if (kept != null) {
                return kept;
            }
            if (ex instanceof IOException io) {
                throw io;
            }
            throw ex;
        }
    }

    synchronized void applyCreated(AldhaniConfig config) {
        for (String path : created) {
            config.grantCreated(path);
        }
    }

    synchronized void rememberCreated(String path) {
        String normalized = AldhaniConfig.normalizeNsf(path);
        created.add(normalized);
        AldhaniConfig config = current;
        if (config != null) {
            config.grantCreated(normalized);
        }
    }

    @FunctionalInterface
    interface Loader {
        AldhaniConfig load() throws IOException;
    }
}
