package client.Nelian.Render.shader;

import java.nio.FloatBuffer;
import java.util.HashMap;
import java.util.Map;
import org.lwjgl.opengl.GL20;

public final class ShaderUniforms
{
    /** glGetUniformLocation is a driver round trip; locations never change after linking. */
    private static final Map<String, Integer> LOCATIONS = new HashMap<String, Integer>();

    private ShaderUniforms() { }

    private static int location(int program, String name)
    {
        String key = program + ":" + name;
        Integer loc = LOCATIONS.get(key);
        if (loc == null)
        {
            loc = GL20.glGetUniformLocation(program, name);
            LOCATIONS.put(key, loc);
        }
        return loc;
    }

    public static void uniform1i(int p, String n, int v) { GL20.glUniform1i(location(p, n), v); }
    public static void uniform1f(int p, String n, float v) { GL20.glUniform1f(location(p, n), v); }
    public static void uniform2f(int p, String n, float x, float y) { GL20.glUniform2f(location(p, n), x, y); }
    public static void uniformFB(int p, String n, FloatBuffer v) { GL20.glUniform1(location(p, n), v); }
}
