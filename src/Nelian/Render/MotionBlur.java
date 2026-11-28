package client.Nelian.Render;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.client.shader.Shader;
import net.minecraft.client.shader.ShaderGroup;
import net.minecraft.client.shader.ShaderUniform;
import net.minecraft.util.ResourceLocation;

import java.lang.reflect.Field;

public class MotionBlur {
    private static final Minecraft mc = Minecraft.getMinecraft();
    private static ShaderGroup group;
    private static int gw, gh;
    private static boolean fresh = true;
    private static boolean failed = false;
    private static long lastNano = System.nanoTime();

    public static void render(float strength, float partialTicks) {
        if (failed || !OpenGlHelper.shadersSupported) return;

        if (isFastRender()) {
            reset();
            return;
        }

        int w = mc.displayWidth, h = mc.displayHeight;

        if (group == null) {
            try {
                group = new ShaderGroup(mc.getTextureManager(),
                        new MotionBlurResources(mc.getResourceManager()),
                        mc.getFramebuffer(),
                        new ResourceLocation(MotionBlurResources.POST));
                group.createBindFramebuffers(w, h);
                gw = w; gh = h;
                fresh = true;
                lastNano = System.nanoTime();
            } catch (Exception e) {
                e.printStackTrace();
                failed = true; 
                group = null;
                return;
            }
        } else if (w != gw || h != gh) {
            group.createBindFramebuffers(w, h);
            gw = w; gh = h;
            fresh = true;
        }

        long now = System.nanoTime();
        float dt = (now - lastNano) / 1_000_000_000f;
        lastNano = now;
        dt = Math.max(0.0005f, Math.min(dt, 0.1f));

        float alpha = fresh ? 0f : Math.min((float) Math.pow(strength, dt * 60.0), 0.88f);
        fresh = false;
        setStrength(alpha);

        GlStateManager.matrixMode(5890);
        GlStateManager.pushMatrix();
        GlStateManager.loadIdentity();
        group.loadShaderGroup(partialTicks);
        GlStateManager.popMatrix();
        GlStateManager.matrixMode(5888);

        mc.getFramebuffer().bindFramebuffer(true);
    }

    private static void setStrength(float v) {
        for (Shader s : group.getShaders()) {
            ShaderUniform u = s.getShaderManager().getShaderUniform("BlurStrength");
            if (u != null) u.set(v);
        }
    }

    private static boolean isFastRender() {
        return mc.gameSettings.ofFastRender;
    }

    public static void reset() {
        if (group != null) {
            group.deleteShaderGroup();
            group = null;
        }
        fresh = true;
        lastNano = System.nanoTime();
    }
}