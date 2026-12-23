using System.Globalization;
using Nelian.Installer.Core;

namespace Nelian.Installer
{
    /// <summary>Turkish / English texts. Starts with the launcher's language choice, then the system language; a fresh install asks on its first page.</summary>
    public static class Strings
    {
        public static bool Turkish { get; set; } = DetectTurkish();

        /// <summary>Remembers the language for the launcher (same file its own language setting uses).</summary>
        public static void Save()
        {
            try
            {
                Directory.CreateDirectory(Host.NelianData);
                File.WriteAllText(Path.Combine(Host.NelianData, "index.language"), Turkish ? "tr" : "en");
            }
            catch { } // only a preference: the launcher asks again
        }

        private static bool DetectTurkish()
        {
            try
            {
                string file = Path.Combine(Host.NelianData, "index.language");
                if (File.Exists(file))
                    return File.ReadAllText(file).Trim().Equals("tr", StringComparison.OrdinalIgnoreCase);
            }
            catch { }

            // InvariantGlobalization keeps CultureInfo invariant, so look at the OS settings directly.
            string lang = Environment.GetEnvironmentVariable("LANG") ?? "";
            if (lang.StartsWith("tr", StringComparison.OrdinalIgnoreCase))
                return true;
            if (OperatingSystem.IsWindows())
                return GetUserDefaultUILanguage() is 0x041F;
            if (OperatingSystem.IsMacOS())
            {
                try
                {
                    var psi = new System.Diagnostics.ProcessStartInfo("defaults", "read -g AppleLanguages") { RedirectStandardOutput = true, UseShellExecute = false };
                    using var p = System.Diagnostics.Process.Start(psi);
                    string? first = p?.StandardOutput.ReadToEnd().Split('\n').Skip(1).FirstOrDefault();
                    return first?.Trim().Trim('"', ',', ' ').StartsWith("tr", StringComparison.OrdinalIgnoreCase) == true;
                }
                catch { }
            }
            return CultureInfo.CurrentUICulture.TwoLetterISOLanguageName == "tr";
        }

        [System.Runtime.InteropServices.DllImport("kernel32.dll")]
        private static extern ushort GetUserDefaultUILanguage();

        public static string Get(string key, params object[] args)
        {
            var table = Turkish ? Tr : En;
            string s = table.TryGetValue(key, out var v) ? v : En.TryGetValue(key, out var e) ? e : key;
            return args.Length == 0 ? s : string.Format(CultureInfo.InvariantCulture, s, args);
        }

        private static readonly Dictionary<string, string> En = new()
        {
            ["Title"] = "Nelian Setup",
            ["Next"] = "Next",
            ["Lang.Title"] = "Choose your language",
            ["Lang.Text"] = "Setup and Nelian Launcher will use it. You can change it later in Settings.",
            ["Legal.Title"] = "Before you install",
            ["Legal.Text"] = "Please read both documents. You need to accept them to continue.",
            ["Legal.Terms"] = "Terms of Use",
            ["Legal.Privacy"] = "Privacy Policy",
            ["Legal.Accept"] = "I have read and accept the Terms of Use and the Privacy Policy",
            ["Old.Notice"] = "You have version {0}. Versions older than {1} will stop working soon. Please update.",
            ["Old.Updating"] = "Versions older than {1} will stop working soon. This update moves you from {0} to the supported version.",
            ["Welcome.Title"] = "Install Nelian",
            ["Welcome.Subtitle"] = "Minecraft launcher with Nelian Client, Vanilla and Modrinth support.",
            ["Welcome.Version"] = "Version {0} will be installed.",
            ["Welcome.VersionLoading"] = "Checking the latest version…",
            ["Welcome.VersionFailed"] = "Could not reach the update server.",
            ["Welcome.Location"] = "Install location",
            ["Welcome.Browse"] = "Browse…",
            ["Welcome.Desktop"] = "Create a desktop shortcut",
            ["Welcome.StartMenu"] = "Add to the Start menu",
            ["Welcome.AppMenu"] = "Add to the applications menu",
            ["Welcome.MacNote"] = "Nelian will appear in Launchpad and Finder → Applications.",
            ["Welcome.NoAdmin"] = "No administrator rights needed.",
            ["Welcome.PickFolder"] = "Choose where to install Nelian",
            ["Install"] = "Install",
            ["Cancel"] = "Cancel",
            ["Close"] = "Close",
            ["Finish"] = "Finish",
            ["Retry"] = "Try again",
            ["Back"] = "Back",
            ["RunAsAdmin"] = "Run as administrator",

            ["Maint.Title"] = "Nelian is installed",
            ["Maint.Installed"] = "Installed version: {0}",
            ["Maint.Latest"] = "Latest version: {0}",
            ["Maint.UpToDate"] = "You have the latest version.",
            ["Maint.UpdateAvailable"] = "An update is available.",
            ["Maint.Location"] = "Location: {0}",
            ["Maint.Update"] = "Update",
            ["Maint.Repair"] = "Repair",
            ["Maint.Open"] = "Open Nelian",
            ["Maint.Uninstall"] = "Uninstall",
            ["Unknown"] = "unknown",

            ["Progress.Installing"] = "Installing Nelian",
            ["Progress.Updating"] = "Updating Nelian",
            ["Progress.Uninstalling"] = "Uninstalling Nelian",
            ["Step.Checking"] = "Checking for the latest version…",
            ["Step.Comparing"] = "Checking installed files…",
            ["Step.Downloading"] = "Downloading…",
            ["Step.Extracting"] = "Extracting…",
            ["Step.WaitingLauncher"] = "Waiting for Nelian to close…",
            ["Step.Copying"] = "Copying files…",
            ["Step.Shortcuts"] = "Creating shortcuts…",
            ["Step.Finishing"] = "Finishing…",
            ["Step.Removing"] = "Removing files…",
            ["Step.UpToDate"] = "Already up to date.",
            ["Bytes"] = "{0} of {1}",

            ["Done.Installed"] = "Nelian is ready",
            ["Done.InstalledText"] = "Nelian {0} was installed.",
            ["Done.Updated"] = "Nelian is up to date",
            ["Done.UpdatedText"] = "Nelian {0} is installed.",
            ["Done.Launch"] = "Start Nelian now",
            ["Done.Uninstalled"] = "Nelian was removed",
            ["Done.UninstalledText"] = "Thanks for playing with Nelian.",

            ["Uninstall.Title"] = "Uninstall Nelian?",
            ["Uninstall.Text"] = "The launcher, its shortcuts and its update tool will be removed from this computer.",
            ["Uninstall.Data"] = "Also delete accounts, settings and downloaded game files",
            ["Uninstall.DataNote"] = "This cannot be undone. Your Minecraft worlds in .minecraft are not touched.",
            ["Uninstall.Confirm"] = "Uninstall",

            ["Error.Title"] = "Something went wrong",
            ["Err.NoRelease"] = "No Nelian build has been published for this platform ({0}) yet.",
            ["Err.BadManifest"] = "The update information is invalid: {0}",
            ["Err.Hash"] = "The downloaded file \"{0}\" is damaged (checksum mismatch). Please try again.",
            ["Err.Missing"] = "The download does not contain \"{0}\".",
            ["Err.Running"] = "Nelian is still running. Close it and try again.",
            ["Err.NoAccess"] = "Setup cannot write to:\n{0}\n\nChoose another location or allow administrator access.",
            ["Err.Locked"] = "\"{0}\" is in use by another program. Close Nelian and try again.",
            ["Err.Network"] = "Could not download the update. Check your internet connection.\n\n{0}",
            ["Err.Canceled"] = "Canceled.",
            ["Err.NotEmpty"] = "The selected folder already contains other files. Choose an empty folder or a new one.",
        };

        private static readonly Dictionary<string, string> Tr = new()
        {
            ["Title"] = "Nelian Kurulum",
            ["Next"] = "İleri",
            ["Lang.Title"] = "Dilini seç",
            ["Lang.Text"] = "Kurulum ve Nelian Launcher bu dili kullanacak. Sonra Ayarlar'dan değiştirebilirsin.",
            ["Legal.Title"] = "Kurmadan önce",
            ["Legal.Text"] = "Lütfen iki metni de oku. Devam etmek için kabul etmen gerekiyor.",
            ["Legal.Terms"] = "Kullanım Şartları",
            ["Legal.Privacy"] = "Gizlilik Politikası",
            ["Legal.Accept"] = "Kullanım Şartları'nı ve Gizlilik Politikası'nı okudum, kabul ediyorum",
            ["Old.Notice"] = "Sende {0} sürümü var. {1} altındaki sürümler yakında çalışmayacak. Lütfen güncelle.",
            ["Old.Updating"] = "{1} altındaki sürümler yakında çalışmayacak. Bu güncelleme seni {0} sürümünden desteklenen sürüme geçiriyor.",
            ["Welcome.Title"] = "Nelian'ı kur",
            ["Welcome.Subtitle"] = "Nelian Client, Vanilla ve Modrinth destekli Minecraft launcher'ı.",
            ["Welcome.Version"] = "{0} sürümü kurulacak.",
            ["Welcome.VersionLoading"] = "Güncel sürüm kontrol ediliyor…",
            ["Welcome.VersionFailed"] = "Güncelleme sunucusuna ulaşılamadı.",
            ["Welcome.Location"] = "Kurulum konumu",
            ["Welcome.Browse"] = "Gözat…",
            ["Welcome.Desktop"] = "Masaüstüne kısayol oluştur",
            ["Welcome.StartMenu"] = "Başlat menüsüne ekle",
            ["Welcome.AppMenu"] = "Uygulamalar menüsüne ekle",
            ["Welcome.MacNote"] = "Nelian, Launchpad'de ve Finder → Uygulamalar'da görünecek.",
            ["Welcome.NoAdmin"] = "Yönetici izni gerekmez.",
            ["Welcome.PickFolder"] = "Nelian'ın kurulacağı yeri seç",
            ["Install"] = "Kur",
            ["Cancel"] = "Vazgeç",
            ["Close"] = "Kapat",
            ["Finish"] = "Bitti",
            ["Retry"] = "Tekrar dene",
            ["Back"] = "Geri",
            ["RunAsAdmin"] = "Yönetici olarak dene",

            ["Maint.Title"] = "Nelian kurulu",
            ["Maint.Installed"] = "Kurulu sürüm: {0}",
            ["Maint.Latest"] = "Güncel sürüm: {0}",
            ["Maint.UpToDate"] = "En güncel sürümü kullanıyorsun.",
            ["Maint.UpdateAvailable"] = "Yeni bir güncelleme var.",
            ["Maint.Location"] = "Konum: {0}",
            ["Maint.Update"] = "Güncelle",
            ["Maint.Repair"] = "Onar",
            ["Maint.Open"] = "Nelian'ı aç",
            ["Maint.Uninstall"] = "Kaldır",
            ["Unknown"] = "bilinmiyor",

            ["Progress.Installing"] = "Nelian kuruluyor",
            ["Progress.Updating"] = "Nelian güncelleniyor",
            ["Progress.Uninstalling"] = "Nelian kaldırılıyor",
            ["Step.Checking"] = "Güncel sürüm kontrol ediliyor…",
            ["Step.Comparing"] = "Kurulu dosyalar kontrol ediliyor…",
            ["Step.Downloading"] = "İndiriliyor…",
            ["Step.Extracting"] = "Arşivden çıkarılıyor…",
            ["Step.WaitingLauncher"] = "Nelian'ın kapanması bekleniyor…",
            ["Step.Copying"] = "Dosyalar kopyalanıyor…",
            ["Step.Shortcuts"] = "Kısayollar oluşturuluyor…",
            ["Step.Finishing"] = "Tamamlanıyor…",
            ["Step.Removing"] = "Dosyalar siliniyor…",
            ["Step.UpToDate"] = "Zaten güncel.",
            ["Bytes"] = "{0} / {1}",

            ["Done.Installed"] = "Nelian hazır",
            ["Done.InstalledText"] = "Nelian {0} kuruldu.",
            ["Done.Updated"] = "Nelian güncel",
            ["Done.UpdatedText"] = "Nelian {0} kurulu.",
            ["Done.Launch"] = "Nelian'ı şimdi başlat",
            ["Done.Uninstalled"] = "Nelian kaldırıldı",
            ["Done.UninstalledText"] = "Nelian'ı kullandığın için teşekkürler.",

            ["Uninstall.Title"] = "Nelian kaldırılsın mı?",
            ["Uninstall.Text"] = "Launcher, kısayolları ve güncelleme aracı bu bilgisayardan silinecek.",
            ["Uninstall.Data"] = "Hesapları, ayarları ve indirilen oyun dosyalarını da sil",
            ["Uninstall.DataNote"] = "Bu işlem geri alınamaz. .minecraft içindeki dünyalarına dokunulmaz.",
            ["Uninstall.Confirm"] = "Kaldır",

            ["Error.Title"] = "Bir sorun oluştu",
            ["Err.NoRelease"] = "Bu platform ({0}) için henüz Nelian sürümü yayınlanmadı.",
            ["Err.BadManifest"] = "Güncelleme bilgisi geçersiz: {0}",
            ["Err.Hash"] = "İndirilen \"{0}\" dosyası bozuk (hash uyuşmuyor). Lütfen tekrar dene.",
            ["Err.Missing"] = "İndirilen paket \"{0}\" dosyasını içermiyor.",
            ["Err.Running"] = "Nelian hâlâ açık. Kapatıp tekrar dene.",
            ["Err.NoAccess"] = "Kurulum şu konuma yazamıyor:\n{0}\n\nBaşka bir konum seç ya da yönetici iznini onayla.",
            ["Err.Locked"] = "\"{0}\" başka bir program tarafından kullanılıyor. Nelian'ı kapatıp tekrar dene.",
            ["Err.Network"] = "Güncelleme indirilemedi. İnternet bağlantını kontrol et.\n\n{0}",
            ["Err.Canceled"] = "İptal edildi.",
            ["Err.NotEmpty"] = "Seçilen klasörde başka dosyalar var. Boş ya da yeni bir klasör seç.",
        };
    }
}
