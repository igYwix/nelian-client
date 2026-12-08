package net.irisshaders.iris.pipeline;

import net.irisshaders.iris.Iris;
import net.irisshaders.iris.layer.GbufferPrograms;
import net.irisshaders.iris.pathways.HandRenderer;
import net.minecraft.client.renderer.state.LevelRenderState;

/**
 * Runs the pipeline's stages that sit between parts of vanilla's main pass.
 *
 * <p>Nelian: upstream listens to NeoForge's {@code RenderLevelStageEvent}s. Nelian has no mod loader, so
 * {@code LevelRenderer} is patched to call these methods where NeoForge fires those events
 * (through {@code CeleritasHooks}/{@code IrisHooks}).
 */
public final class LevelStageEvents {
	private LevelStageEvents() {
	}

	public static void register() {
		// Nelian: nothing to register, see the class comment.
	}

	/** NeoForge {@code AfterSky}. */
	public static void afterSky() {
		endPhase();
	}

	/**
	 * NeoForge {@code AfterOpaqueFeatures}: ends the phase, then (lowest priority upstream) draws the solid hand and
	 * starts the translucent part, so that everything opaque precedes the deferred passes.
	 */
	public static void afterOpaqueFeatures(LevelRenderState levelRenderState) {
		endPhase();

		WorldRenderingPipeline pipeline = Iris.getPipelineManager().getPipelineNullable();

		if (pipeline != null) {
			pipeline.beginHand();
			HandRenderer.INSTANCE.renderSolid();
			pipeline.beginTranslucents();
		}
	}

	/** NeoForge {@code AfterTranslucentFeatures}. */
	public static void afterTranslucentFeatures() {
		endPhase();
	}

	/** NeoForge {@code AfterTranslucentParticles}. */
	public static void afterTranslucentParticles() {
		endPhase();
	}

	private static void endPhase() {
		GbufferPrograms.setPhase(WorldRenderingPhase.NONE);
	}
}
