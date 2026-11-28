package client.Nelian.Render;

import net.minecraft.client.resources.IResource;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.client.resources.data.IMetadataSection;
import net.minecraft.util.ResourceLocation;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class MotionBlurResources implements IResourceManager {
    public static final String POST = "shaders/post/nelian_motionblur.json";

    private final IResourceManager parent;
    private final Map<String, byte[]> files = new HashMap<>();

    public MotionBlurResources(IResourceManager parent) {
        this.parent = parent;

        put(POST,
            "{",
            "  \"targets\": [\"swap\", \"previous\"],",
            "  \"passes\": [",
            "    { \"name\": \"nelian_motionblur\", \"intarget\": \"minecraft:main\", \"outtarget\": \"swap\",",
            "      \"auxtargets\": [ { \"name\": \"PrevSampler\", \"id\": \"previous\" } ] },",
            "    { \"name\": \"blit\", \"intarget\": \"swap\", \"outtarget\": \"previous\" },",
            "    { \"name\": \"blit\", \"intarget\": \"swap\", \"outtarget\": \"minecraft:main\" }",
            "  ]",
            "}");

       
        put("shaders/program/nelian_motionblur.json",
            "{",
            "  \"blend\": { \"func\": \"add\", \"srcrgb\": \"one\", \"dstrgb\": \"zero\" },",
            "  \"vertex\": \"sobel\",",
            "  \"fragment\": \"nelian_motionblur\",",
            "  \"attributes\": [ \"Position\" ],",
            "  \"samplers\": [ { \"name\": \"DiffuseSampler\" }, { \"name\": \"PrevSampler\" } ],",
            "  \"uniforms\": [",
            "    { \"name\": \"ProjMat\", \"type\": \"matrix4x4\", \"count\": 16,",
            "      \"values\": [ 1.0, 0.0, 0.0, 0.0, 0.0, 1.0, 0.0, 0.0, 0.0, 0.0, 1.0, 0.0, 0.0, 0.0, 0.0, 1.0 ] },",
            "    { \"name\": \"InSize\", \"type\": \"float\", \"count\": 2, \"values\": [ 1.0, 1.0 ] },",
            "    { \"name\": \"OutSize\", \"type\": \"float\", \"count\": 2, \"values\": [ 1.0, 1.0 ] },",
            "    { \"name\": \"BlurStrength\", \"type\": \"float\", \"count\": 1, \"values\": [ 0.7 ] }",
            "  ]",
            "}");

        put("shaders/program/nelian_motionblur.fsh",
            "#version 120",
            "uniform sampler2D DiffuseSampler;",
            "uniform sampler2D PrevSampler;",
            "uniform float BlurStrength;",
            "varying vec2 texCoord;",
            "void main() {",
            "    vec3 curr = texture2D(DiffuseSampler, texCoord).rgb;",
            "    vec3 prev = texture2D(PrevSampler, texCoord).rgb;",
            // 8-bit hedefte mix() küçük farkları yuvarlayıp hiç kapatamıyor (kalıcı iz).
            // Her karede yeni kareye en az 1 renk seviyesi yaklaş.
            "    vec3 d = curr - prev;",
            "    vec3 step = d * (1.0 - BlurStrength);",
            "    vec3 minStep = min(abs(d), vec3(1.01 / 255.0));",
            "    step = sign(d) * max(abs(step), minStep);",
            "    gl_FragColor = vec4(prev + step, 1.0);",
            "}");
    }

    private void put(String path, String... lines) {
        files.put(path, String.join("\n", lines).getBytes(StandardCharsets.UTF_8));
    }

    private byte[] find(ResourceLocation loc) {
        return "minecraft".equals(loc.getResourceDomain()) ? files.get(loc.getResourcePath()) : null;
    }

    @Override
    public Set<String> getResourceDomains() {
        return parent.getResourceDomains();
    }

    @Override
    public IResource getResource(ResourceLocation loc) throws IOException {
        byte[] data = find(loc);
        return data != null ? new MemResource(loc, data) : parent.getResource(loc);
    }

    @Override
    public List<IResource> getAllResources(ResourceLocation loc) throws IOException {
        byte[] data = find(loc);
        return data != null ? Collections.<IResource>singletonList(new MemResource(loc, data))
                            : parent.getAllResources(loc);
    }

    private static class MemResource implements IResource {
        private final ResourceLocation loc;
        private final byte[] data;

        MemResource(ResourceLocation loc, byte[] data) { this.loc = loc; this.data = data; }

        @Override public ResourceLocation getResourceLocation() { return loc; }
        @Override public InputStream getInputStream() { return new ByteArrayInputStream(data); }
        @Override public boolean hasMetadata() { return false; }
        @Override public <T extends IMetadataSection> T getMetadata(String name) { return null; }
        @Override public String getResourcePackName() { return "nelian"; }
    }
}