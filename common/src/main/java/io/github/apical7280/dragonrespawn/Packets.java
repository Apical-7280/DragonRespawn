package io.github.apical7280.dragonrespawn;

import java.util.UUID;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.FriendlyByteBuf;

/** One page per response bounds packet size even in worlds with many eggs. */
public final class Packets {
    public enum Action { LAY, BREATHE, LIST, HATCH }
    public enum Problem { NONE, MISSING, UNSAFE, UNAVAILABLE }

    public record Request(Action action, int index, UUID egg) {
        public static Request ability(Action action) {
            return new Request(action, 0, null);
        }

        public static Request read(FriendlyByteBuf buf) {
            Action action = buf.readEnum(Action.class);
            int index = buf.readVarInt();
            return new Request(action, index, action == Action.HATCH ? buf.readUUID() : null);
        }

        public void write(FriendlyByteBuf buf) {
            buf.writeEnum(action);
            buf.writeVarInt(index);
            if (action == Action.HATCH) buf.writeUUID(egg);
        }
    }

    public record Page(int index, int count, UUID egg, GlobalPos location, String name, Problem problem) {
        public static Page read(FriendlyByteBuf buf) {
            Problem problem = buf.readEnum(Problem.class);
            int count = buf.readVarInt();
            if (count == 0) return empty(problem);
            return new Page(buf.readVarInt(), count, buf.readUUID(), buf.readGlobalPos(), buf.readUtf(64), problem);
        }

        public void write(FriendlyByteBuf buf) {
            buf.writeEnum(problem);
            buf.writeVarInt(count);
            if (count > 0) {
                buf.writeVarInt(index);
                buf.writeUUID(egg);
                buf.writeGlobalPos(location);
                buf.writeUtf(name, 64);
            }
        }

        static Page empty(Problem problem) {
            return new Page(0, 0, null, null, "", problem);
        }
    }

    private Packets() {}
}
