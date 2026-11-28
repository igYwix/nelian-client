package client.Nelian;

import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;

/** "Nelian" category of the Controls screen (Freelook, Zoom; keys live in {@code Options}). */
public final class NelianKeys {
    public static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(Identifier.fromNamespaceAndPath("nelian", "nelian"));

    private NelianKeys() { }
}
