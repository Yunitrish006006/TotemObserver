package dev.totem.observer.runtime;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** One current screen per observed target, updated only after the owning relay validates a snapshot. */
final class ObserverScreenSessions {
    record Identity(String family, String variant, int protocol) {}

    private static final Map<UUID, Identity> OPEN = new HashMap<>();

    private ObserverScreenSessions() {}

    static void update(UUID target, boolean open, String family, String variant, int protocol) {
        if (open) {
            OPEN.put(target, new Identity(family, variant, protocol));
        } else {
            // A late close from a different adapter must not discard the new screen.
            OPEN.computeIfPresent(target, (id, current) -> current.family.equals(family) ? null : current);
        }
    }

    static boolean matches(UUID target, String family, String variant, int protocol) {
        return new Identity(family, variant, protocol).equals(OPEN.get(target));
    }

    static void clear(UUID target) {
        OPEN.remove(target);
    }
}
