using Nelian.Services.LogService;
using Nelian.Services.UpdateService;
using System.Diagnostics;

namespace Nelian.Helper
{
    public static class BuildInfo
        
    {
       private static string prefix = "[NELIAN BUILD HELPER] ";
        private static string beta = "Beta ";
        public static string Code = "Ywix discovers that he can use an ide" + " " + getversion();
        public static bool isbeta = false;
        private static string launcherversion = "8.2.4";

        /// <summary>The bare version, without the "Beta " prefix that <see cref="getversion"/> adds.</summary>
        public static string LauncherVersion => launcherversion;

        public static string getversion()
        {
           if (isbeta == true) { return beta + launcherversion; }
           else { return launcherversion; }

        }
        public async static void BuildMessageCall(string message)
        {
            await Task.Delay(7000);
            Logger.Log(prefix + message);
            Debug.WriteLine(prefix + message);
        }

        public static void SendCode()
        {
            BuildMessageCall("Code Name: " + Code);
        }
    }
}
