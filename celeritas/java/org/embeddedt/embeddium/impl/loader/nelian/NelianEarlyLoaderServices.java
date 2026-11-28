package org.embeddedt.embeddium.impl.loader.nelian;

import org.embeddedt.embeddium.api.EmbeddiumConstants;
import org.embeddedt.embeddium.impl.loader.common.Distribution;
import org.embeddedt.embeddium.impl.loader.common.EarlyLoaderServices;

import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;

/** Nelian: Celeritas is built into the client; there is no mod loader, no mixins and no other mods. */
public class NelianEarlyLoaderServices implements EarlyLoaderServices {
    @Override
    public List<String> findEarlyMixinClasses(String packagePath) {
        return Collections.emptyList();
    }

    @Override
    public Distribution getDistribution() {
        return Distribution.CLIENT;
    }

    @Override
    public boolean isLoadingNormally() {
        return true;
    }

    @Override
    public List<String> getLoadedModIds() {
        return List.of(EmbeddiumConstants.MODID);
    }

    @Override
    public boolean isModLoaded(String modId) {
        return EmbeddiumConstants.MODID.equals(modId);
    }

    @Override
    public void readModMixinConfigOverrides(Consumer<MixinConfigOverride> consumer) {
    }
}
