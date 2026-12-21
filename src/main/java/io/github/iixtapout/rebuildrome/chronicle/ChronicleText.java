package io.github.iixtapout.rebuildrome.chronicle;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import java.util.List;

/** Turns a stored chronicle line into text. Arguments starting with '#' are translation keys (tier, building names). */
public final class ChronicleText {
    private ChronicleText() {}

    public static MutableComponent line(String key, List<String> args) {
        Object[] a = args.stream().map(s -> s.startsWith("#") ? (Object) Component.translatable(s.substring(1)) : s).toArray();
        return Component.translatable(key, a);
    }
}
