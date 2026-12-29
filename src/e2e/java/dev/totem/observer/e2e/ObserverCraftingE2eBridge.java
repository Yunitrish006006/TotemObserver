package dev.totem.observer.e2e;

import dev.totem.observer.client.ObserverNativeCraftingScreenClient;
import dev.totem.observer.client.ObserverNativeScreenClient;
import dev.totem.observer.network.ObserverNativeScreenPayloads;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.CraftingScreen;
import dev.totem.core.api.v1.client.observer.ObserverReadOnlyScreen;

import java.lang.reflect.Field;
import java.nio.file.Files;

/**
 * Exercises native 3x3 crafting after the module-owned inventory, without
 * duplicating the rest of the world/HUD/generic/Stop lifecycle driver.
 */
public final class ObserverCraftingE2eBridge implements ClientModInitializer {
    private static final Class<?> CRAFTING = ObserverNativeCraftingScreenClient.class;
    private static final Class<?> GENERIC_CONTAINER = ObserverNativeScreenClient.class;
    private static final Class<?> DRIVER = ObserverE2eClient.class;

    private static String role;
    private static boolean targetProofWritten;
    private static boolean observerProofWritten;

    @Override
    public void onInitializeClient() {
        if (!Boolean.getBoolean("totem.observer.e2e.enabled")) {
            return;
        }
        role = System.getProperty("totem.observer.e2e.role", "").trim();
        ClientTickEvents.END_CLIENT_TICK.register(ObserverCraftingE2eBridge::tick);
    }

    private static void tick(Minecraft minecraft) {
        if ("target".equals(role)) {
            tickTarget(minecraft);
        } else if ("observer".equals(role)) {
            tickObserver(minecraft);
        }
    }

    private static void tickTarget(Minecraft minecraft) {
        if (targetProofWritten || !(minecraft.gui.screen() instanceof CraftingScreen)) {
            return;
        }
        if (!getBoolean(CRAFTING, "targetOpen") || getLong(CRAFTING, "nextTargetSequence") <= 0L) {
            return;
        }
        if (getBoolean(GENERIC_CONTAINER, "targetContainerOpen")) {
            fail("Generic container sender remained active while table_3x3 crafting semantics were negotiated");
            return;
        }
        targetProofWritten = true;
        ObserverE2eCommon.marker(
                "target-native-container-state-sent.txt",
                "Target sent table_3x3 crafting semantic state for real CraftingScreen; generic container sender stayed closed.\n"
        );
        ObserverE2eCommon.marker(
                "target-native-crafting-sender-priority-suppressed.txt",
                "Crafting sender won priority and suppressed the generic container sender.\n"
        );
    }

    private static void tickObserver(Minecraft minecraft) {
        if (observerProofWritten || !(minecraft.gui.screen() instanceof CraftingScreen)
                || !(minecraft.gui.screen() instanceof ObserverReadOnlyScreen)) {
            return;
        }
        if (!dev.totem.observer.client.ObserverOwnedScreenCoordinator.hasRemoteCursor()
                || !getBoolean(CRAFTING, "remoteOpen")
                || ObserverE2eSequenceEvidence.accepted(
                        ObserverNativeScreenPayloads.FAMILY_CRAFTING) <= 0L
                || getLong(CRAFTING, "extractedFrames") <= 0L) {
            return;
        }
        String variant = String.valueOf(getObject(CRAFTING, "remoteVariant"));
        int gridWidth = getInt(CRAFTING, "remoteGridWidth");
        int gridHeight = getInt(CRAFTING, "remoteGridHeight");
        int remoteSlotCount = getListSize(CRAFTING, "remoteSlots");
        int productionSlotCount = dev.totem.observer.client.ObserverVanillaSlotBoundary.count(
                ((CraftingScreen) minecraft.gui.screen()).getMenu());
        if (!"table_3x3".equals(variant) || gridWidth != 3 || gridHeight != 3
                || remoteSlotCount < 46 || remoteSlotCount != productionSlotCount) {
            fail("Unexpected table crafting semantic state: variant=" + variant
                    + " grid=" + gridWidth + "x" + gridHeight
                    + " remoteSlots=" + remoteSlotCount + " productionSlots=" + productionSlotCount);
            return;
        }
        if (getBoolean(GENERIC_CONTAINER, "remoteContainerOpen")) {
            fail("Observer received competing generic container state while rendering table_3x3 crafting semantics");
            return;
        }

        setBoolean(DRIVER, "observerContainerSeen", true);
        observerProofWritten = true;
        ObserverE2eCommon.marker(
                "observer-native-container-ok.txt",
                "Observer rendered table_3x3 table crafting semantics in the production CraftingScreen with "
                        + remoteSlotCount + " matching production Menu slots and no competing generic container mirror.\n"
        );
        ObserverE2eCommon.marker(
                "observer-native-crafting-mirror-priority-suppressed.txt",
                "Crafting mirror won priority and suppressed the generic container mirror.\n"
        );
    }

    private static void fail(String message) {
        if (!Files.isRegularFile(ObserverE2eCommon.resultsDir().resolve("failure-" + role + ".txt"))) {
            ObserverE2eCommon.fail(role, message);
        }
    }

    private static Field field(Class<?> owner, String name) {
        try {
            Field field = owner.getDeclaredField(name);
            field.setAccessible(true);
            return field;
        } catch (ReflectiveOperationException error) {
            throw new RuntimeException("Missing E2E field " + owner.getSimpleName() + "." + name, error);
        }
    }

    private static boolean getBoolean(Class<?> owner, String name) {
        try {
            return field(owner, name).getBoolean(null);
        } catch (IllegalAccessException error) {
            throw new RuntimeException(error);
        }
    }

    private static int getInt(Class<?> owner, String name) {
        try {
            return field(owner, name).getInt(null);
        } catch (IllegalAccessException error) {
            throw new RuntimeException(error);
        }
    }

    private static long getLong(Class<?> owner, String name) {
        try {
            return field(owner, name).getLong(null);
        } catch (IllegalAccessException error) {
            throw new RuntimeException(error);
        }
    }

    private static Object getObject(Class<?> owner, String name) {
        try {
            return field(owner, name).get(null);
        } catch (IllegalAccessException error) {
            throw new RuntimeException(error);
        }
    }

    private static int getListSize(Class<?> owner, String name) {
        Object value = getObject(owner, name);
        return value instanceof java.util.List<?> list ? list.size() : -1;
    }

    private static void setBoolean(Class<?> owner, String name, boolean value) {
        try {
            field(owner, name).setBoolean(null, value);
        } catch (IllegalAccessException error) {
            throw new RuntimeException(error);
        }
    }
}
