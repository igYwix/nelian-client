package net.irisshaders.iris.pathways;

import com.mojang.blaze3d.ProjectionType;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.irisshaders.iris.Iris;
import net.irisshaders.iris.gui.option.IrisVideoSettings;
import net.irisshaders.iris.layer.GbufferPrograms;
import net.irisshaders.iris.pipeline.WorldRenderingPhase;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.PerspectiveProjectionMatrixBuffer;
import net.minecraft.client.renderer.RenderBuffers;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.util.profiling.Profiler;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

/**
 * Draws the first-person hand into the shader pack's gbuffers, since vanilla only draws it after the level, once the
 * pack's composite passes have already run. The hands are submitted once, and their solid and translucent features are
 * drawn in the passes for each.
 */
public class HandRenderer {
	public static final HandRenderer INSTANCE = new HandRenderer();
	private static final float DEPTH = 0.125F;

	private final SubmitNodeStorage submits = new SubmitNodeStorage();
	private final PerspectiveProjectionMatrixBuffer projectionBuffer = new PerspectiveProjectionMatrixBuffer("Iris hand projection");
	private final Matrix4f projectionMatrix = new Matrix4f();
	@Nullable
	private FeatureRenderDispatcher dispatcher;
	private boolean submitted;
	private boolean submitting;
	private boolean active;
	private boolean renderingSolid;

	/** Nelian: OptiFine's Hand Depth option. */
	public static float depth() {
		return DEPTH * IrisVideoSettings.handDepth;
	}

	// Nelian: 1.21.11 has no camera render state with these fields; same checks as GameRenderer.renderItemInHand.
	private static boolean canRender() {
		Minecraft minecraft = Minecraft.getInstance();

		return minecraft.player != null
			&& !minecraft.gameRenderer.isPanoramicMode()
			&& minecraft.options.getCameraType().isFirstPerson()
			&& !(minecraft.getCameraEntity() instanceof LivingEntity living && living.isSleeping())
			&& !minecraft.options.hideGui
			&& minecraft.gameMode.getPlayerMode() != GameType.SPECTATOR;
	}

	/**
	 * Submits the hands and draws their solid features.
	 */
	public void renderSolid() {
		if (!Iris.isPackInUseQuick() || !canRender()) {
			return;
		}

		Minecraft minecraft = Minecraft.getInstance();
		GameRenderer gameRenderer = minecraft.gameRenderer;
		LocalPlayer player = minecraft.player;
		float partialTick = minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(true);

		// Scaled on z so that the hand doesn't clip into blocks.
		float hudFov = gameRenderer.getFov(gameRenderer.getMainCamera(), partialTick, false);
		projectionMatrix.scaling(1.0F, 1.0F, depth()).perspective(hudFov * (float) (Math.PI / 180.0),
			(float) minecraft.getWindow().getWidth() / minecraft.getWindow().getHeight(), 0.05F, gameRenderer.getDepthFar());

		PoseStack poseStack = new PoseStack();
		gameRenderer.bobHurt(poseStack, partialTick);

		if (minecraft.options.bobView().get()) {
			gameRenderer.bobView(poseStack, partialTick);
		}

		Profiler.get().push("iris_hand");
		submitting = true;
		gameRenderer.itemInHandRenderer.renderHandsWithItems(partialTick, poseStack, submits, player,
			minecraft.getEntityRenderDispatcher().getPackedLightCoords(player, partialTick));
		submitting = false;
		submitted = true;

		draw(true);
		Profiler.get().pop();
	}

	/**
	 * Draws the translucent features of the hands submitted in the solid pass.
	 */
	public void renderTranslucent() {
		if (!submitted) {
			return;
		}

		Profiler.get().push("iris_hand_translucent");
		draw(false);
		submits.clear();
		submits.endFrame();
		submitted = false;
		Profiler.get().pop();
	}

	private void draw(boolean solid) {
		Minecraft minecraft = Minecraft.getInstance();
		RenderBuffers buffers = minecraft.renderBuffers();
		MultiBufferSource.BufferSource bufferSource = buffers.bufferSource();

		if (dispatcher == null) {
			// Shares the main pass's buffers, which are flushed before and after each half.
			dispatcher = new FeatureRenderDispatcher(submits, minecraft.getBlockRenderer(), bufferSource, minecraft.getAtlasManager(),
				buffers.outlineBufferSource(), buffers.crumblingBufferSource(), minecraft.font);
		}

		bufferSource.endBatch();

		RenderSystem.backupProjectionMatrix();
		RenderSystem.setProjectionMatrix(projectionBuffer.getBuffer(projectionMatrix), ProjectionType.PERSPECTIVE);
		RenderSystem.getModelViewStack().pushMatrix().identity();

		active = true;
		renderingSolid = solid;
		GbufferPrograms.setPhase(solid ? WorldRenderingPhase.HAND_SOLID : WorldRenderingPhase.HAND_TRANSLUCENT);

		// Nelian: 1.21.11's dispatcher has no solid/translucent split, so everything is drawn in the solid half
		// (in HAND_SOLID); the translucent half has nothing left to draw.
		if (solid) {
			dispatcher.renderAllFeatures();
		}

		bufferSource.endBatch();

		GbufferPrograms.setPhase(WorldRenderingPhase.NONE);
		active = false;
		renderingSolid = false;

		RenderSystem.getModelViewStack().popMatrix();
		RenderSystem.restoreProjectionMatrix();
	}

	/**
	 * Whether the hands are being submitted to be drawn by this renderer, rather than by vanilla.
	 */
	public boolean isSubmitting() {
		return submitting;
	}

	public boolean isActive() {
		return active;
	}

	public boolean isRenderingSolid() {
		return renderingSolid;
	}

	/**
	 * Never called. It exists only because mods inject into upstream Iris's method of this name, and their required
	 * mixins fail without it. Hands are split into solid and translucent features rather than by item.
	 */
	@Deprecated
	public boolean isHandTranslucent(ItemStack itemStack) {
		return false;
	}
}
