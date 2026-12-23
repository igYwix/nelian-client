using Avalonia;
using Avalonia.Controls;
using Avalonia.Controls.Primitives;
using Avalonia.Layout;
using Avalonia.Media;
using Avalonia.Media.Imaging;
using Avalonia.Platform.Storage;
using Avalonia.Reactive;
using Avalonia.Threading;
using Nelian.Installer.Core;

namespace Nelian.Installer.UI
{
    /// <summary>The single Setup window. Each step is a "page" built in code and swapped into the content area.</summary>
    public sealed class MainWindow : Window
    {
        private readonly Options _opt;
        private readonly ContentControl _page = new();
        private readonly StackPanel _footerLeft = Row();
        private readonly StackPanel _footerRight = Row();
        private readonly Bitmap _logo;

        private CancellationTokenSource? _cts;
        private bool _locked; // true while files are being changed: the window cannot be closed

        public MainWindow(Options options)
        {
            _opt = options;
            _logo = new Bitmap(new MemoryStream(Integration.Resource("logo.png")));

            Title = Strings.Get("Title");
            Icon = new WindowIcon(new MemoryStream(Integration.Resource("icon.ico")));
            Width = 620;
            Height = 450;
            CanResize = false;
            WindowStartupLocation = WindowStartupLocation.CenterScreen;

            // Windows 11: native Mica backdrop. Elsewhere the theme's own window background.
            if (OperatingSystem.IsWindowsVersionAtLeast(10, 0, 22000))
            {
                TransparencyLevelHint = new[] { WindowTransparencyLevel.Mica, WindowTransparencyLevel.None };
            }

            // Transparent only while Mica is really active (it is off when "Transparency effects" are disabled).
            this.Bind(BackgroundProperty, this.GetResourceObservable("SolidBackground"));
            this.GetObservable(ActualTransparencyLevelProperty).Subscribe(new AnonymousObserver<WindowTransparencyLevel>(level =>
            {
                if (level == WindowTransparencyLevel.Mica) Background = Brushes.Transparent;
                else this.Bind(BackgroundProperty, this.GetResourceObservable("SolidBackground"));
            }));

            var footer = new Border
            {
                Padding = new Thickness(24, 16),
                BorderThickness = new Thickness(0, 1, 0, 0),
                Child = new Grid
                {
                    ColumnDefinitions = new ColumnDefinitions("Auto,*,Auto"),
                    Children = { _footerLeft, At(_footerRight, 2) },
                },
            };
            footer.Bind(Border.BackgroundProperty, footer.GetResourceObservable("FooterBrush"));
            footer.Bind(Border.BorderBrushProperty, footer.GetResourceObservable("FooterLine"));

            var root = new Grid { RowDefinitions = new RowDefinitions("*,Auto") };
            root.Children.Add(new Border { Padding = new Thickness(32, 28, 32, 20), Child = _page });
            Grid.SetRow(footer, 1);
            root.Children.Add(footer);
            Content = root;

            Closing += (_, e) =>
            {
                if (_locked) e.Cancel = true;
                else _cts?.Cancel();
            };

            Opened += (_, _) => Start();
        }

        // ------------------------------------------------------------------ flow

        private void Start()
        {
            string? dir = _opt.Dir != null ? Host.NormalizeLocation(_opt.Dir) : null;

            switch (_opt.Mode)
            {
                case Mode.Update:
                    RunInstall(dir ?? Options.OwnLocation() ?? Host.FindExisting() ?? Host.DefaultLocation, null, update: true);
                    break;

                case Mode.Install:
                    RunInstall(dir ?? Host.DefaultLocation, new Integration.Options(_opt.Desktop, _opt.Menu), update: false);
                    break;

                case Mode.Uninstall:
                    string? target = dir ?? Options.OwnLocation() ?? Host.FindExisting();
                    if (target == null) { ShowLanguage(); break; }
                    if (_opt.Quiet) RunUninstall(target, false);
                    else ShowUninstall(target);
                    break;

                default:
                    string? existing = dir ?? Options.OwnLocation() ?? Host.FindExisting();
                    if (existing != null && Host.IsInstalled(existing)) ShowMaintenance(existing);
                    else ShowLanguage();
                    break;
            }
        }

        // ------------------------------------------------------------------ language and legal texts (fresh install)

        private bool _accepted; // kept while going back and forth

        /// <summary>First page of a fresh install. The system's language is preselected.</summary>
        private void ShowLanguage()
        {
            Title = Strings.Get("Title");
            RadioButton Choice(string text, bool turkish)
            {
                var r = new RadioButton { Content = text, GroupName = "lang", IsChecked = Strings.Turkish == turkish, FontSize = 15, MinHeight = 40, HorizontalAlignment = HorizontalAlignment.Stretch };
                r.IsCheckedChanged += (_, _) =>
                {
                    if (r.IsChecked != true || Strings.Turkish == turkish) return;
                    Strings.Turkish = turkish;
                    ShowLanguage(); // the page itself changes language too
                };
                return r;
            }

            var card = Card(new StackPanel { Spacing = 4, Children = { Choice("Türkçe", true), Choice("English", false) } });
            card.Margin = new Thickness(0, 26, 0, 0);
            SetPage(new StackPanel { Children = { Header(Strings.Get("Lang.Title"), Strings.Get("Lang.Text")), card } });

            var next = Accent(Strings.Get("Next"));
            next.Click += (_, _) => ShowLegal();
            SetFooter(Array.Empty<Control>(), new Control[] { Plain(Strings.Get("Cancel"), Close), next });
        }

        /// <summary>Second page: both texts, and no way on without accepting them.</summary>
        private void ShowLegal()
        {
            string lang = Strings.Turkish ? "tr" : "en";
            var tabs = new TabControl
            {
                Padding = new Thickness(0),
                Margin = new Thickness(0, 10, 0, 0),
                ItemsSource = new[]
                {
                    LegalTab(Strings.Get("Legal.Terms"), $"terms-{lang}.txt"),
                    LegalTab(Strings.Get("Legal.Privacy"), $"privacy-{lang}.txt"),
                },
            };
            var accept = new CheckBox { IsChecked = _accepted, Margin = new Thickness(0, 10, 0, 0), Content = new TextBlock { Text = Strings.Get("Legal.Accept"), TextWrapping = TextWrapping.Wrap } };

            var page = new Grid { RowDefinitions = new RowDefinitions("Auto,Auto,*,Auto") };
            void Add(Control c, int row) { Grid.SetRow(c, row); page.Children.Add(c); }
            Add(new TextBlock { Text = Strings.Get("Legal.Title"), FontSize = 24, FontWeight = FontWeight.SemiBold }, 0);
            Add(Secondary(Strings.Get("Legal.Text")), 1);
            Add(tabs, 2);
            Add(accept, 3);
            SetPage(page);

            var next = Accent(Strings.Get("Next"));
            next.IsEnabled = _accepted;
            accept.IsCheckedChanged += (_, _) => next.IsEnabled = _accepted = accept.IsChecked == true;
            next.Click += (_, _) => { if (_accepted) ShowWelcome(); };
            SetFooter(new Control[] { Plain(Strings.Get("Back"), ShowLanguage) }, new Control[] { Plain(Strings.Get("Cancel"), Close), next });
        }

        private static TabItem LegalTab(string title, string resource)
        {
            var lines = new StackPanel { Spacing = 8, Margin = new Thickness(0, 0, 14, 0) };
            foreach (string line in System.Text.Encoding.UTF8.GetString(Integration.Resource(resource)).Split('\n'))
            {
                if (line.Length == 0 || line.StartsWith("# ", StringComparison.Ordinal)) continue; // the tab is the title
                bool section = line.StartsWith("## ", StringComparison.Ordinal), item = line.StartsWith("- ", StringComparison.Ordinal);
                var t = new SelectableTextBlock
                {
                    Text = section ? line[3..] : item ? "•  " + line[2..] : line.StartsWith("= ", StringComparison.Ordinal) ? line[2..] : line,
                    TextWrapping = TextWrapping.Wrap,
                    FontSize = section ? 14 : 13,
                    Margin = new Thickness(item ? 10 : 0, section ? 8 : 0, 0, 0),
                };
                if (section) t.FontWeight = FontWeight.SemiBold;
                lines.Children.Add(t);
            }
            var card = Card(new ScrollViewer { Content = lines, VerticalScrollBarVisibility = ScrollBarVisibility.Auto });
            card.Margin = new Thickness(0, 8, 0, 0);
            return new TabItem { Header = title, FontSize = 14, MinHeight = 34, Content = card };
        }

        // ------------------------------------------------------------------ versions that will stop working

        /// <summary>First launcher that builds the client from the player's own Minecraft; older ones need the old full jars.</summary>
        private static readonly Version MinSupported = new(8, 2);

        /// <summary>The installed version when it is older than <see cref="MinSupported"/>, else null.</summary>
        private static string? OldVersion(string location)
        {
            string? v = Manifest.TryLoad(Path.Combine(Host.FilesDir(location), "manifest.json"))?.Version;
            return System.Version.TryParse(v, out var parsed) && parsed < MinSupported ? v : null;
        }

        private static TextBlock OldNotice(string key, string version)
        {
            var t = new TextBlock { Text = Strings.Get(key, version, MinSupported), TextWrapping = TextWrapping.Wrap, FontWeight = FontWeight.SemiBold, Margin = new Thickness(0, 16, 0, 0) };
            t.Bind(TextBlock.ForegroundProperty, t.GetResourceObservable("WarningText"));
            return t;
        }

        // ------------------------------------------------------------------ welcome (fresh install)

        private void ShowWelcome()
        {
            var version = Secondary(Strings.Get("Welcome.VersionLoading"));
            var location = new TextBox { Text = Host.DefaultLocation, VerticalContentAlignment = VerticalAlignment.Center };
            var browse = new Button { Content = Strings.Get("Welcome.Browse"), Margin = new Thickness(8, 0, 0, 0), VerticalAlignment = VerticalAlignment.Stretch };
            var noAdmin = Small(Strings.Get("Welcome.NoAdmin"));
            noAdmin.Margin = new Thickness(0, 6, 0, 0);

            var desktop = new CheckBox { Content = Strings.Get("Welcome.Desktop"), IsChecked = true };
            var menu = new CheckBox { Content = Strings.Get(Host.IsWindows ? "Welcome.StartMenu" : "Welcome.AppMenu"), IsChecked = true };

            browse.Click += async (_, _) =>
            {
                var picked = await StorageProvider.OpenFolderPickerAsync(new FolderPickerOpenOptions
                {
                    Title = Strings.Get("Welcome.PickFolder"),
                    AllowMultiple = false,
                });
                string? path = picked.FirstOrDefault()?.TryGetLocalPath();
                if (path == null) return;

                if (Host.IsMac)
                    path = Path.Combine(path, "Nelian.app");
                else if (!Path.GetFileName(path.TrimEnd('/', '\\')).Equals("Nelian", StringComparison.OrdinalIgnoreCase))
                    path = Path.Combine(path, "Nelian");
                location.Text = path;
            };

            var options = new StackPanel { Spacing = 10, Margin = new Thickness(0, 22, 0, 0) };
            if (Host.IsMac)
                options.Children.Add(Secondary(Strings.Get("Welcome.MacNote")));
            else
            {
                options.Children.Add(desktop);
                options.Children.Add(menu);
            }

            SetPage(new StackPanel
            {
                Children =
                {
                    Header(Strings.Get("Welcome.Title"), Strings.Get("Welcome.Subtitle"), version),
                    Label(Strings.Get("Welcome.Location"), new Thickness(0, 28, 0, 8)),
                    new Grid
                    {
                        ColumnDefinitions = new ColumnDefinitions("*,Auto"),
                        Children = { location, At(browse, 1) },
                    },
                    noAdmin,
                    options,
                },
            });

            var install = Accent(Strings.Get("Install"));
            install.Click += (_, _) =>
            {
                string loc;
                try { loc = Host.NormalizeLocation(location.Text ?? ""); }
                catch { return; }

                // Never mix the launcher into a folder full of someone else's files.
                if (!Host.IsInstalled(loc) && Directory.Exists(loc) && Directory.EnumerateFileSystemEntries(loc).Any())
                {
                    ShowError(Strings.Get("Err.NotEmpty"), ShowWelcome);
                    return;
                }

                Strings.Save();
                RunInstall(loc, new Integration.Options(desktop.IsChecked == true, menu.IsChecked == true), update: false);
            };

            SetFooter(new Control[] { Plain(Strings.Get("Back"), ShowLegal) }, new Control[] { Plain(Strings.Get("Cancel"), Close), install });
            install.Focus();

            _ = LoadVersionAsync(v => version.Text = v == null
                ? Strings.Get("Welcome.VersionFailed")
                : Strings.Get("Welcome.Version", v));
        }

        private async Task LoadVersionAsync(Action<string?> done)
        {
            string? v = null;
            try
            {
                using var cts = new CancellationTokenSource(TimeSpan.FromSeconds(20));
                v = (await Sources.GetLatestAsync(cts.Token)).Manifest.Version;
            }
            catch { }
            done(v);
        }

        // ------------------------------------------------------------------ maintenance (already installed)

        private void ShowMaintenance(string location)
        {
            string installed = Manifest.TryLoad(Path.Combine(Host.FilesDir(location), "manifest.json"))?.Version is { Length: > 0 } iv
                ? iv : Strings.Get("Unknown");

            var latest = Secondary(Strings.Get("Maint.Latest", "…"));
            var status = new TextBlock { Margin = new Thickness(0, 10, 0, 0), FontWeight = FontWeight.SemiBold, IsVisible = false };

            var card = Card(new StackPanel
            {
                Spacing = 4,
                Children =
                {
                    Secondary(Strings.Get("Maint.Installed", installed)),
                    latest,
                    new TextBlock
                    {
                        Text = Strings.Get("Maint.Location", location),
                        TextTrimming = TextTrimming.PathSegmentEllipsis,
                        FontSize = 12,
                        Margin = new Thickness(0, 6, 0, 0),
                    }.WithSecondary(),
                    status,
                },
            });
            card.Margin = new Thickness(0, 26, 0, 0);

            var maint = new StackPanel { Children = { Header(Strings.Get("Maint.Title"), Strings.Get("Welcome.Subtitle")), card } };
            if (OldVersion(location) is string old) maint.Children.Add(OldNotice("Old.Notice", old));
            SetPage(maint);

            var uninstall = Plain(Strings.Get("Maint.Uninstall"), () => ShowUninstall(location));
            var update = Plain(Strings.Get("Maint.Repair"), () => RunInstall(location, null, update: true, force: true, launchAfter: false));
            var open = Accent(Strings.Get("Maint.Open"));
            open.Click += (_, _) =>
            {
                try { Host.StartLauncher(location); } catch { }
                Close();
            };

            SetFooter(new Control[] { uninstall }, new Control[] { update, open });

            _ = LoadVersionAsync(v =>
            {
                latest.Text = Strings.Get("Maint.Latest", v ?? Strings.Get("Unknown"));
                if (v == null) return;

                bool hasUpdate = !string.Equals(v, installed, StringComparison.OrdinalIgnoreCase);
                status.IsVisible = true;
                status.Text = Strings.Get(hasUpdate ? "Maint.UpdateAvailable" : "Maint.UpToDate");
                status.Bind(TextBlock.ForegroundProperty, status.GetResourceObservable(hasUpdate ? "SystemAccentColor" : "SuccessBrush", ToBrush));

                if (hasUpdate)
                {
                    var upd = Accent(Strings.Get("Maint.Update"));
                    upd.Click += (_, _) => RunInstall(location, null, update: true, launchAfter: false);
                    SetFooter(new Control[] { uninstall }, new Control[] { Plain(Strings.Get("Maint.Open"), () => { try { Host.StartLauncher(location); } catch { } Close(); }), upd });
                }
            });
        }

        // ------------------------------------------------------------------ install / update

        private void RunInstall(string location, Integration.Options? integration, bool update, bool force = false, bool launchAfter = true)
        {
            var (status, bar, detail) = ShowProgress(Strings.Get(update ? "Progress.Updating" : "Progress.Installing"), update ? OldVersion(location) : null);
            _cts = new CancellationTokenSource();
            var ct = _cts.Token;

            var cancel = Plain(Strings.Get("Cancel"), () => _cts?.Cancel());
            SetFooter(Array.Empty<Control>(), new Control[] { cancel });

            var progress = new Progress<Report>(r =>
            {
                status.Text = r.Status;
                detail.Text = r.Detail ?? "";
                bar.Value = r.Value * 100;
                if (r.Value >= 0.8 && !_locked)
                {
                    _locked = true;
                    cancel.IsEnabled = false;
                }
            });

            var engine = new Engine(progress);
            _ = Task.Run(async () =>
            {
                try
                {
                    string version = await engine.InstallAsync(location, integration, _opt.WaitPid, force, ct);
                    await Dispatcher.UIThread.InvokeAsync(() => OnInstalled(location, version, update, launchAfter));
                }
                catch (NoAccessException ex)
                {
                    await Dispatcher.UIThread.InvokeAsync(() => OnNoAccess(ex, location, integration, update));
                }
                catch (Exception ex)
                {
                    string msg = ex switch
                    {
                        OperationCanceledException when ct.IsCancellationRequested => Strings.Get("Err.Canceled"),
                        InstallerException => ex.Message,
                        _ => ex.Message,
                    };
                    await Dispatcher.UIThread.InvokeAsync(() =>
                    {
                        _locked = false;
                        ShowError(msg, () => RunInstall(location, integration, update, force, launchAfter));
                    });
                }
            });
        }

        private void OnInstalled(string location, string version, bool update, bool launchAfter)
        {
            _locked = false;

            // Started by the launcher: put it back on screen and get out of the way.
            if (_opt.Mode == Mode.Update && launchAfter)
            {
                if (!_opt.NoLaunch)
                {
                    try { Host.StartLauncher(location); } catch { }
                }
                DispatcherTimer.RunOnce(Close, TimeSpan.FromMilliseconds(500));
                return;
            }

            var launch = new CheckBox { Content = Strings.Get("Done.Launch"), IsChecked = true, Margin = new Thickness(0, 26, 0, 0) };
            SetPage(new StackPanel
            {
                Children =
                {
                    Header(Strings.Get(update ? "Done.Updated" : "Done.Installed"),
                           Strings.Get(update ? "Done.UpdatedText" : "Done.InstalledText", version)),
                    launch,
                },
            });

            var finish = Accent(Strings.Get("Finish"));
            finish.Click += (_, _) =>
            {
                if (launch.IsChecked == true)
                {
                    try { Host.StartLauncher(location); } catch { }
                }
                Close();
            };
            SetFooter(Array.Empty<Control>(), new Control[] { finish });
            finish.Focus();
        }

        /// <summary>The folder needs admin rights (e.g. an old install under Program Files).</summary>
        private void OnNoAccess(NoAccessException ex, string location, Integration.Options? integration, bool update)
        {
            _locked = false;

            if (Host.IsWindows && !_opt.Elevated)
            {
                var args = new List<string>();
                if (update) args.Add(_opt.Mode == Mode.Update ? "--update" : "--maintain");
                else args.Add("--install");
                args.AddRange(new[] { "--dir", location, "--elevated", "--lang", Strings.Turkish ? "tr" : "en" });
                if (_opt.WaitPid is int pid) args.AddRange(new[] { "--wait", pid.ToString() });
                if (_opt.NoLaunch) args.Add("--no-launch");
                if (integration?.DesktopShortcut == true) args.Add("--desktop");
                if (integration?.MenuShortcut == true) args.Add("--menu");

                // Updates started by the launcher go straight to the UAC prompt.
                if (_opt.Mode == Mode.Update && Host.RelaunchElevated(args))
                {
                    Close();
                    return;
                }

                ShowError(ex.Message, () => RunInstall(location, integration, update), extra: Plain(Strings.Get("RunAsAdmin"), () =>
                {
                    if (Host.RelaunchElevated(args)) Close();
                }));
                return;
            }

            ShowError(ex.Message, () => RunInstall(location, integration, update));
        }

        // ------------------------------------------------------------------ uninstall

        private void ShowUninstall(string location)
        {
            var data = new CheckBox { Content = Strings.Get("Uninstall.Data"), Margin = new Thickness(0, 24, 0, 0) };
            var note = new TextBlock { Text = Strings.Get("Uninstall.DataNote"), FontSize = 12, Margin = new Thickness(28, 4, 0, 0), TextWrapping = TextWrapping.Wrap, IsVisible = false };
            note.Bind(TextBlock.ForegroundProperty, note.GetResourceObservable("WarningText"));
            data.IsCheckedChanged += (_, _) => note.IsVisible = data.IsChecked == true;

            SetPage(new StackPanel
            {
                Children =
                {
                    Header(Strings.Get("Uninstall.Title"), Strings.Get("Uninstall.Text")),
                    data,
                    note,
                },
            });

            var remove = new Button { Content = Strings.Get("Uninstall.Confirm"), Foreground = Brushes.White, MinWidth = 96, HorizontalContentAlignment = HorizontalAlignment.Center };
            remove.Bind(BackgroundProperty, remove.GetResourceObservable("DangerBrush"));
            remove.Click += (_, _) => RunUninstall(location, data.IsChecked == true);

            Action back = _opt.Mode == Mode.Uninstall ? Close : () => ShowMaintenance(location);
            SetFooter(Array.Empty<Control>(), new Control[] { Plain(Strings.Get("Cancel"), back), remove });
        }

        private void RunUninstall(string location, bool removeData)
        {
            var (status, bar, detail) = ShowProgress(Strings.Get("Progress.Uninstalling"));
            SetFooter(Array.Empty<Control>(), Array.Empty<Control>());
            _locked = true;

            var progress = new Progress<Report>(r =>
            {
                status.Text = r.Status;
                detail.Text = r.Detail ?? "";
                bar.Value = r.Value * 100;
            });

            _ = Task.Run(async () =>
            {
                try
                {
                    await new Engine(progress).UninstallAsync(location, removeData, CancellationToken.None);
                    await Dispatcher.UIThread.InvokeAsync(() =>
                    {
                        _locked = false;
                        if (_opt.Quiet) { Close(); return; }

                        SetPage(Header(Strings.Get("Done.Uninstalled"), Strings.Get("Done.UninstalledText")));
                        var close = Accent(Strings.Get("Close"));
                        close.Click += (_, _) => Close();
                        SetFooter(Array.Empty<Control>(), new Control[] { close });
                    });
                }
                catch (NoAccessException ex) when (Host.IsWindows && !_opt.Elevated)
                {
                    await Dispatcher.UIThread.InvokeAsync(() =>
                    {
                        _locked = false;
                        var args = new[] { "--uninstall", "--dir", location, "--elevated" };
                        ShowError(ex.Message, () => ShowUninstall(location), extra: Plain(Strings.Get("RunAsAdmin"), () =>
                        {
                            if (Host.RelaunchElevated(args)) Close();
                        }));
                    });
                }
                catch (Exception ex)
                {
                    await Dispatcher.UIThread.InvokeAsync(() =>
                    {
                        _locked = false;
                        ShowError(ex.Message, () => ShowUninstall(location));
                    });
                }
            });
        }

        // ------------------------------------------------------------------ shared pages

        private (TextBlock Status, ProgressBar Bar, TextBlock Detail) ShowProgress(string title, string? oldVersion = null)
        {
            var status = new TextBlock { Text = "", Margin = new Thickness(0, 36, 0, 10) };
            var bar = new ProgressBar { Minimum = 0, Maximum = 100, Height = 4, MinHeight = 4 };
            var detail = Small("");
            detail.Margin = new Thickness(0, 8, 0, 0);
            detail.TextTrimming = TextTrimming.CharacterEllipsis;

            var page = new StackPanel { Children = { Header(title, null), status, bar, detail } };
            if (oldVersion != null) page.Children.Add(OldNotice("Old.Updating", oldVersion));
            SetPage(page);
            return (status, bar, detail);
        }

        private void ShowError(string message, Action retry, Control? extra = null)
        {
            var text = new SelectableTextBlock { Text = message, TextWrapping = TextWrapping.Wrap, Margin = new Thickness(0, 24, 0, 0) };
            SetPage(new StackPanel
            {
                Children =
                {
                    Header(Strings.Get("Error.Title"), null),
                    new ScrollViewer { MaxHeight = 200, Content = text },
                },
            });

            var right = new List<Control> { Plain(Strings.Get("Close"), Close) };
            if (extra != null) right.Add(extra);
            var again = Accent(Strings.Get("Retry"));
            again.Click += (_, _) => retry();
            right.Add(again);
            SetFooter(Array.Empty<Control>(), right.ToArray());
        }

        // ------------------------------------------------------------------ building blocks

        private void SetPage(Control content) => _page.Content = content;

        private void SetFooter(Control[] left, Control[] right)
        {
            _footerLeft.Children.Clear();
            _footerRight.Children.Clear();
            _footerLeft.Children.AddRange(left);
            _footerRight.Children.AddRange(right);
        }

        private Control Header(string title, string? subtitle, TextBlock? extra = null)
        {
            var logo = new Image { Source = _logo, Width = 64, Height = 64, Margin = new Thickness(0, 0, 18, 0), VerticalAlignment = VerticalAlignment.Top };
            RenderOptions.SetBitmapInterpolationMode(logo, BitmapInterpolationMode.None); // pixel art

            var text = new StackPanel { VerticalAlignment = VerticalAlignment.Center, Spacing = 4 };
            text.Children.Add(new TextBlock { Text = title, FontSize = 24, FontWeight = FontWeight.SemiBold, TextWrapping = TextWrapping.Wrap });
            if (subtitle != null)
                text.Children.Add(Secondary(subtitle));
            if (extra != null)
                text.Children.Add(extra);

            var dock = new DockPanel();
            DockPanel.SetDock(logo, Dock.Left);
            dock.Children.Add(logo);
            dock.Children.Add(text);
            return dock;
        }

        private static StackPanel Row() => new() { Orientation = Orientation.Horizontal, Spacing = 8 };

        private static T At<T>(T c, int column) where T : Control
        {
            Grid.SetColumn(c, column);
            return c;
        }

        private static TextBlock Label(string text, Thickness margin) =>
            new() { Text = text, FontWeight = FontWeight.SemiBold, Margin = margin };

        private static TextBlock Secondary(string text) =>
            new TextBlock { Text = text, TextWrapping = TextWrapping.Wrap }.WithSecondary();

        private static TextBlock Small(string text) =>
            new TextBlock { Text = text, FontSize = 12, TextWrapping = TextWrapping.Wrap }.WithSecondary();

        private static Border Card(Control child)
        {
            var b = new Border { CornerRadius = new CornerRadius(8), Padding = new Thickness(16, 14), BorderThickness = new Thickness(1), Child = child };
            b.Bind(Border.BackgroundProperty, b.GetResourceObservable("CardBrush"));
            b.Bind(Border.BorderBrushProperty, b.GetResourceObservable("CardLine"));
            return b;
        }

        private static Button Accent(string text)
        {
            var b = new Button { Content = text, MinWidth = 96, HorizontalContentAlignment = HorizontalAlignment.Center, IsDefault = true };
            b.Classes.Add("accent");
            return b;
        }

        private static Button Plain(string text, Action click)
        {
            var b = new Button { Content = text, MinWidth = 96, HorizontalContentAlignment = HorizontalAlignment.Center };
            b.Click += (_, _) => click();
            return b;
        }

        private static object? ToBrush(object? v) => v is Color c ? new SolidColorBrush(c) : v;
    }

    internal static class ControlExtensions
    {
        public static TextBlock WithSecondary(this TextBlock t)
        {
            t.Bind(TextBlock.ForegroundProperty, t.GetResourceObservable("SecondaryText"));
            return t;
        }
    }
}
