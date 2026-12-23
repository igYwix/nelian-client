using Nelian.Services.LogService;
using System.Diagnostics;

namespace Nelian.Services.UI.LanguageService
{
    public static class LanguageManager
    {
        private static string _currentLanguage = "en";
        public static string CurrentLanguage => _currentLanguage;

        private static string LanguageFilePath => Path.Combine(
            Os.AppData,
            "Microsoft",
            "Game",
            "Nelian",
            "index.language"
        );

        private static readonly Dictionary<string, string> Aliases = new(StringComparer.OrdinalIgnoreCase)
        {
            ["Splash.CheckingUpdates"] = "Main.UpdateChecking",
            ["Main.SettingsTitle"] = "Main.Settings",
            ["Tutorial.SettingsTitle"] = "Main.Settings",
            ["Tutorial.LogsTitle"] = "Main.Logs",
            ["Modrinth.Instances"] = "Main.Instances",
            ["Tutorial.InstancesTitle"] = "Main.Instances",
            ["Skins.Title"] = "Main.Skins",
            ["Tutorial.SkinsTitle"] = "Main.Skins",
            ["Tutorial.MemoryTitle"] = "Main.Memory",
            ["Tutorial.ServerTitle"] = "Main.Server",
            ["Modrinth.CrashDetected"] = "Main.CrashDetected",
            ["Section.Changelog"] = "Main.ChangelogTitle",
            ["Modrinth.ErrorTitle"] = "Common.Error",
            ["Splash.Error"] = "Common.Error",
            ["Skins.Delete"] = "Common.Delete",
            ["Modrinth.Delete"] = "Common.Delete",
            ["Skins.Save"] = "Common.Save",
            ["Modrinth.Save"] = "Common.Save",
            ["Tutorial.Done"] = "Common.GotIt",
            ["Main.SetHigh"] = "Common.GotIt",
        };

        private static readonly (string Key, string TR, string EN)[] Table =
        {
            ("Common.Error", "Hata", "Error"),
            ("Common.Delete", "Sil", "Delete"),
            ("Common.Save", "Kaydet", "Save"),
            ("Common.GotIt", "Anladım", "Got it"),
            ("Common.OK", "Tamam", "OK"),

            // messages of errors that are shown as they are
            ("Err.Unknown", "Bilinmeyen hata", "Unknown error"),
            ("Err.NotReady", "Launcher henüz hazır değil. Birazdan tekrar dene.", "The launcher is not ready yet. Try again in a moment."),
            ("Err.LocalServer", "Arayüz başlatılamadı: yerel sunucu açılamadı.", "The interface could not start: the local server could not be opened."),
            ("Err.NewerLauncher", "Bu Nelian Client sürümü daha yeni bir Nelian Launcher istiyor. Launcher'ı güncelle.", "This Nelian Client version needs a newer Nelian Launcher. Update the launcher."),
            ("Err.MojangFileChanged", "Mojang, Minecraft {0} dosyalarını değiştirmiş; Nelian Client'ın güncellenmesi gerekiyor.", "Mojang has changed the files of Minecraft {0}; Nelian Client needs an update."),
            ("Err.NotInMojangList", "Minecraft {0}, Mojang'ın sürüm listesinde yok.", "Minecraft {0} is not in Mojang's version list."),
            ("Err.NameEmpty", "İsim boş olamaz.", "The name can't be empty."),
            ("Err.InstanceNotFound", "'{0}' profili bulunamadı.", "Instance '{0}' was not found."),
            ("Err.FabricVersion", "Fabric sürümü geçersiz.", "The Fabric version is not valid."),
            ("Err.NoChecksum", "Dosyanın doğrulama kodu (hash) yok.", "The file has no checksum."),
            ("Err.Checksum", "İndirilen dosya bozuk (hash uyuşmuyor).", "The downloaded file is damaged (checksum mismatch)."),
            ("Err.SkinDownload", "Skin resmi indirilemedi.", "The skin picture could not be downloaded."),
            ("Err.JavaStart", "Java başlatılamadı ({0}): {1}", "Could not start Java ({0}): {1}"),
            ("Err.MicrosoftNoCode", "Microsoft giriş kodu vermedi. Tekrar dene.", "Microsoft did not return a sign-in code. Try again."),
            ("Err.MicrosoftFailed", "Microsoft girişi başarısız oldu.", "Microsoft sign-in failed."),
            ("Err.MicrosoftCancelled", "Microsoft girişi iptal edildi.", "Microsoft sign-in was cancelled."),
            ("Err.ModrinthApi", "Modrinth bir hata döndürdü ({0}).", "Modrinth returned an error ({0})."),
            ("Err.ModrinthResponse", "Modrinth'ten geçersiz yanıt geldi: {0}", "Invalid response from Modrinth: {0}"),
            ("Err.Download", "İndirme başarısız ({0}).", "The download failed ({0})."),
            ("Err.Network", "Bağlantı hatası: {0}", "Network error: {0}"),
            ("Err.ModpackNoVersion", "Bu mod paketinin hiç sürümü yok.", "No versions found for this modpack."),
            ("Err.ModpackNoVersionFor", "Bu mod paketinin {0} için sürümü yok.", "This modpack has no version for {0}."),

            ("Main.Kill", "Oyunu Kapat", "Kill Game"),
            ("Main.Description", "Hazır olduğunda başlat.", "Launch whenever you're ready."),
            ("Main.Version", "Sürüm", "Version"),
            ("Main.VersionType", "Sürüm Türü", "Version Type"),
            ("Main.Memory", "Bellek", "Memory"),
            ("Main.Server", "Sunucu", "Server"),
            ("Main.Guest", "Misafir", "Guest"),
            ("Main.Accounts", "Hesaplar", "Accounts"),
            ("Main.Launch", "Oyunu Başlat", "Launch"),
            ("Main.Logs", "Loglar", "Logs"),
            ("Main.Settings", "Ayarlar", "Settings"),
            ("Main.Instances", "Profiller", "Instances"),
            ("Main.Skins", "Skinler", "Skins"),
            ("Main.Help", "Yardım", "Help"),
            ("Main.Home", "Ana Sayfa", "Home"),
            ("Main.QuickJoin", "Hızlı Giriş", "Quick Join"),
            ("Main.QuickJoinEmpty", "Sık oynadığın sunucuları + ile ekle. Tek tıkla doğrudan sunucuya girersin.", "Pin servers you play often with +. One click launches straight into them."),
            ("Main.WhatsNew", "Yenilikler", "What's new"),
            ("Main.SeeAll", "Tümünü gör", "See all"),
            ("Main.NoSession", "Geçerli oturum bulunamadı!", "No current Session Found!"),
            ("Main.ErrorTitle", "Nelian Hatası", "Nelian Error"),
            ("Main.RuntimeNotFound", "Oyun dosyaları indirilemedi. İnternet bağlantınızı kontrol edip tekrar deneyin.", "Could not download the game files. Check your internet connection and try again."),
            ("Main.DownloadingClient", "Nelian Client indiriliyor...", "Downloading Nelian Client..."),
            ("Main.DownloadingClientPercent", "Nelian Client indiriliyor... %{0}", "Downloading Nelian Client... {0}%"),
            ("Main.DownloadingClient121", "Nelian Client 1.21.11 indiriliyor...", "Downloading Nelian Client 1.21.11..."),
            ("Main.DownloadingCeleritas", "Celeritas renderer indiriliyor...", "Downloading the Celeritas renderer..."),
            ("Main.DownloadingGameFiles", "Oyun dosyaları indiriliyor...", "Downloading game files..."),
            ("Main.GameFilesReady", "Oyun dosyaları hazır.", "Game files are ready."),
            ("Main.GameFilesMissing", "Bazı oyun dosyaları eksik:\n{0}", "Some game files are missing:\n{0}"),
            ("Main.ClientHashUnavailable", "Sunucudan sürüm bilgisi alınamadı.", "Could not get the version info from the server."),
            ("Main.RateLimited", "Çok fazla istek gönderildi, biraz sonra tekrar deneyin.", "Too many requests, please try again later."),
            ("Main.SetupUpdateFailed", "{0} güncellenemedi: {1}", "Failed to update {0}: {1}"),
            ("Main.UpdateErrorTitle", "Güncelleme hatası", "Update Error"),
            ("Modrinth.NoFileForVersion", "Bu sürüm için dosya bulunamadı.", "No file found for this version."),
            ("Modrinth.VersionNotInProject", "Seçilen sürüm bu projeye ait değil.", "Selected version does not belong to this project."),
            ("Modrinth.ModpackInstallFailed", "Mod paketi kurulamadı.", "Modpack installation failed."),
            ("Modrinth.UnknownTab", "Bilinmeyen sekme.", "Unknown tab."),
            ("Skins.TooManyRequests", "Çok fazla istek gönderildi, lütfen bir dakika bekleyin.", "Too many requests, please wait a minute."),
            ("Main.PrepareFailed", "Nelian hazırlanırken hata oluştu: {0}", "Failed to prepare Nelian: {0}"),
            ("Main.CrashMessage", "Minecraft beklenmedik şekilde kapandı.\n\nSebep:\n{0}\n\nÇıkış Kodu: {1}", "Minecraft exited unexpectedly.\n\nReason:\n{0}\n\nExit Code: {1}"),
            ("Main.SettingsSaveError", "Ayarlar kaydedilemedi. Lütfen klasör izinlerini kontrol edin.", "Settings could not be saved. Please check folder permissions."),
            ("Main.CrashDetected", "Çökme Algılandı", "Crash Detected"),
            ("Main.PlayTime", "Oynama Süresi: {0}", "Play Time: {0}"),
            ("Main.LaunchingVanilla", "{0} başlatılıyor...", "Launching {0}..."),
            ("Main.VerifyingAssets", "Varlıklar doğrulanıyor...", "Verifying Assets..."),
            ("Main.PreparingFiles", "Dosyalar hazırlanıyor...", "Preparing files..."),
            ("Main.PreparingMinecraft", "Minecraft {0} hazırlanıyor...", "Preparing Minecraft {0}..."),
            ("Main.BuildingClient", "Nelian Client Minecraft üzerine kuruluyor...", "Setting up Nelian Client on Minecraft..."),
            ("Main.BuildingClientFailed", "Nelian Client, Minecraft üzerine kurulamadı. Ayrıntılar loglarda.", "Nelian Client could not be set up on Minecraft. See the logs for details."),
            ("Main.Launching", "Başlatılıyor...", "Launching..."),
            ("Main.VersionTypeTitle", "Sürüm", "Version"),
            ("Main.SettingsSaved", "Kaydedildi", "Saved"),
            ("Main.SettingsSubtitle", "Nelian'ı ihtiyaçlarına göre uyarla", "Customize Nelian to your needs"),
            ("Main.NoConnection", "GitHub'a bağlanılamıyor.", "Cannot connect to GitHub."),
            ("Main.NoConnectionSub", "İnternet bağlantın düzeldiğinde tekrar deneyeceğiz.", "We'll try again when your internet connection is stable."),
            ("Main.CrashExitCode", "Minecraft beklenmedik şekilde kapandı (Çıkış Kodu: {0})\nLütfen günlükleri kontrol edin.", "Minecraft exited unexpectedly (Exit Code: {0})\nPlease check logs for more details."),
            ("Main.UpdateFailed", "Güncelleme başarısız oldu.", "Update failed."),
            ("Main.CloseTitle", "Minecraft hâlâ açık", "Minecraft is still running"),
            ("Main.GameWillClose", "Nelian Launcher'ı kapatırsan oyun da kapanır. Kaydedilmemiş ilerlemen kaybolabilir.", "Closing Nelian Launcher will also close the game. Any unsaved progress may be lost."),
            ("Main.CloseAnyway", "Oyunu kapat", "Close game"),
            ("Main.CloseCancel", "Vazgeç", "Cancel"),
            ("Crash.Title", "{0} çöktü.", "{0} has crashed."),
            ("Crash.HungTitle", "{0} yanıt vermiyor.", "{0} is not responding."),
            ("Crash.Sub", "Launcher, oyunun ekranda donmasını engellemek için gizledi.", "The launcher hid the game so it doesn't stay frozen on your screen."),
            ("Crash.Wait", "Yanıt vermesini bekle", "Wait for it to respond"),
            ("Crash.Stop", "Oyunu zorla durdur", "Force stop the game"),
            ("Crash.Hidden", "Oyun gizlendi", "The game is hidden"),
            ("Crash.Waiting", "Oyunun yanıt vermesi bekleniyor...", "Waiting for the game to respond..."),
            ("Crash.Redacted", "Hesap bilgileri, adresler ve kullanıcı adın otomatik gizlendi.", "Account details, addresses and your user name are hidden automatically."),
            ("Crash.Copy", "Kopyala", "Copy"),
            ("Crash.ViewLogs", "Günlükleri görüntüle", "View the logs"),
            ("Crash.GameLog", "Oyun günlüğü", "Game log"),
            ("Main.WatchdogTitle", "Çökme ve Donma Algılama", "Crash & Freeze Detection"),
            ("Main.WatchdogDesc", "Oyun çöküp ya da donup ekranda kalırsa onu gizler, launcher'ı öne getirir ve ne yapılacağını sorar.", "If the game crashes or freezes and stays on screen, hides it, brings the launcher forward and asks what to do."),
            ("Crash.NoLog", "Oyun henüz bir şey yazmadı.", "The game hasn't printed anything yet."),
            ("Instance.Title", "Nelian zaten açık", "Nelian is already running"),
            ("Instance.Sub", "Aynı anda yalnızca bir Nelian açık olabilir.", "Only one Nelian window can be open at a time."),
            ("Instance.Text", "Açık olan Nelian penceresine geçebilir ya da bunu kapatabilirsin.", "You can switch to the open Nelian window or close this one."),
            ("Instance.Show", "Nelian'a geç", "Switch to Nelian"),
            ("Instance.Close", "Kapat", "Close"),
            ("Main.Stay", "Geri dön", "Cancel"),
            ("Main.WelcomePlayer", "Tekrar görüşmek güzel, {0}.", "Good to see you, {0}."),
            ("Main.GreetingBack", "Tekrar hoşgeldin, {0}.", "Welcome back, {0}."),
            ("Main.GreetingLockIn", "Odaklan, {0}.", "Lock in, {0}."),
            ("Main.GreetingMorning", "Günaydın, {0}.", "Good Morning, {0}."),
            ("Main.GreetingEvening", "İyi akşamlar, {0}.", "Good Evening, {0}."),
            ("Main.GreetingNight", "İyi geceler, {0}.", "Good Night, {0}."),
            ("Main.NoGPUTitle", "Java yüksek performansta çalışmıyor", "Java isn't using high performance graphics"),
            ("Main.NoGPUText", "Dizüstü bilgisayarlarda oyunun akıcı çalışması için Java'nın güçlü ekran kartını kullanması gerekir. Bunu senin için Windows grafik ayarlarından açabiliriz.", "On laptops, the game only runs smoothly when Java uses the dedicated graphics card. We can turn this on for you in Windows graphics settings."),
            ("Main.SetHighNow", "Yüksek performansı aç", "Use high performance"),
            ("Main.NotNow", "Şimdi değil", "Not now"),
            ("Main.RestartNeeded", "Yeniden başlatma gerekiyor", "Restart required"),
            ("Main.NoGPU", "Java, Yüksek Performans olarak ayarlanmamış!", "Java is not set for High Performance!"),
            ("Main.NoGPUAlt", "Senin için ayarlayabiliriz, bu oyunun dizüstü cihazlarda daha akıcı oynanması için gerekli ve senin Windows Ayarlarına yazacak.", "We can set it up for you, this action is required for your game to run smoothly on laptops and will update your Windows Settings, might be sensitive."),

            ("Section.Wallpaper", "Duvar Kağıdı", "Wallpaper"),
            ("Main.WallpaperTitle", "Özel Duvar Kağıdı", "Custom Wallpaper"),
            ("Main.WallpaperDesc", "PNG, WebP, JPG ve MP4 desteklenir. Arayüz duvar kağıdının renklerine uyum sağlar.", "PNG, WebP, JPG and MP4 supported. The interface adapts to wallpaper colors."),
            ("Main.WallpaperWarn", "Özel duvar kağıtları varsayılan duvar kağıdı kadar optimize değildir.", "Custom wallpapers aren't optimized as well as our default wallpaper."),
            ("Main.Add", "Ekle", "Add"),
            ("Main.Default", "Varsayılan", "Default"),
            ("Main.WpChoose", "Duvar kağıdı seç", "Choose wallpaper"),
            ("Main.WpFilter", "Duvar kağıtları", "Wallpapers"),
            ("Main.WpSkipped", "{0} dosya eklenemedi (desteklenmeyen format veya 300 MB üstü).", "{0} file(s) skipped (unsupported format or over 300 MB)."),
            ("Main.WpAdded", "Duvar kağıdı eklendi.", "Wallpaper added."),
            ("Main.WpDeleteFail", "Dosya silinemedi, başka bir program kullanıyor olabilir.", "Could not delete the file, it may be in use."),

            ("Main.WarningTitle", "Uyarı", "Warning"),
            ("Main.WarningText", "Lütfen Nelian Launcher'ı yalnızca resmi GitHub deposundan (github.com/igYwix/nelian-client) veya Web sayfamızdan (NelianClient.com) indirin. Resmi olmayan bir kaynaktan indirir veya kullanırsanız, güvenliğini garanti edemeyiz ve ortaya çıkabilecek sorunlardan ya da zararlardan sorumluluk kabul etmeyiz.", "Please download Nelian Launcher only from our official GitHub repository (github.com/igYwix/nelian-client) or from our Website (NelianClient.com). If you download or use the launcher from an unofficial source, we cannot guarantee its safety or take responsibility for any resulting issues or damages."),

            ("Main.UpdateChecking", "Güncellemeler Kontrol Ediliyor...", "Checking for updates..."),
            ("Main.UpdateApplying", "Güncelleme uygulanıyor...", "Applying update..."),
            ("Main.UpdateAvailable", "Güncelleme mevcut! Yüklemek için tıklayın.", "Update available! Click to install."),
            ("Main.UpdateNoUpdate", "En son sürüm kullanılıyor.", "Latest version"),
            ("Main.UpdateCheckError", "Güncelleme kontrolü başarısız: {0}", "Update check failed: {0}"),
            ("Main.WindowSizeTitle", "Pencere Boyutu", "Window Size"),
            ("Main.WindowSizeDesc", "Minecraft penceresinin boyutunu ayarlayın", "Set the size of the Minecraft window"),
            ("Splash.LoadingUI", "Uygulama elementleri yükleniyor...", "Loading UI Elements..."),
            ("Splash.InstallingJava", "Java indiriliyor...", "Installing Java..."),
            ("Main.JavaMissing", "Java indirilemedi. İnternet bağlantınızı kontrol edip tekrar deneyin.", "Could not download Java. Check your internet connection and try again."),
            ("Splash.InstallingUpdates", "Güncellemeler yükleniyor...", "Installing updates..."),
            ("Splash.FolderCreateError", "Klasör oluşturma hatası: {0}", "Folder creation error: {0}"),
            ("Splash.DownloadErrorMessage", "İndirme hatası: {0}\n\nLütfen internet bağlantınızı kontrol edip tekrar deneyin.", "Download error: {0}\n\nPlease check your internet connection and try again."),
            ("Splash.HashVerificationFailed", "Bizim tarafımızda bir sorun oluştu, en kısa sürede düzeltilecektir.", "Something went wrong on our side, will be fixed as soon as possible."),
            ("Splash.DownloadError", "İndirme hatası: {0}", "Download error: {0}"),
            ("Splash.UpdaterNotFound", "Güncelleme dosyaları bulunamadı, lütfen tekrar kurun.", "Update files not found, please reinstall."),

            ("Category.General", "Genel", "General"),
            ("Category.Game", "Oyun", "Game"),
            ("Category.Launcher", "Başlatıcı", "Launcher"),
            ("Section.InGame", "Oyun sırasında", "While playing"),
            ("Section.System", "Sistem", "System"),
            ("Main.JavaTitle", "Java", "Java"),
            ("Main.JavaDesc", "Bilgisayarında kurulu bir Java'yı kullan. Otomatik, her oyun için doğru sürümü seçer.", "Use a Java already installed on this computer. Automatic picks the right version for each game."),
            ("Main.JavaAuto", "Otomatik (önerilen)", "Automatic (recommended)"),
            ("Main.JavaBrowse", "Gözat", "Browse"),
            ("Main.JavaBrowseTitle", "Java seç (javaw.exe ya da java)", "Select Java (javaw.exe or java)"),
            ("Main.JavaInvalid", "Bu dosya bir Java kurulumu değil. bin klasöründeki javaw.exe ya da java dosyasını seç.", "That file isn't a Java installation. Pick javaw.exe or java inside a bin folder."),
            ("Main.JavaOld", "Daha yeni Java isteyen sürümlerde (ör. 1.21.11) otomatik Java kullanılır.", "Versions that need a newer Java (e.g. 1.21.11) use the automatic one."),
            ("Category.Appearance", "Görünüm", "Appearance"),
            ("Category.Advanced", "Gelişmiş", "Advanced"),
            ("Category.Info", "Bilgi", "Info"),
            ("Section.Game", "Oyun", "Game"),
            ("Section.Server", "Sunucu", "Server"),
            ("Section.Theme", "Tema", "Theme"),
            ("Section.Effects", "Efektler", "Effects"),
            ("Section.Integrations", "Entegrasyonlar", "Integrations"),
            ("Section.Launcher", "Başlatıcı", "Launcher"),
            ("Section.Performance", "Performans", "Performance"),

            ("Main.MemoryAllocation", "Bellek Tahsisi", "Memory Allocation"),
            ("Main.MemoryDesc", "Minecraft için ayrılacak RAM miktarını belirleyin", "Set the amount of RAM to allocate for Minecraft"),
            ("Main.MemoryRecommend", "Önerilen: {0} MB ({1} GB)", "Recommended: {0} MB ({1} GB)"),
            ("Main.RpcTitle", "Discord RPC", "Discord RPC"),
            ("Main.RpcDesc", "Discord Rich Presence'i etkinleştir", "Enable Discord Rich Presence"),
            ("Main.FullscreenTitle", "Tam Ekran Modu", "Fullscreen Mode"),
            ("Main.FullscreenDesc", "Minecraft'ı tam ekran başlat", "Launch Minecraft in fullscreen"),
            ("Main.ServerTitle", "Sunucu Adresi", "Server IP"),
            ("Main.ServerDesc", "Başlatmada belirli bir sunucuya bağlan", "Connect to a specific server on launch"),
            ("Main.ThemeTitle", "Tema", "Theme"),
            ("Main.ThemeDesc", "Panellerin, menülerin ve başlık çubuğunun arka plan tonu.", "Background tone of panels, menus and the title bar."),
            ("Main.ThemeDefault", "Nelian (Varsayılan)", "Nelian (Default)"),
            ("Main.ThemeOled", "OLED Siyah", "OLED Black"),
            ("Main.DockTitle", "Dock", "Dock"),
            ("Main.DockDesc", "Ana sayfanın altındaki düğmelerin yazıları.", "Labels of the buttons at the bottom of the home page."),
            ("Main.DockHover", "Üzerine gelince", "On hover"),
            ("Main.DockOpen", "Her zaman açık", "Always open"),
            ("Main.DockClosed", "Her zaman kapalı", "Always closed"),
            ("Main.ThemeGraphite", "Grafit", "Graphite"),
            ("Main.AccentTitle", "Vurgu Rengi", "Accent Color"),
            ("Main.AccentDesc", "Otomatik, rengi duvar kağıdından alır.", "Auto picks the color from your wallpaper."),
            ("Main.AccentAuto", "Otomatik (duvar kağıdı)", "Auto (wallpaper)"),
            ("Main.AccentCustom", "Özel renk", "Custom color"),
            ("Section.Interface", "Arayüz", "Interface"),
            ("Main.BlurTitle", "Bulanıklık", "Blur"),
            ("Main.BlurDesc", "Panellerin ve kartların arkasındaki buzlu cam bulanıklığı. %0 kapatır.", "Frosted glass blur behind panels and cards. 0% turns it off."),
            ("Main.TransparencyTitle", "Saydamlık", "Transparency"),
            ("Main.TransparencyDesc", "Panellerin ne kadar saydam olduğu. Açık renkli duvar kağıtlarında daha kolay okunan düz yüzeyler için düşür.", "How see-through panels are. Lower it for solid surfaces that are easier to read on bright wallpapers."),
            ("Main.Skin3DTitle", "3D Karakter", "3D Character"),
            ("Main.Skin3DDesc", "Ana sayfada skin'ini 3D karakter olarak gösterir.", "Shows your skin as a 3D character on the home page."),
            ("Main.PerfOverrides", "Performans Modu açık olduğu için bunlar kapalı. Başlatıcı sekmesinden kapattıktan sonra değiştirebilirsin.", "Performance Mode is on, so these are turned off. You can change them after turning it off in Launcher."),
            ("Main.QuickJoinAdd", "Hızlı Katılım'a sunucu ekle", "Add a server to Quick Join"),
            ("Main.QuickJoinPinging", "Kontrol ediliyor...", "Checking..."),
            ("Main.QuickJoinPlayers", "{0}/{1} çevrimiçi", "{0}/{1} online"),
            ("Main.QuickJoinOffline", "Çevrimdışı", "Offline"),
            ("Main.QuickJoinInvalid", "Geçersiz sunucu adresi.", "Invalid server address."),
            ("Main.QuickJoinExists", "Bu sunucu zaten ekli.", "This server is already added."),
            ("Main.QuickJoinFull", "En fazla 5 sunucu ekleyebilirsin.", "You can add up to 5 servers."),
            ("Tutorial.QuickJoinTitle", "Hızlı Katılım", "Quick Join"),
            ("Tutorial.QuickJoinText", "Sevdiğin sunucuları + ile buraya sabitle. Sunucu ikonuna tıklayınca oyun doğrudan o sunucuya bağlanarak açılır.", "Pin your favorite servers here with +. Click a server icon to launch straight into it."),
            ("Main.BehaviorTitle", "Başlatma Davranışı", "Launch Behavior"),
            ("Main.BehaviorDesc", "Oyun başladıktan sonra başlatıcı ne yapsın", "What to do with launcher after game starts"),
            ("Main.BehaviorKeepOpen", "Açık Tut", "Keep Open"),
            ("Main.BehaviorMinimize", "Küçült (Varsayılan)", "Minimize (Default)"),
            ("Main.BehaviorClose", "Kapat", "Close"),
            ("Main.LanguageTitle", "Dil", "Language"),
            ("Main.LanguageDesc", "Başlatıcı dilini seçin", "Select launcher language"),
            ("Main.ChangelogTitle", "Değişiklik Günlüğü", "Changelog"),
            ("Main.ChangelogDesc", "Nelian Launcher'ın son sürüm notları", "Latest release notes for Nelian Launcher"),
            ("Main.VersionInfoTitle", "Sürüm Bilgisi", "Version Info"),
            ("Main.FormsDesc", "Bu proje arayüzü çizmek için Nelian.Forms framework'ünü kullanıyor.", "This project uses the Nelian.Forms framework for rendering."),
            ("Main.AdvancedInfo", "Gelişmiş bilgi", "Advanced info"),
            ("Main.AdvancedInfoDesc", "Kullanılan kütüphaneler ve bağlanılan servisler", "Libraries in use and the services it connects to"),
            ("Main.AdvancedPackages", "Kütüphaneler", "Libraries"),
            ("Info.MojangVersions", "Mojang · sürümler", "Mojang · versions"),
            ("Info.MojangFiles", "Mojang · oyun dosyaları", "Mojang · game files"),
            ("Info.MojangLibraries", "Mojang · kütüphaneler", "Mojang · libraries"),
            ("Info.MojangAssets", "Mojang · ses ve dokular", "Mojang · assets"),
            ("Main.AdvancedServices", "Servisler ve API adresleri", "Services and API addresses"),
            ("Main.VersionInfoDesc", "Mevcut launcher sürümü", "Current launcher version"),
            ("Main.NoChangelog", "Değişiklik günlüğü bulunamadı.", "No changelog found."),
            ("Main.OpenLoggerTitle", "Oyun Başlatırken Günlük Yöneticisini Aç", "Open Logger When Launching"),
            ("Main.OpenLoggerDesc", "Oyun başlatıldığında otomatik olarak log konsolunu açar", "Automatically opens the log console when the game launches"),
            ("Main.RestartTitle", "Launcher'ı Yeniden Başlat", "Restart Launcher"),
            ("Main.RestartDesc", "Bir sorun mu var? Launcher'ı kapatıp tekrar açar.", "Having issues? Reloads the launcher."),
            ("Main.RestartButton", "Yeniden Başlat", "Restart"),
            ("Main.GpuTitle", "GPU Hızlandırma", "GPU Acceleration"),
            ("Main.GpuDesc", "Arayüz çizimini ve video çözmeyi daha çok ekran kartına kaydırır. Görsel bozukluk yaşarsan kapat. Launcher'ın yeniden başlatılması gerekir.", "Moves more of the interface rendering and video decoding to the GPU. Turn off if you see graphical glitches. Requires a launcher restart."),
            ("Main.GpuRestartPrompt", "GPU hızlandırma değişikliğinin uygulanması için launcher'ın yeniden başlatılması gerekiyor.", "The launcher needs to be restarted for the GPU acceleration change to take effect."),
            ("Main.PerfTitle", "Performans Modu", "Performance Mode"),
            ("Main.PerfDesc", "CPU ve GPU kullanımını azaltmak için bulanıklığı, saydamlığı, partikülleri ve 3D karakteri birlikte kapatır. Özellikle özel duvar kağıdı kullanırken işe yarar. Bunları tek tek Görünüm sekmesinden de kapatabilirsin.", "Turns off blur, transparency, particles and the 3D character together to reduce CPU and GPU usage, especially with custom wallpapers. You can also turn them off one by one in Appearance."),
            ("Main.RestartNow", "Şimdi Yeniden Başlat", "Restart Now"),
            ("Main.RestartLater", "Sonra", "Later"),
            ("AccountManager.NoAccounts", "Hesap bulunamadı. 'Hesap Ekle' butonuna tıklayarak hesap ekleyin.", "No accounts found. Click 'Add Account' to add one."),
            ("AccountManager.GettingReady", "Giriş yapılıyor...", "Getting things ready..."),
            ("AccountManager.AddAccount", "Hesap Ekle", "Add Account"),
            ("AccountManager.OfflineTitle", "Çevrimdışı hesap ekle", "Add offline account"),
            ("AccountManager.OfflineMode", "Çevrimdışı", "Offline"),
            ("AccountManager.Microsoft", "Microsoft", "Microsoft"),
            ("AccountManager.SelectAccountType", "Bir Hesap Seçin", "Choose an Account"),
            ("AccountManager.Username", "Kullanıcı adı", "Username"),
            ("AccountManager.Subtitle", "Microsoft ve çevrimdışı hesaplarını yönet", "Manage your Microsoft and offline accounts"),
            ("AccountManager.MicrosoftDesc", "Microsoft hesabınla giriş yap", "Sign in with your Microsoft account"),
            ("AccountManager.OfflineDesc", "Sadece bir kullanıcı adıyla oyna", "Play with just a username"),
            ("AccountManager.MicrosoftAccount", "Microsoft hesabı", "Microsoft account"),
            ("AccountManager.OfflineAccount", "Çevrimdışı hesap", "Offline account"),
            ("AccountManager.MicrosoftSection", "Microsoft hesapları", "Microsoft accounts"),
            ("AccountManager.OfflineSection", "Çevrimdışı hesaplar", "Offline accounts"),
            ("AccountManager.LastUsed", "Son kullanılan", "Last used"),
            ("AccountManager.SignIn", "Giriş yap", "Sign in"),
            ("AccountManager.Remove", "Kaldır", "Remove"),
            ("AccountManager.RemoveConfirm", "Kaldırılsın mı?", "Remove?"),
            ("AccountManager.EmptyTitle", "Henüz hesap yok", "No accounts yet"),
            ("AccountManager.EmptyDesc", "Oynamaya başlamak için bir Microsoft ya da çevrimdışı hesap ekle.", "Add a Microsoft or offline account to start playing."),
            ("AccountManager.OfflineDescription", "Bu ad oyunda ve sunucularda görünür. Çevrimdışı hesaplar premium (online-mode) sunuculara giremez.", "This name is shown in game and on servers. Offline accounts can't join online-mode servers."),
            ("AccountManager.UsernameHint", "3–16 karakter: harf, rakam ve _", "3–16 characters: letters, numbers and _"),
            ("AccountManager.InvalidUsername", "Geçersiz kullanıcı adı. 3–16 karakter: harf, rakam ve _", "Invalid username. Use 3–16 letters, numbers or _"),
            ("AccountControl.Login", "Giriş Yap", "Login"),
            ("AccountControl.Remove", "İptal", "Cancel"),

            ("Logs.Text", "Günlük Yöneticisi", "Log Manager"),
            ("logs.coppied", "Kopyalandı", "Copied"),
            ("logs.copy", "Kopyala", "Copy"),
            ("logs.export", "Dışa Aktar", "Export"),
            ("Main.Back", "Geri", "Back"),
            ("AccountManager.Cancel", "İptal", "Cancel"),
            ("AccountManager.DeviceCodeText", "Tarayıcında bir giriş sayfası açıldı. Kod isterse aşağıdakini gir, sonra Microsoft hesabınla giriş yap.\nİşlem bitince bu pencere kendiliğinden kapanır.", "A sign-in page opened in your browser. If it asks for a code, enter the one below, then sign in with your Microsoft account.\nThis window closes by itself when you are done."),
            ("AccountManager.DeviceCodeExpired", "Giriş kodunun süresi doldu. Tekrar dene.", "The sign-in code expired. Try again."),
            ("logs.openlatest", "En Son Günlüğü Aç", "Open Latest Log"),
            ("logs", "Günlükler", "Open Logs"),
            ("logs.all", "Tümü", "All"),
            ("logs.errors", "Hatalar", "Errors"),
            ("logs.warnings", "Uyarılar", "Warnings"),
            ("logs.search", "Loglarda ara", "Search logs"),
            ("logs.jump", "En alta git", "Jump to latest"),
            ("logs.lines", "{0} satır", "{0} lines"),
            ("logs.empty", "Henüz log yok.", "No log lines yet."),
            ("logs.nomatch", "Eşleşen satır yok.", "No matching lines."),

            ("Modrinth.PackFilter", "Modrinth Pack (.mrpack)|*.mrpack", "Modrinth Pack (.mrpack)|*.mrpack"),
            ("Modrinth.SelectPack", "Modrinth Pack Seç", "Select Modrinth Pack"),
            ("Modrinth.ReadingPack", "Paket okunuyor...", "Reading pack..."),
            ("Modrinth.ScanningFile", "Dosya taranıyor", "Scanning file"),
            ("Modrinth.Complete", "Tamamlandı!", "Complete!"),
            ("Modrinth.InstanceCreated", "Profil başarıyla oluşturuldu", "Instance successfully created"),
            ("Modrinth.Error", "Hata!", "Error!"),
            ("Modrinth.ErrorMessage", "Hata: {0}", "Error: {0}"),
            ("Modrinth.NoInstances", "Henüz profil yok.\nYeni bir profil oluştur ya da bir .mrpack içe aktar.", "No instances yet.\nCreate a new instance or import a .mrpack."),
            ("Modrinth.Fabric", "Fabric", "Fabric"),
            ("Modrinth.Forge", "Forge", "Forge"),
            ("Modrinth.Quilt", "Quilt", "Quilt"),
            ("Modrinth.VersionFormat", "{0}  -  {1} {2}", "{0}  -  {1} {2}"),
            ("Modrinth.Preparing", "Hazırlanıyor...", "Preparing..."),
            ("Modrinth.NoSessionFound", "Oturum bulunamadı! Lütfen önce giriş yapın.", "No session found! Please log in first."),
            ("Modrinth.Crashed", "Oyun çöktü!", "Game crashed!"),
            ("Modrinth.Closed", "Kapatıldı", "Closed"),
            ("Modrinth.Running", "Çalışıyor", "Running"),
            ("Modrinth.LaunchError", "Başlatma Hatası:\n{0}", "Launch Error:\n{0}"),
            ("Modrinth.DeleteTitle", "Instance silinsin mi?", "Delete instance?"),
            ("Modrinth.DeleteText", "\"{0}\" ve içindeki bütün dünyalar, modlar ve ayarlar kalıcı olarak silinecek. Bu işlem geri alınamaz.", "\"{0}\" and all of its worlds, mods and settings will be permanently deleted. This can't be undone."),
            ("Modrinth.DeleteConfirm", "'{0}' silinsin mi?\n\nBu işlem geri alınamaz!", "Delete '{0}'?\n\nThis action cannot be undone!"),
            ("Modrinth.DeleteTitle", "Profili Sil", "Delete Instance"),
            ("Modrinth.SetIcon", "Simge Ekle", "Set Icon"),
            ("Modrinth.ChangeIcon", "Simgeyi Değiştir", "Change Icon"),
            ("Modrinth.RemoveIcon", "Simgeyi Kaldır", "Remove Icon"),
            ("Modrinth.IconFilter", "Resimler", "Images"),
            ("Modrinth.IconFailed", "Bu resim kullanılamadı.", "This image can't be used."),
            ("Modrinth.RenameTitle", "Yeniden Adlandır", "Rename Instance"),
            ("Modrinth.RenameExists", "'{0}' adında bir profil zaten var.", "An instance named '{0}' already exists."),
            ("Modrinth.RenameInUse", "Klasör kullanımda. Oyunu kapatıp tekrar dene.", "Folder is in use. Close the game and try again."),
            ("Modrinth.RenameError", "Yeniden adlandırılamadı: {0}", "Rename failed: {0}"),
            ("Modrinth.Rename", "Yeniden Adlandır", "Rename"),
            ("Modrinth.CreateInstance", "Profil Oluştur", "Create Instance"),
            ("Modrinth.ImportPack", ".mrpack İçe Aktar", "Import .mrpack"),
            ("Modrinth.ExportPack", ".mrpack Olarak Dışa Aktar", "Export as .mrpack"),
            ("Modrinth.Name", "İsim", "Name"),
            ("Modrinth.Loader", "Mod Yükleyici", "Loader"),
            ("Modrinth.GameVersion", "Minecraft Sürümü", "Minecraft Version"),
            ("Modrinth.LoaderVersion", "Yükleyici Sürümü", "Loader Version"),
            ("Modrinth.Create", "Oluştur", "Create"),
            ("Modrinth.NoVersions", "Sürüm bulunamadı", "No versions found"),
            ("Modrinth.VersionsError", "Sürümler alınamadı: {0}", "Could not load versions: {0}"),
            ("Modrinth.CreateInvalid", "Tüm alanları doldur.", "Fill in all fields."),
            ("Modrinth.CreateError", "Profil oluşturulamadı: {0}", "Could not create instance: {0}"),
            ("Modrinth.Exporting", "Dışa aktarılıyor", "Exporting"),
            ("Modrinth.Exported", "'{0}' dışa aktarıldı", "Exported '{0}'"),
            ("Modrinth.ExportError", "Dışa aktarılamadı: {0}", "Export failed: {0}"),
            ("Modrinth.OpenFolder", "Klasörü Aç", "Open Folder"),
            ("Modrinth.LoadingContent", "Yükleniyor...", "Loading..."),
            ("Modrinth.NoContentFiles", "Bu klasörde dosya bulunamadı", "No files found in this folder"),
            ("Modrinth.TabMods", "Modlar", "Mods"),
            ("Modrinth.TabModpacks", "Mod Paketleri", "Modpacks"),
            ("Modrinth.TabResourcepacks", "Kaynak Paketleri", "Resource Packs"),
            ("Modrinth.TabShaders", "Shaderlar", "Shaders"),
            ("Modrinth.ContentLoadError", "İçerik yüklenirken hata oluştu: {0}", "Error loading content: {0}"),
            ("Modrinth.ToggleError", "Dosya durumu değiştirilemedi: {0}", "Could not toggle file state: {0}"),
            ("Modrinth.InstancesSubtitle", "Profillerini yönet", "Manage your instances"),
            ("Modrinth.SearchPlaceholder", "Mod, modpack, resource pack veya shader ara...", "Search for mods, modpacks, resource packs or shaders..."),
            ("Modrinth.Loader", "Mod Yükleyici", "Mod Loader"),
            ("Modrinth.All", "Tümü", "All"),
            ("Modrinth.Install", "Kur", "Install"),
            ("Modrinth.Update", "Güncelle", "Update"),
            ("Modrinth.Play", "Oyna", "Play"),
            ("Modrinth.SearchContent", "Ara...", "Search..."),
            ("Modrinth.EnabledCount", "{0} / {1} açık", "{0} of {1} enabled"),
            ("Modrinth.NoMatches", "Eşleşen yok.", "No matches."),
            ("Modrinth.LinkTitle", "Tarayıcıda açılsın mı?", "Open in browser?"),
            ("Modrinth.LinkText", "Şu adrese gönderileceksiniz:", "You'll be sent to this address:"),
            ("Modrinth.LinkOpen", "Aç", "Open"),
            ("Modrinth.TabDescription", "Açıklama", "Description"),
            ("Modrinth.TabVersions", "Sürümler", "Versions"),
            ("Modrinth.TabGallery", "Galeri", "Gallery"),
            ("Modrinth.OpenOnModrinth", "Modrinth'te aç", "Open on Modrinth"),
            ("Modrinth.Followers", "takipçi", "followers"),
            ("Modrinth.Published", "Yayınlandı", "Published"),
            ("Modrinth.UpdatedAt", "Güncellendi", "Updated"),
            ("Modrinth.License", "Lisans", "License"),
            ("Modrinth.Info", "Bilgi", "Information"),
            ("Modrinth.Compatibility", "Uyumluluk", "Compatibility"),
            ("Modrinth.MinecraftVersions", "Minecraft sürümleri", "Minecraft versions"),
            ("Modrinth.Loaders", "Yükleyiciler", "Loaders"),
            ("Modrinth.Environment", "Ortam", "Environment"),
            ("Modrinth.ClientSide", "İstemci", "Client"),
            ("Modrinth.ServerSide", "Sunucu", "Server"),
            ("Modrinth.Required", "Gerekli", "Required"),
            ("Modrinth.Optional", "İsteğe bağlı", "Optional"),
            ("Modrinth.Unsupported", "Desteklenmiyor", "Unsupported"),
            ("Modrinth.Categories", "Kategoriler", "Categories"),
            ("Modrinth.Links", "Bağlantılar", "Links"),
            ("Modrinth.Creators", "Geliştiriciler", "Creators"),
            ("Modrinth.LinkSource", "Kaynak kod", "Source code"),
            ("Modrinth.LinkIssues", "Sorun bildir", "Report issues"),
            ("Modrinth.LinkWiki", "Wiki", "Wiki"),
            ("Modrinth.LinkDiscord", "Discord", "Discord"),
            ("Modrinth.LinkDonate", "Bağış yap", "Donate"),
            ("Modrinth.Release", "Kararlı", "Release"),
            ("Modrinth.Beta", "Beta", "Beta"),
            ("Modrinth.Alpha", "Alfa", "Alpha"),
            ("Modrinth.CompatibleOnly", "Sadece uyumlu", "Compatible only"),
            ("Modrinth.NoVersionsMatch", "Uyumlu sürüm yok.", "No matching versions."),
            ("Modrinth.NoDescription", "Açıklama yok.", "No description."),
            ("Modrinth.ShowMore", "Daha fazla göster", "Show more"),
            ("Modrinth.SearchFailed", "Modrinth araması başarısız: {0}", "Modrinth search failed: {0}"),
            ("Modrinth.ProjectNotFound", "Proje bulunamadı (ID: {0}). Proje silinmiş veya gizlenmiş olabilir.", "Project not found (ID: {0}). It may have been deleted or hidden."),
            ("Modrinth.ApiReadFailedRetry", "API yanıtı okunamadı: {0}. Lütfen daha sonra tekrar deneyin.", "Couldn't read the API response: {0}. Please try again later."),
            ("Modrinth.ApiReadFailed", "API yanıtı okunamadı: {0}", "Couldn't read the API response: {0}"),
            ("Modrinth.NetworkError", "Ağ hatası: {0}", "Network error: {0}"),
            ("Modrinth.VersionNotFound", "Sürüm bulunamadı (ID: {0})", "Version not found (ID: {0})"),
            ("Modrinth.InvalidPackPath", "Geçersiz dosya yolu: {0}", "Invalid file path: {0}"),
            ("Modrinth.PackIndexMissing", "modrinth.index.json bulunamadı", "modrinth.index.json not found"),
            ("Modrinth.PackIndexUnreadable", "modrinth.index.json okunamadı", "Couldn't read modrinth.index.json"),
            ("Modrinth.PackFileMissing", "Dosya bulunamadı", "File not found"),
            ("Modrinth.CreatingInstance", "Instance oluşturuluyor", "Creating instance"),
            ("Modrinth.InstallComplete", "Kurulum tamamlandı", "Installation complete"),
            ("Modrinth.FileDownloadFailed", "İndirilemedi: {0}", "Couldn't download: {0}"),
            ("Modrinth.CopyingOverrides", "Overrides kopyalanıyor {0}/{1}", "Copying overrides {0}/{1}"),
            ("Modrinth.InstallingLoader", "Mod yükleyici kuruluyor...", "Installing the mod loader..."),
            ("Modrinth.LoaderInstalled", "Mod yükleyici kuruldu", "Mod loader installed"),
            ("Modrinth.DownloadingFiles", "Dosyalar indiriliyor {0}/{1}", "Downloading files {0}/{1}"),
            ("Splash.MovingGameFiles", "Oyun dosyaları .minecraft klasörüne taşınıyor...", "Moving game files to the .minecraft folder..."),
            ("Safety.PackTitle", "Doğrulanmamış dosyalar", "Unverified files"),
            ("Safety.PackIntro", "\"{0}\" paketi Modrinth'in doğrulamadığı dosyalar içeriyor. Bunlar bilgisayarında kod çalıştırabilir:", "The pack \"{0}\" contains files Modrinth hasn't verified. They can run code on your computer:"),
            ("Safety.FileTitle", "Modrinth dışından indirme", "Download from outside Modrinth"),
            ("Safety.FileIntro", "Bu dosya Modrinth'in kendi sunucusundan gelmiyor ya da doğrulanamıyor:", "This file doesn't come from Modrinth's own servers or can't be verified:"),
            ("Safety.From", "{0} adresinden", "from {0}"),
            ("Safety.InPack", "paketin içinde", "inside the pack"),
            ("Safety.AndMore", "ve {0} dosya daha", "and {0} more"),
            ("Safety.Warning", "Sadece kaynağına güveniyorsan devam et.", "Only continue if you trust where it came from."),
            ("Safety.Continue", "Yine de devam et", "Continue anyway"),
            ("Safety.SkipOne", "Bu dosya olmadan devam et", "Continue without this file"),
            ("Safety.SkipMany", "Bu dosyalar olmadan devam et", "Continue without these files"),
            ("Safety.Cancel", "İptal", "Cancel"),
            ("Safety.Declined", "Kurulum iptal edildi.", "Installation cancelled."),
            ("Safety.NotHttps", "{0} güvenli olmayan bir adresten geliyor, indirilmedi.", "{0} comes from an insecure address and wasn't downloaded."),
            ("Safety.HashMismatch", "{0} doğrulanamadı (hash uyuşmuyor), silindi.", "{0} failed verification (hash mismatch) and was removed."),
            ("Modrinth.LaunchUnavailable", "Başlatıcı henüz hazır değil, tekrar dene.", "The launcher isn't ready yet, try again."),
            ("Modrinth.Import", "İçe Aktar", "Import"),
            ("Modrinth.NoResults", "Sonuç bulunamadı.", "No results found."),
            ("Modrinth.Downloads", "indirme", "downloads"),
            ("Modrinth.InstallFailed", "Kurulum başarısız: {0}", "Install failed: {0}"),
            ("Modrinth.SelectInstance", "Önce bir profil seçmelisiniz.", "Please select an instance first."),
            ("Modrinth.RunningNoMods", "Bu profil şu an açık. Mod kurmak için oyunu kapat; shader ve doku paketleri kurulabilir.", "This instance is running. Close the game to install mods; shaders and resource packs can be installed now."),
            ("Modrinth.NeedsLoader", "Bu profilde mod yükleyici yok (Vanilla). Mod kurmak için Fabric, Forge, NeoForge ya da Quilt profili seç.", "This instance has no mod loader (Vanilla). Pick a Fabric, Forge, NeoForge or Quilt instance to install mods."),
            ("Modrinth.WrongLoader", "Bu sürüm, profilin yükleyicisiyle ({0}) çalışmaz.", "This version doesn't work with the instance's loader ({0})."),
            ("Modrinth.DepsMissing", "Kuruldu, ama şu gerekli modlar bu profil için bulunamadı: {0}", "Installed, but these required mods have no version for this instance: {0}"),
            ("Modrinth.NoCompatibleFile", "Bu profilin sürümüyle uyumlu bir dosya bulunamadı.", "No compatible file found for this instance version."),
            ("Modrinth.AllVersions", "Tüm Sürümler", "All Versions"),
            ("Modrinth.Discover", "Modrinth içinde Ara", "Search in Modrinth"),
            ("Modrinth.NextPage", "▶", "▶"),
            ("Modrinth.PrevPage", "◀", "◀"),
            ("Modrinth.PageInfo", "Sayfa {0} / {1}", "Page {0} / {1}"),

            ("Skins.Subtitle", "Skinini ve pelerinini yönet", "Manage your skin and cape"),
            ("Skins.SaveToLibrary", "Kütüphaneye kaydet", "Save to library"),
            ("Skins.Capes", "Pelerinler", "Capes"),
            ("Skins.Cape", "Pelerin", "Cape"),
            ("Skins.NoCape", "Yok", "None"),
            ("Skins.Library", "Kayıtlı skinler", "Saved skins"),
            ("Skins.Upload", "Skin yükle", "Upload skin"),
            ("Skins.Empty", "Henüz kayıtlı skin yok. Bir skin yükle ya da mevcut skinini kaydet.", "No saved skins yet. Upload a skin or save your current one."),
            ("Skins.Apply", "Uygula", "Apply"),
            ("Skins.Classic", "Classic", "Classic"),
            ("Skins.Slim", "Slim", "Slim"),
            ("Skins.NameHolder", "Skin adı", "Skin name"),
            ("Skins.Cancel", "İptal", "Cancel"),
            ("Modrinth.Downloading", "İndiriliyor", "Downloading"),
            ("Modrinth.Installed", "İndirme tamamlandı", "Download complete"),
            ("Modrinth.InstalledBadge", "Kurulu", "Installed"),
            ("Skins.ModalTitle", "Skin detayları", "Skin details"),
            ("Skins.Locked", "Skin yönetimi için Microsoft hesabı gerekir.", "A Microsoft account is required to manage skins."),
            ("Skins.Applied", "Skin uygulandı.", "Skin applied."),
            ("Skins.Saved", "Kütüphaneye kaydedildi.", "Saved to library."),
            ("Skins.Deleted", "Skin silindi.", "Skin deleted."),
            ("Skins.CapeChanged", "Pelerin güncellendi.", "Cape updated."),
            ("Skins.InvalidFile", "Skin 64x64 veya 64x32 boyutunda bir PNG olmalı.", "Skin must be a 64x64 or 64x32 PNG."),

            ("Tutorial.SkinsText", "Skinini ve pelerinini değiştir, favori skinlerini kaydet.", "Change your skin and cape, and keep your favorite skins saved."),
            ("Tutorial.Back", "Geri", "Back"),
            ("Tutorial.Skip", "Geç", "Skip"),
            ("Tutorial.Next", "İleri", "Next"),
            ("Tutorial.ProfileTitle", "Hesabın", "Your Account"),
            ("Tutorial.ProfileText", "Karekterin ve adın burada. Tıklayıp hesap ekleyebilir, değiştirebilir veya silebilirsin.", "Your skin and name live here. Click it to add, switch or remove accounts."),
            ("Tutorial.LaunchTitle", "Başlat", "Launch"),
            ("Tutorial.LaunchText", "Oyunu başlatır. Oyun açıkken 'Oyunu Kapat' olarak değişir ve oyunu zorla kapatır. Kısayol: Enter.", "Starts the game. While it's running this turns into Kill, which force-closes it. Press Enter as a shortcut."),
            ("Tutorial.LogsText", "Canlı log penceresini açar. Oyun çökerse veya açılmazsa işe yarar.", "Opens the live log window. Useful when the game crashes or won't start."),
            ("Tutorial.SettingsText", "Bellek, sunucu, başlatma davranışı, arkaplan, performans ve geri kalan her şey burada.", "Memory, server, launch behavior, wallpaper, performance and everything else lives here."),
            ("Tutorial.InstancesText", "Modrinth'e göz at ve kendi profillerini yönet.", "Browse Modrinth and manage your own instances."),
            ("Tutorial.MemoryText", "Oyuna verilen RAM miktarı. Ayarlardan değiştirmek için tıkla.", "How much RAM the game gets. Click to change it in Settings."),
            ("Tutorial.ServerText", "Oynadığın sunucu. Ayarlardan değiştirmek için tıkla.", "The server you play on. Click to change it in Settings."),
            ("Tutorial.S1Title", "Sürüm ve Tür", "Version & Type"),
            ("Tutorial.S1Text", "Version kartına basıp Sürüm tipine çevir, sonra Nelian veya Vanilla seç.", "Tap the Version card to flip it into Version Type, then choose Nelian or Vanilla."),
            ("Tutorial.S2Title", "Sürüm Seçici", "Version Picker"),
            ("Tutorial.S2Text", "Vanilla seçiliyken 'Başlat' düğmesinin yanında sürüm seçici açılır. Her değişiklik anında kaydedilir.", "With Vanilla selected, a version picker slides in next to Launch. Every change is saved instantly."),
            ("Setup.WelcomeTitle", "Nelian'a hoş geldin", "Welcome to Nelian"),
            ("Setup.WelcomeText", "Birkaç şeyi birlikte ayarlayalım. Bir dakikadan kısa sürer, hepsini sonra Ayarlar'dan değiştirebilirsin.", "Let's set up a few things together. It takes less than a minute, and you can change all of it later in Settings."),
            ("Setup.Language", "Dil", "Language"),
            ("Setup.VersionTitle", "Hangi Nelian?", "Which Nelian?"),
            ("Setup.VersionText", "Ana sayfadaki sürüm kartından istediğin zaman değiştirebilirsin.", "You can switch any time from the version card on the home page."),
            ("Setup.Version", "Sürüm", "Version"),
            ("Setup.Ver189", "Klasik PvP. Optimize, bütün Nelian modlarıyla.", "Classic PvP. Optimized, with every Nelian mod."),
            ("Setup.Ver121", "Güncel Minecraft, Celeritas renderer ile.", "Modern Minecraft with the Celeritas renderer."),
            ("Setup.MemoryTitle", "Bellek", "Memory"),
            ("Setup.MemoryText", "Minecraft'ın kullanabileceği RAM. Bilgisayarında {0} var.", "How much RAM Minecraft can use. Your computer has {0}."),
            ("Setup.MemoryFor", "Minecraft için", "for Minecraft"),
            ("Setup.MemoryHint", "Fazlası her zaman daha hızlı değil; bilgisayarın geri kalanına da yer bırak.", "More isn't always faster. Leave some for the rest of your computer."),
            ("Setup.Recommended", "önerilen", "recommended"),
            ("Setup.LookTitle", "Senin tarzın", "Make it yours"),
            ("Setup.LookText", "Bir duvar kağıdı ve tema seç. Videolar da olur.", "Pick a wallpaper and a theme. Videos work too."),
            ("Setup.Wallpaper", "Duvar kağıdı", "Wallpaper"),
            ("Setup.Default", "Varsayılan", "Default"),
            ("Setup.AddWallpaper", "Kendi dosyan", "Add your own"),
            ("Setup.Theme", "Tema", "Theme"),
            ("Setup.ThemeDefault", "Nelian", "Nelian"),
            ("Setup.ThemeOled", "OLED Siyah", "OLED Black"),
            ("Setup.ThemeGraphite", "Grafit", "Graphite"),
            ("Setup.PrefsTitle", "Son birkaç şey", "A couple more things"),
            ("Setup.PrefsText", "Sen oynarken launcher'ın ne yapacağını seç.", "Choose what the launcher does while you play."),
            ("Setup.RpcTitle", "Discord durumu", "Discord status"),
            ("Setup.RpcText", "Discord'da ne oynadığını göster.", "Show what you're playing on Discord."),
            ("Setup.Behavior", "Oyun başlayınca", "When the game starts"),
            ("Setup.KeepOpen", "Açık kalsın", "Keep open"),
            ("Setup.Minimize", "Küçült", "Minimize"),
            ("Setup.Close", "Kapat", "Close"),
            ("Setup.DoneTitle", "Her şey hazır", "You're all set"),
            ("Setup.DoneText", "Her sayfa ilk açıldığında kısa bir tanıtım gösterir. Tekrar görmek için F1'e bas.", "Each page shows a short tour the first time you open it. Press F1 to see it again."),
            ("Setup.Back", "Geri", "Back"),
            ("Setup.Continue", "Devam", "Continue"),
            ("Setup.Start", "Başla", "Get started"),
            ("Update.Title", "Güncelleme var", "Update available"),
            ("Update.Sub", "Yeni sürümler hazır.", "New versions are ready."),
            ("Update.Launcher", "Launcher güncellemesi - sürüm {0}", "Launcher Update - version {0}"),
            ("Update.LauncherNoVer", "Launcher güncellemesi", "Launcher Update"),
            ("Update.Client", "Nelian Client {0}, Minecraft {1} güncellemesi", "Nelian Client {0} update for Minecraft {1}"),
            ("Update.ClientNoVer", "Nelian Client, Minecraft {0} güncellemesi", "Nelian Client update for Minecraft {0}"),
            ("Update.Question", "Seçili güncellemeler şimdi yüklensin mi?", "Install the selected updates now?"),
            ("Update.Install", "Şimdi yükle", "Install now"),
            ("Update.Later", "Sonra", "Later"),
            ("Update.ForceTitle", "Güncelleme gerekli", "Update required"),
            ("Update.ForceSub", "Bu güncellemeyi yapmadan launcher'ı kullanamazsın.", "You can't use the launcher without this update."),
            ("Update.ForceQuestion", "Güncelleme şimdi indirilsin mi?", "Download the update now?"),
            ("Update.Download", "İndir", "Download"),
            ("Update.Exit", "Çıkış yap", "Exit"),
            ("Update.OldWarning", "Sende {0} sürümü var. {1} altındaki sürümler yakında kullanılamayacak.", "You have version {0}. Versions older than {1} will stop working soon."),
            ("Update.WhatsNew", "Yenilikler", "What's new"),
            ("Update.Downloading", "{0} indiriliyor...", "Downloading {0}..."),
            ("Tour.Accounts.AddTitle", "Hesap ekle", "Add an account"),
            ("Tour.Accounts.AddText", "Microsoft ile giriş yap ya da çevrimdışı bir hesap oluştur.", "Sign in with Microsoft or create an offline account."),
            ("Tour.Accounts.ListTitle", "Hesapların", "Your accounts"),
            ("Tour.Accounts.ListText", "Eklediğin her hesap burada. Devam etmek için birinde Giriş'e bas.", "Every account you add shows up here. Press Login on one to continue."),
            ("Tour.Instances.DiscoverTitle", "Modrinth içinde ara", "Search in Modrinth"),
            ("Tour.Instances.DiscoverText", "Modrinth'teki modlara, mod paketlerine, doku paketlerine ve shader'lara göz at.", "Browse mods, modpacks, resource packs and shaders on Modrinth."),
            ("Tour.Instances.AddTitle", "Yeni profil", "New instance"),
            ("Tour.Instances.AddText", "Kendi loader'ı ve Minecraft sürümü olan bir profil oluştur.", "Create an instance with its own loader and Minecraft version."),
            ("Tour.Instances.ListTitle", "Profillerin", "Your instances"),
            ("Tour.Instances.ListText", "Oluşturduğun ve indirdiğin profiller burada. Kartından başlatabilir, yeniden adlandırabilir ya da silebilirsin.", "Instances you create or download live here. Launch, rename or delete them from their card."),
            ("Tour.Discover.SearchTitle", "Ara", "Search"),
            ("Tour.Discover.SearchText", "Modrinth'te aramak için yaz.", "Type to search Modrinth."),
            ("Tour.Discover.InstTitle", "Nereye kurulsun", "Install to"),
            ("Tour.Discover.InstText", "İndirdiklerin bu profile kurulur.", "Whatever you download is installed into this instance."),
            ("Tour.Discover.VerTitle", "Oyun sürümü", "Game version"),
            ("Tour.Discover.VerText", "Sadece bu Minecraft sürümüyle çalışan projeler gösterilir.", "Only projects that work with this Minecraft version are shown."),
            ("Tour.Discover.TabsTitle", "Kategoriler", "Categories"),
            ("Tour.Discover.TabsText", "Modlar, mod paketleri, doku paketleri ve shader'lar arasında geçiş yap.", "Switch between mods, modpacks, resource packs and shaders."),
            ("Tour.Discover.LoaderTitle", "Loader", "Loader"),
            ("Tour.Discover.LoaderText", "Sonuçları mod loader'a göre filtrele.", "Filter the results by mod loader."),
            ("Tour.Discover.ResultsTitle", "Sonuçlar", "Results"),
            ("Tour.Discover.ResultsText", "Sonuçlar burada. Bir proje seçip kurabilirsin.", "Results show up here. Pick a project to install it."),
            ("Tour.Skins.PreviewTitle", "Skinin", "Your skin"),
            ("Tour.Skins.PreviewText", "Şu an giydiğin skin. Kütüphaneye kaydedip sonra tekrar kullanabilirsin.", "The skin you're wearing right now. Save it to your library to use it again later."),
            ("Tour.Skins.CapesTitle", "Pelerinler", "Capes"),
            ("Tour.Skins.CapesText", "Hesabının sahip olduğu pelerinlerden birini seç.", "Pick one of the capes your account owns."),
            ("Tour.Skins.LibraryTitle", "Kayıtlı skinler", "Saved skins"),
            ("Tour.Skins.LibraryText", "Skin yükle ve burada sakla. Birinde Uygula'ya basınca hemen giyersin.", "Upload skins and keep them here. Press Apply on one to wear it."),
            ("Tour.Settings.TabsTitle", "Bölümler", "Sections"),
            ("Tour.Settings.TabsText", "Ayarlar dört sekmede. Her değişiklik anında kaydedilir.", "Settings are in four tabs. Every change is saved right away."),
            ("Tour.Settings.MemoryTitle", "Bellek", "Memory"),
            ("Tour.Settings.MemoryText", "Minecraft'a verilen RAM. İstediğin zaman buradan değiştir.", "How much RAM Minecraft gets. Change it here any time."),
            ("Tour.Settings.JavaTitle", "Java", "Java"),
            ("Tour.Settings.JavaText", "Kendi Java'nı kullanmak istersen buradan seç. Otomatik çoğu zaman en iyisi.", "Pick your own Java here if you want to. Automatic is usually best."),
            ("Tour.Settings.LookTitle", "Görünüm", "Appearance"),
            ("Tour.Settings.LookText", "Vurgu rengi, tema, bulanıklık, saydamlık ve duvar kağıtları.", "Accent color, theme, blur, transparency and wallpapers."),
            ("Tour.Settings.SaveTitle", "Otomatik kayıt", "Saved automatically"),
            ("Tour.Settings.SaveText", "Her değişiklik anında kaydedilir. Bununla ana sayfaya dön.", "Every change is saved right away. Use this to go back."),
        };

        private static readonly Dictionary<string, (string TR, string EN)> Strings = BuildStrings();

        /// <summary>
        /// Debug builds only: writes every text (aliases included) to the project's strings.json, which Cheren's
        /// designer reads so the forms show words instead of "@key"s. Rewritten only when something changed.
        /// </summary>
        [System.Diagnostics.Conditional("DEBUG")]
        public static void ExportDesignStrings()
        {
            try
            {
                string? dir = AppContext.BaseDirectory;
                for (int i = 0; i < 6 && dir != null && !Directory.EnumerateFiles(dir, "*.csproj").Any(); i++)
                    dir = Path.GetDirectoryName(dir.TrimEnd(Path.DirectorySeparatorChar));
                if (dir == null || !Directory.EnumerateFiles(dir, "*.csproj").Any()) return;
                var en = new SortedDictionary<string, string>(StringComparer.Ordinal);
                var tr = new SortedDictionary<string, string>(StringComparer.Ordinal);
                foreach (var (k, v) in Strings) { en[k] = v.EN; tr[k] = v.TR; }
                foreach (var (alias, key) in Aliases)
                    if (Strings.TryGetValue(key, out var v) && !en.ContainsKey(alias)) { en[alias] = v.EN; tr[alias] = v.TR; }
                string json = System.Text.Json.JsonSerializer.Serialize(new Dictionary<string, object>
                {
                    ["_comment"] = "Design-time texts for Cheren's designer, written by LanguageManager.ExportDesignStrings (debug runs).",
                    ["en"] = en,
                    ["tr"] = tr
                }, new System.Text.Json.JsonSerializerOptions { WriteIndented = true, Encoder = System.Text.Encodings.Web.JavaScriptEncoder.UnsafeRelaxedJsonEscaping });
                string file = Path.Combine(dir, "strings.json");
                if (!File.Exists(file) || File.ReadAllText(file) != json) File.WriteAllText(file, json);
            }
            catch { /* a design aid: never break the launcher */ }
        }

        private static Dictionary<string, (string TR, string EN)> BuildStrings()
        {
            var dict = new Dictionary<string, (string TR, string EN)>(StringComparer.OrdinalIgnoreCase);
            foreach (var (key, tr, en) in Table)
            {
                if (!dict.TryAdd(key, (tr, en)))
                  Debug.WriteLine("[LanguageManager] Duplicate key: " + key);
            }
            return dict;
        }

        static LanguageManager()
        {
            LoadLanguage();
        }

        private static void LoadLanguage()
        {
            try
            {
                if (File.Exists(LanguageFilePath))
                {
                    string lang = File.ReadAllText(LanguageFilePath).Trim().ToLower();
                    if (lang == "tr" || lang == "en")
                    {
                        _currentLanguage = lang;
                        return;
                    }
                }
            }
            catch(Exception ex) { Debug.WriteLine("Something went wrong on LanguageManager.cs/LoadLanguage " + ex); Logger.LogWarning("Something went wrong on LanguageManager.cs / LoadLanguage " + ex); }
            _currentLanguage = "en";
        }

        public static void SetLanguage(string lang)
        {
            if (lang != "tr" && lang != "en")
                lang = "en";

            _currentLanguage = lang;

            try
            {
                string dir = Path.GetDirectoryName(LanguageFilePath);
                if (!string.IsNullOrEmpty(dir))
                    Directory.CreateDirectory(dir);
                File.WriteAllText(LanguageFilePath, lang);
            }
            catch (Exception ex) { Debug.WriteLine("Something went wrong on LanguageManager.cs/SetLanguage " + ex); Logger.LogWarning("Something went wrong on LanguageManager.cs/SetLanguage " + ex); }
        }

        public static string Get(string key)
        {
          
            if (Aliases.TryGetValue(key, out string canonical))
                key = canonical;

            if (Strings.TryGetValue(key, out var value))
                return _currentLanguage == "tr" ? value.TR : value.EN;
            return _currentLanguage == "tr"
                ? "Çeviri bulunamadı, lütfen bildirin! " + key
                : "No translation found, please report! " + key;
           
        }

        /// <summary>The string in the current language, or <paramref name="fallback"/> when the key is missing.</summary>
        public static string Get(string key, string fallback)
        {
            if (Aliases.TryGetValue(key, out string canonical))
                key = canonical;
            if (!Strings.TryGetValue(key, out var value))
                return fallback;
            string v = _currentLanguage == "tr" ? value.TR : value.EN;
            return string.IsNullOrEmpty(v) ? fallback : v;
        }

        /// <summary>The string in a given language ("tr" or "en"), regardless of the current one.</summary>
        public static string GetIn(string key, string lang)
        {
            if (Aliases.TryGetValue(key, out string canonical))
                key = canonical;
            return Strings.TryGetValue(key, out var value) ? (lang == "tr" ? value.TR : value.EN) : key;
        }

        public static string GetFormatted(string key, params object[] args)
        {
            string template = Get(key);
            return string.Format(template, args);
        }
    }
}