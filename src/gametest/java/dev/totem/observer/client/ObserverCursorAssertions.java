package dev.totem.observer.client;

import dev.totem.observer.network.ObserverRemoteCursorPayloads;
import dev.totem.observer.network.ObserverRemoteCursorPayloads.Carried;
import dev.totem.observer.network.ObserverRemoteCursorPayloads.Layout;
import io.netty.buffer.Unpooled;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

/** Invoked only inside ClientGameTestContext.runOnClient. */
public final class ObserverCursorAssertions {
    private ObserverCursorAssertions() {}

    public static void verifySource(Minecraft client, InventoryScreen screen) {
        var identity = ObserverVanillaScreenIdentity.classify(screen).orElseThrow();
        var original = screen.getMenu().getCarried();
        var named = new ItemStack(Items.DIAMOND, 2);
        String draft = "private-cursor-name";
        named.set(DataComponents.CUSTOM_NAME, Component.literal(draft));
        var buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), client.level.registryAccess());
        try {
            screen.getMenu().setCarried(named);
            var sample = ObserverOwnedScreenTransportClient.sample(client, identity);
            if (sample == null || !sample.layout().recipeBookOpen() || !sample.layout().panel() || sample.layout().width() != screen.width
                    || sample.layout().height() != screen.height) throw new AssertionError("Missing GUI layout");
            var packet = sample.packet(1);
            ObserverRemoteCursorPayloads.State.CODEC.encode(buf, packet);
            if (buf.toString(StandardCharsets.ISO_8859_1).contains(draft)) {
                throw new AssertionError("Private item name on the wire");
            }
            var decoded = ObserverRemoteCursorPayloads.State.CODEC.decode(buf);
            if (!packet.equals(decoded) || !decoded.carried().equals(new Carried("minecraft:diamond", 2))
                    || buf.isReadable()) throw new AssertionError("Incorrect remote cursor round trip");
            var before = sample.layout();
            screen.resize(screen.width + 32, screen.height + 16);
            var after = ObserverOwnedScreenTransportClient.sample(client, identity);
            if (before.equals(after.layout()) || after.layout().width() != before.width() + 32
                    || after.layout().height() != before.height() + 16) throw new AssertionError("Stale layout");
            screen.resize(before.width(), before.height());
        } finally {
            screen.getMenu().setCarried(original);
            buf.release();
        }
    }

    public static void verifyProjection(Minecraft client, UUID target) {
        var screen = client.gui.screen();
        var identity = ObserverVanillaScreenIdentity.classifyObserver(screen).orElseThrow();
        var local = ObserverCursorLayout.capture(screen);
        var source = new Layout(640, 360, true, 309, 97, true);
        var packet = new ObserverRemoteCursorPayloads.State(ObserverRemoteCursorPayloads.PROTOCOL_VERSION,
                5, identity.family(), identity.variant(), identity.protocol(), 325, 189, source, Carried.EMPTY);
        ObserverOwnedScreenTransportClient.acceptCursor(new ObserverRemoteCursorPayloads.Relay(target, packet));
        if (ObserverOwnedScreenCoordinator.renderMouseX(-1) != local.left() + 16
                || ObserverOwnedScreenCoordinator.renderMouseY(-1) != local.top() + 92) {
            throw new AssertionError("Cursor did not follow the real inventory panel");
        }
    }
}
