package dev.totem.observer.client;

import dev.totem.core.api.v1.client.observer.ObserverScreenProvider;
import dev.totem.core.api.v1.client.observer.ObserverScreenSnapshot;
import dev.totem.observer.network.*;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.item.ItemStack;
import dev.totem.observer.network.ObserverRemoteCursorPayloads.Carried;
import dev.totem.observer.network.ObserverRemoteCursorPayloads.Layout;

import java.util.Map;
import java.util.Comparator;
import java.util.UUID;
import java.util.HashMap;

/** Generic target capture and observer dispatch for owning-module providers. */
public final class ObserverOwnedScreenTransportClient {
    private static final long SNAPSHOT_INTERVAL_NANOS = 100_000_000L;
    private static long sequence;
    private static long lastSnapshotNanos;
    private static String targetFamily = "";
    private static String targetVariant = "";
    private static int targetProtocol;
    private static String observerFamily = "";
    private static long cursorSequence;
    private static long lastCursorNanos;
    private static final long CURSOR_REFRESH_NANOS = 500_000_000L;
    private static CursorSample lastCursor;
    private static boolean initialRefreshPending;
    private static Screen sampledScreen;

    record CursorSample(ObserverVanillaScreenIdentity.Identity identity, Layout layout,
                        float x, float y, Carried carried) {
        ObserverRemoteCursorPayloads.State packet(long sequence) {
            return new ObserverRemoteCursorPayloads.State(ObserverRemoteCursorPayloads.PROTOCOL_VERSION, sequence,
                    identity.family(), identity.variant(), identity.protocol(), x, y, layout, carried);
        }
    }

    static void requestCursorRefresh() {
        lastCursor = null;
    }
    private static boolean providersAdvertised;
    private static Screen ownershipScreen;
    private static long ownershipTick = Long.MIN_VALUE;
    private static boolean ownershipClaim;
    private static final Map<String, Long> CAPTURE_ERROR_LOG_NANOS = new HashMap<>();

    private ObserverOwnedScreenTransportClient() { }

    public static void register() {
        ObserverOwnedScreenCoordinator.providers();
        ClientPlayNetworking.registerGlobalReceiver(ObserverOwnedScreenPayloads.Relay.TYPE,
                (payload, context) -> context.client().execute(() -> accept(payload)));
        ClientPlayNetworking.registerGlobalReceiver(ObserverRemoteCursorPayloads.Relay.TYPE,
                (payload, context) -> context.client().execute(() -> acceptCursor(payload)));
        ClientTickEvents.END_CLIENT_TICK.register(ObserverOwnedScreenTransportClient::tick);
    }

    private static void tick(Minecraft minecraft) {
        advertiseProviders();
        // Determine ownership before using a cached identity, even during the snapshot throttle.
        Screen current = ObserverNativeClient.targetStateEnabled() ? minecraft.gui.screen() : null;
        if (current != sampledScreen) {
            closeTarget();
            sampledScreen = current;
            lastSnapshotNanos = 0;
            requestCursorRefresh();
        }
        tickTarget(minecraft);
        tickCursor(minecraft);
        if (!ObserverNativeClient.observerSessionActive() && !observerFamily.isEmpty()) {
            ObserverOwnedScreenCoordinator.close(observerFamily); observerFamily = "";
        }
    }

    static void endSession() {
        observerFamily = "";
        ObserverOwnedScreenCoordinator.endSession();
    }

    static void disconnect() {
        providersAdvertised = false;
        ownershipScreen = sampledScreen = null;
        ownershipClaim = false;
        targetFamily = targetVariant = observerFamily = "";
        targetProtocol = 0;
        lastCursorNanos = lastSnapshotNanos = 0;
        requestCursorRefresh();
    }

    private static void advertiseProviders() {
        if (!ClientPlayNetworking.canSend(ObserverOwnedScreenPayloads.ProviderSet.TYPE)) {
            providersAdvertised = false;
            return;
        }
        if (providersAdvertised) return;
        var identities = ObserverOwnedScreenCoordinator.providers().values().stream()
                .map(provider -> new ObserverOwnedScreenPayloads.ProviderIdentity(
                        provider.familyId(), provider.protocolVersion()))
                .filter(ObserverOwnedProviderPolicy::validIdentity)
                .sorted(Comparator.comparing(ObserverOwnedScreenPayloads.ProviderIdentity::familyId))
                .toList();
        ClientPlayNetworking.send(new ObserverOwnedScreenPayloads.ProviderSet(
                ObserverOwnedScreenPayloads.PROTOCOL_VERSION, identities));
        providersAdvertised = true;
    }

    private static void tickCursor(Minecraft minecraft) {
        if (!ObserverNativeClient.targetStateEnabled() || minecraft.gui.screen() == null
                || ObserverOwnedScreenCoordinator.isReadOnlyObserverScreen(minecraft.gui.screen())
                || !ObserverNativeClient.targetSupportsScreen(ObserverRemoteCursorPayloads.CAPABILITY)
                || !ClientPlayNetworking.canSend(ObserverRemoteCursorPayloads.State.TYPE)) return;
        ObserverVanillaScreenIdentity.Identity identity = targetFamily.isEmpty()
                ? ObserverVanillaScreenIdentity.classify(minecraft.gui.screen()).orElse(null)
                : new ObserverVanillaScreenIdentity.Identity(targetFamily, targetVariant, targetProtocol);
        if (identity == null || (targetFamily.isEmpty() && ownsTargetScreen(minecraft.gui.screen()))) return;
        long screenCapability = targetFamily.isEmpty()
                ? ObserverScreenCapabilities.vanillaCapability(identity.family())
                : ObserverOwnedScreenCapability.CAPABILITY;
        if (screenCapability == 0L || !ObserverNativeClient.targetSupportsScreen(screenCapability)) return;
        long now = System.nanoTime();
        if (now - lastCursorNanos < 1_000_000_000L / ObserverRemoteCursorPayloads.MAX_UPDATES_PER_SECOND) return;
        CursorSample sample = sample(minecraft, identity);
        // A newly joined viewer can receive the first cursor during the 100 ms snapshot throttle.
        // Repeat once after a full snapshot interval, even if the pointer has stayed still.
        long refresh = initialRefreshPending ? SNAPSHOT_INTERVAL_NANOS + 50_000_000L : CURSOR_REFRESH_NANOS;
        if (sample == null || (sample.equals(lastCursor) && now - lastCursorNanos < refresh)) return;
        ClientPlayNetworking.send(sample.packet(++cursorSequence));
        initialRefreshPending = lastCursor == null || !lastCursor.identity().equals(sample.identity());
        lastCursorNanos = now;
        lastCursor = sample;
    }

    static CursorSample sample(Minecraft minecraft, ObserverVanillaScreenIdentity.Identity identity) {
        Screen screen = minecraft.gui.screen();
        Layout layout = ObserverCursorLayout.capture(screen);
        if (layout == null) return null;
        double x = minecraft.mouseHandler.getScaledXPos(minecraft.getWindow());
        double y = minecraft.mouseHandler.getScaledYPos(minecraft.getWindow());
        if (!Double.isFinite(x) || !Double.isFinite(y)) return null;
        ItemStack stack = screen instanceof AbstractContainerScreen<?> container
                ? container.getMenu().getCarried() : ItemStack.EMPTY;
        return new CursorSample(identity, layout, Math.clamp((int) x, 0, layout.width() - 1),
                Math.clamp((int) y, 0, layout.height() - 1), Carried.from(stack));
    }

    /** Native adapters defer to a module's semantic provider according to local ownership, independently of peer capabilities. */
    public static boolean ownsTargetScreen(Screen screen) {
        if (screen == null || !ObserverNativeClient.targetStateEnabled()
                || ObserverOwnedScreenCoordinator.isReadOnlyObserverScreen(screen)) return false;
        var minecraft = Minecraft.getInstance();
        long tick = minecraft.player == null ? Long.MIN_VALUE : minecraft.player.tickCount;
        if (screen == ownershipScreen && tick == ownershipTick) return ownershipClaim;
        ownershipScreen = screen; ownershipTick = tick; ownershipClaim = false;
        ownershipClaim = ObserverScreenOwnership.claims(screen, ObserverOwnedScreenCoordinator.providers().values(), sequence + 1);
        return ownershipClaim;
    }

    private static void tickTarget(Minecraft minecraft) {
        if (!ObserverNativeClient.targetStateEnabled() || minecraft.player == null || minecraft.level == null
                || ObserverOwnedScreenCoordinator.isReadOnlyObserverScreen(minecraft.gui.screen())) {
            closeTarget(); return;
        }
        long now = System.nanoTime();
        if (now - lastSnapshotNanos < SNAPSHOT_INTERVAL_NANOS) return;
        Screen screen = minecraft.gui.screen();
        if (!ObserverNativeClient.targetSupportsScreen(ObserverOwnedScreenCapability.CAPABILITY)) {
            closeTarget();
            return;
        }
        for (ObserverScreenProvider provider : ObserverOwnedScreenCoordinator.providers().values()) {
            var identity = new ObserverOwnedScreenPayloads.ProviderIdentity(
                    provider.familyId(), provider.protocolVersion());
            if (!ObserverOwnedProviderPolicy.validIdentity(identity)) continue;
            java.util.Optional<ObserverScreenSnapshot> captured;
            try {
                captured = provider.capture(screen, sequence + 1);
            } catch (RuntimeException invalid) {
                long lastLog = CAPTURE_ERROR_LOG_NANOS.getOrDefault(provider.familyId(), Long.MIN_VALUE / 2);
                if (now - lastLog >= 5_000_000_000L) {
                    CAPTURE_ERROR_LOG_NANOS.put(provider.familyId(), now);
                    dev.totem.observer.TotemObserver.LOGGER.warn(
                            "Owner Observer capture failed for {}; closing its relay state",
                            provider.familyId(), invalid);
                }
                if (targetFamily.equals(provider.familyId())) closeTarget();
                continue;
            }
            if (captured.isEmpty()) continue;
            ObserverScreenSnapshot snapshot = captured.orElseThrow();
            try {
                if (!provider.supports(snapshot)) throw new IllegalArgumentException("Provider captured incompatible snapshot");
            } catch (RuntimeException invalid) {
                long lastLog = CAPTURE_ERROR_LOG_NANOS.getOrDefault(provider.familyId(), Long.MIN_VALUE / 2);
                if (now - lastLog >= 5_000_000_000L) {
                    CAPTURE_ERROR_LOG_NANOS.put(provider.familyId(), now);
                    dev.totem.observer.TotemObserver.LOGGER.warn(
                            "Owner Observer capture validation failed for {}; closing its relay state",
                            provider.familyId(), invalid);
                }
                if (targetFamily.equals(provider.familyId())) closeTarget();
                continue;
            }
            if (!ClientPlayNetworking.canSend(ObserverOwnedScreenPayloads.State.TYPE)) return;
            try {
                ClientPlayNetworking.send(new ObserverOwnedScreenPayloads.State(true, snapshot));
            } catch (RuntimeException encodeFailure) {
                logCaptureFailure(provider.familyId(), now,
                        "Owner Observer encode/send failed for {}; skipping its relay state", encodeFailure);
                if (targetFamily.equals(provider.familyId())) closeTarget();
                continue;
            }
            sequence = snapshot.sequence(); lastSnapshotNanos = now;
            targetFamily = snapshot.familyId(); targetVariant = snapshot.variant(); targetProtocol = snapshot.protocolVersion();
            return;
        }
        closeTarget();
    }

    private static void closeTarget() {
        if (targetFamily.isEmpty()) return;
        if (ClientPlayNetworking.canSend(ObserverOwnedScreenPayloads.State.TYPE)) {
            ClientPlayNetworking.send(new ObserverOwnedScreenPayloads.State(false,
                    ObserverOwnedScreenPayloads.closed(targetFamily, targetVariant, targetProtocol, ++sequence)));
        }
        targetFamily = ""; targetVariant = ""; targetProtocol = 0; lastSnapshotNanos = 0;
        requestCursorRefresh();
    }

    private static void logCaptureFailure(String family, long now, String message, RuntimeException failure) {
        long lastLog = CAPTURE_ERROR_LOG_NANOS.getOrDefault(family, Long.MIN_VALUE / 2);
        if (now - lastLog < 5_000_000_000L) return;
        CAPTURE_ERROR_LOG_NANOS.put(family, now);
        dev.totem.observer.TotemObserver.LOGGER.warn(message, family, failure);
    }

    static void acceptCursor(ObserverRemoteCursorPayloads.Relay payload) {
        UUID target = ObserverNativeClient.observerTargetId();
        var state = payload.state();
        if (!ObserverNativeClient.observerSessionActive() || target == null || !target.equals(payload.targetId())
                || !state.isValid() || !ObserverNativeClient.observerSupportsScreen(ObserverRemoteCursorPayloads.CAPABILITY)
                || !cursorIdentityIsActive(state.familyId(), state.variant(), state.screenProtocol())
                || !ObserverRemoteSequenceTracker.accept("cursor:" + state.familyId(), target, state.sequence())) return;
        ObserverOwnedScreenCoordinator.applyCursor(state);
    }

    private static boolean cursorIdentityIsActive(String family, String variant, int protocol) {
        if (ObserverOwnedScreenCoordinator.isActive(family, variant, protocol)) return true;
        Screen screen = Minecraft.getInstance().gui.screen();
        return ObserverVanillaScreenIdentity.classifyObserver(screen)
                .map(identity -> identity.family().equals(family) && identity.variant().equals(variant)
                        && identity.protocol() == protocol).orElse(false);
    }

    private static void accept(ObserverOwnedScreenPayloads.Relay payload) {
        UUID target = ObserverNativeClient.observerTargetId();
        ObserverScreenSnapshot snapshot = payload.snapshot();
        if (!ObserverNativeClient.observerSessionActive() || target == null || !target.equals(payload.targetId())
                || !ObserverNativeClient.observerSupportsScreen(ObserverOwnedScreenCapability.CAPABILITY)
                || !ObserverRemoteSequenceTracker.accept(snapshot.familyId(), payload.targetId(), snapshot.sequence())) return;
        if (!payload.open()) {
            ObserverOwnedScreenCoordinator.close(snapshot.familyId());
            if (observerFamily.equals(snapshot.familyId())) observerFamily = "";
            return;
        }
        ObserverNativeScreenClient.applyGenericScreenState(false, "", "");
        if (ObserverOwnedScreenCoordinator.open(snapshot)) observerFamily = snapshot.familyId();
    }
}
