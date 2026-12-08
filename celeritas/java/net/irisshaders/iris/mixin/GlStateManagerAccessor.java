package net.irisshaders.iris.mixin;

import com.mojang.blaze3d.opengl.GlStateManager;

/**
 * Nelian: was an {@code @Accessor} mixin. GlStateManager's cached state is public in Nelian's patched 1.21.11
 * (patches/com/mojang/blaze3d/opengl/GlStateManager.java.patch), so this just reads the fields.
 */
public final class GlStateManagerAccessor {
	private GlStateManagerAccessor() {
	}

	public static GlStateManager.BlendState getBLEND() {
		return GlStateManager.BLEND;
	}

	public static GlStateManager.ColorMask getCOLOR_MASK() {
		return GlStateManager.COLOR_MASK;
	}

	public static GlStateManager.DepthState getDEPTH() {
		return GlStateManager.DEPTH;
	}

	public static int getActiveTexture() {
		return GlStateManager.activeTexture;
	}

	public static GlStateManager.TextureState[] getTEXTURES() {
		return GlStateManager.TEXTURES;
	}
}
