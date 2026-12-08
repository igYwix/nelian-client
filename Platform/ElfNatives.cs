using System;
using System.IO;
using System.Text;

namespace Nelian.Platform
{
    /// <summary>
    /// Makes LWJGL 2's Linux natives loadable on modern JDKs.
    ///
    /// liblwjgl64.so requires the symbol version <c>SUNWprivate_1.1</c> of libjawt.so. JDK 11+ builds libjawt
    /// without version scripts, so glibc refuses the library ("version `SUNWprivate_1.1' not found") and 1.8.9
    /// cannot start on JDK 21. Marking that requirement weak (VER_FLG_WEAK) makes glibc accept libjawt's
    /// unversioned JAWT_GetAWT instead. As a precaution an executable-stack flag is cleared too (= execstack -c;
    /// glibc 2.41+ refuses such libraries). Mojang's 2.9.4-nightly-20150209 natives do not set it.
    /// </summary>
    internal static class ElfNatives
    {
        private const uint PT_GNU_STACK = 0x6474e551;
        private const uint PF_X = 1;
        private const uint SHT_GNU_VERNEED = 0x6ffffffe;
        private const ushort VER_FLG_WEAK = 2;

        /// <summary>Patches every .so in <paramref name="dir"/>; failures are logged and ignored.</summary>
        public static void FixLwjgl2(string dir)
        {
            if (!Directory.Exists(dir)) return;
            foreach (var f in Directory.EnumerateFiles(dir, "*.so"))
            {
                try
                {
                    if (Patch(f))
                        Nelian.Services.LogService.Logger.LogInfo($"Patched native for this JDK: {Path.GetFileName(f)}");
                }
                catch (Exception ex)
                {
                    Nelian.Services.LogService.Logger.LogError($"Native patch failed ({Path.GetFileName(f)}): {ex.Message}");
                }
            }
        }

        private static bool Patch(string path)
        {
            byte[] b = File.ReadAllBytes(path);
            if (b.Length < 52 || b[0] != 0x7F || b[1] != (byte)'E' || b[2] != (byte)'L' || b[3] != (byte)'F') return false;
            if (b[5] != 1) return false; // little-endian only (x86, x64, arm64)
            bool is64 = b[4] == 2;
            if (!is64 && b[4] != 1) return false;
            if (is64 && b.Length < 64) return false;

            bool changed = false;

            // program headers: drop PF_X from PT_GNU_STACK
            long phoff = is64 ? (long)U64(b, 0x20) : U32(b, 0x1C);
            int phentsize = U16(b, is64 ? 0x36 : 0x2A);
            int phnum = U16(b, is64 ? 0x38 : 0x2C);
            for (int i = 0; i < phnum; i++)
            {
                long p = phoff + (long)i * phentsize;
                if (p < 0 || p + phentsize > b.Length) break;
                if (U32(b, p) != PT_GNU_STACK) continue;
                long flagsAt = p + (is64 ? 4 : 0x18);
                uint flags = U32(b, flagsAt);
                if ((flags & PF_X) != 0)
                {
                    W32(b, flagsAt, flags & ~PF_X);
                    changed = true;
                }
            }

            // section headers: weaken SUNWprivate_* version requirements (libjawt)
            long shoff = is64 ? (long)U64(b, 0x28) : U32(b, 0x20);
            int shentsize = U16(b, is64 ? 0x3A : 0x2E);
            int shnum = U16(b, is64 ? 0x3C : 0x30);
            for (int i = 0; i < shnum; i++)
            {
                long s = shoff + (long)i * shentsize;
                if (s < 0 || s + shentsize > b.Length) break;
                if (U32(b, s + 4) != SHT_GNU_VERNEED) continue;

                long off = is64 ? (long)U64(b, s + 24) : U32(b, s + 16);
                long size = is64 ? (long)U64(b, s + 32) : U32(b, s + 20);
                uint link = U32(b, s + (is64 ? 40 : 24));
                long ls = shoff + (long)link * shentsize;
                if (ls < 0 || ls + shentsize > b.Length || off < 0 || off + size > b.Length) continue;
                long strOff = is64 ? (long)U64(b, ls + 24) : U32(b, ls + 16);

                long vn = off;
                for (int guard = 0; guard < 256 && vn + 16 <= off + size; guard++)
                {
                    int cnt = U16(b, vn + 2);
                    long aux = vn + U32(b, vn + 8);
                    for (int k = 0; k < cnt && aux + 16 <= b.Length; k++)
                    {
                        string name = CStr(b, strOff + U32(b, aux + 8));
                        if (name.StartsWith("SUNWprivate", StringComparison.Ordinal))
                        {
                            int fl = U16(b, aux + 4);
                            if ((fl & VER_FLG_WEAK) == 0)
                            {
                                W16(b, aux + 4, (ushort)(fl | VER_FLG_WEAK));
                                changed = true;
                            }
                        }
                        uint next = U32(b, aux + 12);
                        if (next == 0) break;
                        aux += next;
                    }
                    uint vnext = U32(b, vn + 12);
                    if (vnext == 0) break;
                    vn += vnext;
                }
            }

            if (changed) File.WriteAllBytes(path, b);
            return changed;
        }

        private static ushort U16(byte[] b, long o) => (ushort)(b[o] | b[o + 1] << 8);
        private static uint U32(byte[] b, long o) => (uint)(b[o] | b[o + 1] << 8 | b[o + 2] << 16 | b[o + 3] << 24);
        private static ulong U64(byte[] b, long o) => U32(b, o) | (ulong)U32(b, o + 4) << 32;
        private static void W16(byte[] b, long o, ushort v) { b[o] = (byte)v; b[o + 1] = (byte)(v >> 8); }
        private static void W32(byte[] b, long o, uint v) { for (int i = 0; i < 4; i++) b[o + i] = (byte)(v >> (8 * i)); }

        private static string CStr(byte[] b, long o)
        {
            if (o < 0 || o >= b.Length) return "";
            long e = o;
            while (e < b.Length && b[e] != 0) e++;
            return Encoding.ASCII.GetString(b, (int)o, (int)(e - o));
        }
    }
}
