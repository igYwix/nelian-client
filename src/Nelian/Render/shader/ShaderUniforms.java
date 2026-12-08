package client.Nelian.Render.shader;

import java.nio.FloatBuffer;
import java.util.HashMap;
import java.util.Map;
import org.lwjgl.opengl.GL20;

public final class ShaderUniforms
{
    /**
     * glGetUniformLocation is a driver round trip; locations never change after linking.
     * One small map per program id, so a lookup does not build a "program:name" string every call.
     */
    @SuppressWarnings("unchecked")
    private static Map<String, Integer>[] LOCATIONS = new Map[16];

    private ShaderUniforms() { }

    public static int location(int program, String name)
    {
        if (program < 0) return -1;
        if (program >= LOCATIONS.length)
        {
            LOCATIONS = java.util.Arrays.copyOf(LOCATIONS, Math.max(program + 1, LOCATIONS.length * 2));
        }
        Map<String, Integer> m = LOCATIONS[program];
        if (m == null) LOCATIONS[program] = m = new HashMap<String, Integer>();
        Integer loc = m.get(name);
        if (loc == null)
        {
            loc = GL20.glGetUniformLocation(program, name);
            m.put(name, loc);
        }
        return loc;
    }

    public static void uniform1i(int p, String n, int v) { GL20.glUniform1i(location(p, n), v); }
    public static void uniform1f(int p, String n, float v) { GL20.glUniform1f(location(p, n), v); }
    public static void uniform2f(int p, String n, float x, float y) { GL20.glUniform2f(location(p, n), x, y); }
    public static void uniformFB(int p, String n, FloatBuffer v) { GL20.glUniform1(location(p, n), v); }
}
