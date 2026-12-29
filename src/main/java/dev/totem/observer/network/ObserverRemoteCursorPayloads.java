package dev.totem.observer.network;

import dev.totem.observer.TotemObserver;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

import java.util.UUID;

/** Both ends negotiate the v3 channel. Each sample carries a complete GUI layout. */
public final class ObserverRemoteCursorPayloads {
    public static final long CAPABILITY = 1L << 24;
    public static final int PROTOCOL_VERSION = 3;
    public static final int MAX_CONTENT_SIZE = 4096;
    public static final int MAX_UPDATES_PER_SECOND = 20;
    private static final int MAX_FAMILY = 64;
    private static final int MAX_VARIANT = 64;

    private ObserverRemoteCursorPayloads() { }

    public static boolean valid(long sequence, float x, float y, int width, int height) {
        return sequence >= 0 && Float.isFinite(x) && Float.isFinite(y)
                && width >= 1 && width <= MAX_CONTENT_SIZE
                && height >= 1 && height <= MAX_CONTENT_SIZE
                && x >= 0 && x < width && y >= 0 && y < height;
    }

    /** Full logical GUI dimensions, plus the real panel origin when a menu is present. */
    public record Layout(int width, int height, boolean panel, int left, int top, boolean recipeBookOpen) {
        public Layout {
            if (width < 1 || width > MAX_CONTENT_SIZE || height < 1 || height > MAX_CONTENT_SIZE
                    || left < -MAX_CONTENT_SIZE || left >= width || top < -MAX_CONTENT_SIZE || top >= height
                    || (!panel && (left != 0 || top != 0 || recipeBookOpen))) {
                throw new IllegalArgumentException("Invalid Observer layout");
            }
        }

        public static Layout full(int width, int height) {
            return new Layout(width, height, false, 0, 0, false);
        }

        public int projectX(float x, Layout destination) {
            return panel && destination.panel ? (int) x - left + destination.left
                    : (int) (x * destination.width / width);
        }

        public int projectY(float y, Layout destination) {
            return panel && destination.panel ? (int) y - top + destination.top
                    : (int) (y * destination.height / height);
        }
    }

    // Never serialize the original stack. No component can carry private names, books or containers.
    public record Carried(String itemId, int count) {
        public static final Carried EMPTY = new Carried("", 0);

        public Carried {
            if (count < 0 || count > 99 || itemId.length() > 256 || itemId.isEmpty() != (count == 0)
                    || (count != 0 && Identifier.tryParse(itemId) == null)) {
                throw new IllegalArgumentException("Invalid Observer item");
            }
        }

        public static Carried from(ItemStack stack) {
            if (stack.isEmpty() || stack.getCount() > 99) return EMPTY;
            var key = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
            return key.length() > 256 ? EMPTY : new Carried(key, stack.getCount());
        }

        public ItemStack display() {
            return count == 0 ? ItemStack.EMPTY
                    : new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(itemId)), count);
        }
    }

    public record State(int protocolVersion, long sequence, String familyId, String variant, int screenProtocol,
                        float x, float y, Layout layout, Carried carried) implements CustomPacketPayload {
        public static final Type<State> TYPE = new Type<>(id("observer_remote_cursor_state_v3"));
        public static final StreamCodec<RegistryFriendlyByteBuf, State> CODEC = StreamCodec.of(
                (buf, value) -> {
                    buf.writeVarInt(value.protocolVersion);
                    buf.writeVarLong(value.sequence);
                    buf.writeUtf(value.familyId, MAX_FAMILY);
                    buf.writeUtf(value.variant, MAX_VARIANT);
                    buf.writeVarInt(value.screenProtocol);
                    buf.writeFloat(value.x);
                    buf.writeFloat(value.y);
                    buf.writeVarInt(value.layout.width);
                    buf.writeVarInt(value.layout.height);
                    buf.writeBoolean(value.layout.panel);
                    buf.writeShort(value.layout.left);
                    buf.writeShort(value.layout.top);
                    buf.writeBoolean(value.layout.recipeBookOpen);
                    buf.writeUtf(value.carried.itemId, 256);
                    buf.writeVarInt(value.carried.count);
                },
                buf -> new State(buf.readVarInt(), buf.readVarLong(), buf.readUtf(MAX_FAMILY), buf.readUtf(MAX_VARIANT),
                        buf.readVarInt(), buf.readFloat(), buf.readFloat(),
                        new Layout(buf.readVarInt(), buf.readVarInt(), buf.readBoolean(), buf.readShort(), buf.readShort(), buf.readBoolean()),
                        new Carried(buf.readUtf(256), buf.readVarInt())));

        public boolean isValid() {
            return protocolVersion == PROTOCOL_VERSION && screenProtocol > 0 && !familyId.isBlank()
                    && valid(sequence, x, y, layout.width, layout.height);
        }

        @Override public Type<State> type() { return TYPE; }
    }

    public record Relay(UUID targetId, State state) implements CustomPacketPayload {
        public static final Type<Relay> TYPE = new Type<>(id("observer_remote_cursor_relay_v3"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Relay> CODEC = StreamCodec.of(
                (buf, value) -> {
                    buf.writeUUID(value.targetId);
                    State.CODEC.encode(buf, value.state);
                }, buf -> new Relay(buf.readUUID(), State.CODEC.decode(buf)));
        @Override public Type<Relay> type() { return TYPE; }
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(TotemObserver.PROTOCOL_NAMESPACE, path);
    }
}
