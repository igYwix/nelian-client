package client.Nelian.loading;

import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.util.Collection;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.renderer.texture.TextureUtil;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.util.ResourceLocation;
import org.apache.commons.io.IOUtils;

/**
 * PNGs decoded ahead of time on worker threads. {@code SimpleTexture.loadTexture} takes the
 * decoded image from here (once) instead of decoding it on the render thread.
 */
public final class ImagePrefetch {
    private static final Map<ResourceLocation, BufferedImage> IMAGES = new ConcurrentHashMap<ResourceLocation, BufferedImage>();

    private ImagePrefetch() { }

    public static void prefetch(final IResourceManager resourceManager, Collection<ResourceLocation> locations) {
        IMAGES.putAll(ParallelLoad.map(locations, loc -> {
            InputStream in = resourceManager.getResource(loc).getInputStream();
            try {
                return TextureUtil.toIntArgb(TextureUtil.readBufferedImage(in));
            } finally {
                IOUtils.closeQuietly(in);
            }
        }));
    }

    /** The prefetched image of this location, or null; each image is handed out once. */
    public static BufferedImage take(ResourceLocation location) {
        return IMAGES.isEmpty() ? null : IMAGES.remove(location);
    }

    public static void clear() {
        IMAGES.clear();
    }
}
