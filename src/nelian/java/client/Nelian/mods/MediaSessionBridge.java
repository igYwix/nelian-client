package client.Nelian.mods;

import java.awt.image.BufferedImage;
import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import javax.imageio.ImageIO;

public final class MediaSessionBridge {
    private static volatile String title = "";
    private static volatile String artist = "";
    private static volatile String application = "";
    private static volatile String playback = "";
    private static volatile long positionMs = 0L;
    private static volatile long durationMs = 0L;
    private static volatile BufferedImage thumbnail;
    private static volatile int thumbnailVersion = 0;
    private static volatile String trackKey = "";
    private static volatile boolean started;
    private static Process process;
    // checked once: the HUD calls startIfNeeded() every frame
    private static final boolean WINDOWS = System.getProperty("os.name", "").toLowerCase(java.util.Locale.ROOT).contains("windows");

    private static final String SCRIPT =
        "$ErrorActionPreference='SilentlyContinue';[Console]::OutputEncoding=New-Object System.Text.UTF8Encoding($false);" +
        "Add-Type -AssemblyName System.Runtime.WindowsRuntime;" +
        "[Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager,Windows.Media.Control,ContentType=WindowsRuntime] | Out-Null;" +
        "[Windows.Storage.Streams.IRandomAccessStreamWithContentType,Windows.Storage.Streams,ContentType=WindowsRuntime] | Out-Null;" +
        "function WaitWinRt($op,$type){$m=[System.WindowsRuntimeSystemExtensions].GetMethods() | ? {$_.Name -eq 'AsTask' -and $_.IsGenericMethod -and $_.GetParameters().Count -eq 1 -and $_.GetParameters()[0].ParameterType.Name -eq 'IAsyncOperation`1'} | Select -First 1;$t=$m.MakeGenericMethod($type).Invoke($null,@($op));$t.GetAwaiter().GetResult()};" +
        "$lastKey='';$sent=$false;$tries=0;" +
        "while($true){try{$mt=[Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager];$manager=WaitWinRt ($mt::RequestAsync()) $mt;$session=$manager.GetCurrentSession();if($session){" +
        "$pt=[Windows.Media.Control.GlobalSystemMediaTransportControlsSessionMediaProperties];$props=WaitWinRt ($session.TryGetMediaPropertiesAsync()) $pt;" +
        "$clean={param($s) ([string]$s -replace '[|\r\n]',' ').Trim()};" +
        "$app=&$clean $session.SourceAppUserModelId;$name=&$clean $props.Title;$artist=&$clean $props.Artist;$status=[string]$session.GetPlaybackInfo().PlaybackStatus;" +
        "$tl=$session.GetTimelineProperties();$dur=[long]($tl.EndTime.TotalMilliseconds-$tl.StartTime.TotalMilliseconds);$pos=[long]($tl.Position.TotalMilliseconds-$tl.StartTime.TotalMilliseconds);" +
        "if($status -eq 'Playing'){$el=([DateTimeOffset]::UtcNow-$tl.LastUpdatedTime).TotalMilliseconds;if($el -gt 0 -and $el -lt 21600000){$pos+=[long]$el}};" +
        "if($pos -lt 0){$pos=0};if($dur -gt 0 -and $pos -gt $dur){$pos=$dur};" +
        "[Console]::WriteLine(('TRACK|{0}|{1}|{2}|{3}|{4}|{5}' -f $app,$name,$artist,$status,$pos,$dur));" +
        "$key=$app+'|'+$name+'|'+$artist;if($key -ne $lastKey){$lastKey=$key;$sent=$false;$tries=0};" +
        // PowerShell only sees the WinRT stream as a bare __ComObject, so a direct AsStreamForRead($st) call
        // finds no overload. Invoking the same method through reflection lets the CLR do the interface cast.
        "if(-not $sent -and $tries -lt 6){$tries++;try{$ref=$props.Thumbnail;if($ref){$st=WaitWinRt ($ref.OpenReadAsync()) ([Windows.Storage.Streams.IRandomAccessStreamWithContentType]);if($st){" +
        "$asr=[System.IO.WindowsRuntimeStreamExtensions].GetMethod('AsStreamForRead',[type[]]@([Windows.Storage.Streams.IInputStream]));" +
        "$ns=$asr.Invoke($null,@($st));$ms=New-Object System.IO.MemoryStream;$ns.CopyTo($ms);$ns.Dispose();" +
        "if($ms.Length -gt 0){[Console]::WriteLine('THUMB|'+[Convert]::ToBase64String($ms.ToArray()));$sent=$true};$ms.Dispose()}}}catch{}}" +
        "}else{$lastKey='';[Console]::WriteLine('NONE')}}catch{[Console]::WriteLine('ERR')};Start-Sleep -Milliseconds 1200}";

    private MediaSessionBridge() {}

    public static void startIfNeeded() {
        if (started || !WINDOWS) return;
        synchronized (MediaSessionBridge.class) {
            if (started) return;
            started = true;
            Thread reader = new Thread(new Runnable() {
                public void run() { runReader(); }
            }, "Nelian-Media-Session");
            reader.setDaemon(true);
            reader.start();
            Runtime.getRuntime().addShutdownHook(new Thread(new Runnable() {
                public void run() { stop(); }
            }, "Nelian-Media-Shutdown"));
        }
    }

    private static void runReader() {
        String encoded = Base64.getEncoder().encodeToString(SCRIPT.getBytes(StandardCharsets.UTF_16LE));
        try {
            process = new ProcessBuilder(client.Nelian.NelianPlatform.windowsProgram("System32\\WindowsPowerShell\\v1.0\\powershell.exe"), "-NoLogo", "-NoProfile", "-NonInteractive", "-WindowStyle", "Hidden", "-ExecutionPolicy", "Bypass", "-EncodedCommand", encoded)
                    .redirectErrorStream(true).start();
            BufferedReader output = new BufferedReader(new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8));
            String line;
            while ((line = output.readLine()) != null) parse(line);
        } catch (Throwable ignored) {
            clear();
        }
    }

    private static void clear() {
        application = ""; title = ""; artist = ""; playback = "";
        positionMs = 0L; durationMs = 0L; trackKey = "";
        setThumbnail(null);
    }

    private static void setThumbnail(BufferedImage image) {
        if (thumbnail == null && image == null) return;
        thumbnail = image;
        thumbnailVersion++;
    }

    private static long parseLong(String value) {
        try {
            return Long.parseLong(value.trim());
        } catch (Throwable ignored) {
            return 0L;
        }
    }

    private static void readThumbnail(String base64) {
        try {
            byte[] data = Base64.getDecoder().decode(base64.trim());
            BufferedImage image = ImageIO.read(new ByteArrayInputStream(data));
            if (image != null) setThumbnail(image);
        } catch (Throwable ignored) { }
    }

    private static void parse(String line) {
        if (line == null) return;
        if (line.startsWith("THUMB|")) {
            readThumbnail(line.substring(6));
            return;
        }
        if (line.equals("NONE")) {
            clear();
            return;
        }
        // anything else (a transient error, stray output) keeps the current track and cover
        if (!line.startsWith("TRACK|")) return;
        String[] fields = line.split("\\|", 7);
        if (fields.length < 7) return;
        String key = fields[1] + "|" + fields[2] + "|" + fields[3];
        if (!key.equals(trackKey)) {
            trackKey = key;
            setThumbnail(null);
        }
        application = fields[1]; title = fields[2]; artist = fields[3]; playback = fields[4];
        positionMs = parseLong(fields[5]);
        durationMs = parseLong(fields[6]);
    }

    public static String getTitle() { return title; }
    public static String getArtist() { return artist; }
    public static String getApplication() { return application; }
    public static String getPlayback() { return playback; }
    public static long getPositionMs() { return positionMs; }
    public static long getDurationMs() { return durationMs; }
    public static BufferedImage getThumbnail() { return thumbnail; }
    public static int getThumbnailVersion() { return thumbnailVersion; }

    private static void stop() {
        Process active = process;
        if (active != null) active.destroy();
    }
}