package dev.totem.observer.runtime;

import dev.totem.observer.network.ObserverRemoteCursorPayloads;
import dev.totem.observer.network.ObserverRemoteCursorPayloads.Carried;
import dev.totem.observer.network.ObserverRemoteCursorPayloads.Layout;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class ObserverCursorLayoutTest {
    private static Layout chest(int width, int height) {
        return new Layout(width, height, true, (width - 176) / 2, (height - 168) / 2, false);
    }

    @Test void sameItemAcrossDifferentWindowSizes() {
        var layouts = new Layout[]{chest(640, 360), chest(960, 540), chest(480, 270),
                chest(427, 240), chest(854, 480), chest(640, 480)};
        for (Layout source : layouts) for (Layout destination : layouts) {
            for (int i = 0; i < 27; i++) {
                int x = 16 + i % 9 * 18;
                int y = 26 + i / 9 * 18;
                assertEquals(destination.left() + x, source.projectX(source.left() + x, destination));
                assertEquals(destination.top() + y, source.projectY(source.top() + y, destination));
            }
        }
    }

    @Test void recipeBookShiftAndFullCanvas() {
        var open = new Layout(640, 360, true, 309, 96, true);
        assertEquals(248, open.projectX(325, chest(640, 360)));
        assertEquals(408, open.projectX(325, chest(960, 540)));
        assertEquals(480, Layout.full(640, 360).projectX(320, Layout.full(960, 540)));
        assertNotEquals(chest(640, 360), open);
    }

    @Test void rejectMalformedGeometryAndPrivateItemData() {
        assertThrows(IllegalArgumentException.class, () -> Layout.full(4097, 400));
        assertThrows(IllegalArgumentException.class, () -> Layout.full(640, 0));
        assertThrows(IllegalArgumentException.class, () -> new Layout(320, 200, true, 320, 0, false));
        assertThrows(IllegalArgumentException.class, () -> new Layout(320, 200, false, 1, 0, false));
        assertThrows(IllegalArgumentException.class, () -> new Layout(320, 200, false, 0, 0, true));
        assertFalse(ObserverRemoteCursorPayloads.valid(1, Float.NaN, 0, 640, 360));
        assertFalse(ObserverRemoteCursorPayloads.valid(1, 640, 0, 640, 360));
        assertThrows(IllegalArgumentException.class, () -> new Carried("minecraft:stone", 100));
        assertThrows(IllegalArgumentException.class, () -> new Carried("minecraft:book{secret}", 1));
    }

    @Test void onlyCurrentlyOpenIdentityMatches() {
        UUID target = UUID.randomUUID();
        try {
            ObserverScreenSessions.update(target, true, "crafting", "player", 1);
            assertTrue(ObserverScreenSessions.matches(target, "crafting", "player", 1));
            assertFalse(ObserverScreenSessions.matches(target, "crafting", "table", 1));
            assertFalse(ObserverScreenSessions.matches(target, "crafting", "player", 2));
            assertFalse(ObserverScreenSessions.matches(UUID.randomUUID(), "crafting", "player", 1));
            ObserverScreenSessions.update(target, true, "nexus", "map", 7);
            ObserverScreenSessions.update(target, false, "crafting", "", 1);
            assertTrue(ObserverScreenSessions.matches(target, "nexus", "map", 7));
            assertFalse(ObserverScreenSessions.matches(target, "crafting", "player", 1));
            ObserverScreenSessions.update(target, false, "nexus", "", 7);
            assertFalse(ObserverScreenSessions.matches(target, "nexus", "map", 7));
        } finally {
            ObserverScreenSessions.clear(target);
        }
    }
}
