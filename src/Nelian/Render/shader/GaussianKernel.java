package client.Nelian.Render.shader;

public final class GaussianKernel
{
    private final int size;
    private final float[] kernel;

    public GaussianKernel(int size)
    {
        this.size = Math.max(1, size);
        this.kernel = new float[this.size];
        float sigma = this.size / 2.0F;
        float total = 0.0F;
        for (int i = 0; i < this.size; ++i)
        {
            float x = i / sigma;
            this.kernel[i] = (float)(Math.exp(-0.5 * x * x) / (sigma * 2.5066283F));
            total += i == 0 ? this.kernel[i] : this.kernel[i] * 2.0F;
        }
        for (int i = 0; i < this.size; ++i) this.kernel[i] /= total;
    }

    public int getSize() { return this.size; }
    public float[] getKernel() { return this.kernel; }
}
