package org.embeddedt.embeddium.impl.util;

import net.minecraft.resources.Identifier;

public class ResourceLocationUtil {
    public static Identifier make(String namespace, String path) {
        //? if >=1.21
        return Identifier.fromNamespaceAndPath(namespace, path);
        //? if <1.21
        //return new Identifier(namespace, path);
    }

    public static Identifier make(String str) {
        //? if >=1.21 {
        if(str.contains(":")) {
            return Identifier.parse(str);
        } else {
            return Identifier.withDefaultNamespace(str);
        }
        //?} else
        //return new Identifier(str);
    }
}
