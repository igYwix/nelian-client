package net.irisshaders.iris.texture.pbr;

import net.minecraft.client.renderer.texture.Dumpable;
import net.minecraft.resources.Identifier;

public interface PBRDumpable extends Dumpable {
	Identifier getDefaultDumpLocation();
}
