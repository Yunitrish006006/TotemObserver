package dev.totem.observer.network;

import java.util.Map;
import java.util.Set;
import java.util.function.IntPredicate;

/**
 * Frozen compatibility table for feature-specific transports that predate the generic
 * {@link ObserverOwnedScreenPayloads} provider transport.
 *
 * <p>Do not register new module-owned families here. New providers advertise their exact
 * {@code familyId + protocolVersion} through TotemCore and negotiate through
 * {@link ObserverOwnedProviderPolicy} / {@link ObserverOwnedScreenPayloads}. Entries in this
 * table exist only while their legacy compatibility paths remain supported.</p>
 */
public final class ObserverOwnedScreenProtocols {
    private static final Map<String, Integer> EXPECTED = Map.of(
            "remnant_backpack", 1,
            "automata_copper_golem", 2,
            "nexus", 7,
            "nexus_death_node_admin", 1,
            "locksmith_management", 1,
            "villagers_woodcutter", 1);
    private static final Map<String, Set<Integer>> COMPATIBLE = Map.of(
            "automata_copper_golem", Set.of(1, 2),
            "nexus", Set.of(3, 4, 5, 6, 7));

    private ObserverOwnedScreenProtocols() { }

    /** Legacy/synthetic fixture version. Real owned-screen relays use the provider-advertised snapshot version. */
    public static int expected(String familyId) {
        return EXPECTED.getOrDefault(familyId, 0);
    }

    public static Set<Integer> supported(String familyId) {
        int expected = expected(familyId);
        if (expected <= 0) return Set.of();
        return COMPATIBLE.getOrDefault(familyId, Set.of(expected));
    }

    public static boolean accepts(String familyId, int screenProtocol) {
        return screenProtocol > 0 && supported(familyId).contains(screenProtocol);
    }

    /** Returns whether an advertised provider matches any protocol accepted for this legacy family. */
    public static boolean advertisesSupported(String familyId, IntPredicate advertisesProtocol) {
        return supported(familyId).stream().anyMatch(advertisesProtocol::test);
    }
}
