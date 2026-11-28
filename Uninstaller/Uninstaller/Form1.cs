using System;
using System.ComponentModel;
using System.Drawing;
using System.IO;
using System.Net;
using System.Reflection.Emit;
using System.Runtime.InteropServices;
using System.Windows.Forms;
using static System.Windows.Forms.VisualStyles.VisualStyleElement.Window;

namespace Uninstaller
{
    public partial class Installer : Form
    {
        private const int WM_NCCALCSIZE = 0x0083;
        private const int WM_NCHITTEST = 0x0084;
        private const int WM_NCLBUTTONDOWN = 0xA1;
        // This installer is not used anymore, please use the website to download(https://nelianclient.com/).
        private const int HTCAPTION = 2;
        private const int HTCLIENT = 1;

        private const string installerUrl = "https://www.dropbox.com/scl/fi/ed0mmc0j1qi44ee1e4ape/NelianSetup.exe?rlkey=ejd82i1jrq6ujruc8fdh5n7tx&st=xlcf5mm8&dl=1";

        [DllImport("dwmapi.dll")]
        private static extern int DwmSetWindowAttribute(
            IntPtr hwnd,
            int attr,
            ref int attrValue,
            int attrSize);

        private const int DWMWA_WINDOW_CORNER_PREFERENCE = 33;

        private enum DWM_WINDOW_CORNER_PREFERENCE
        {
            Default = 0,
            DoNotRound = 1,
            Round = 2,
            RoundSmall = 3
        }

        [DllImport("user32.dll")]
        private static extern bool ReleaseCapture();

        [DllImport("user32.dll")]
        private static extern int SendMessage(
            IntPtr hWnd,
            int wMsg,
            int wParam,
            int lParam);

        public Installer()
        {
            SetStyle(
                ControlStyles.AllPaintingInWmPaint |
                ControlStyles.UserPaint |
                ControlStyles.DoubleBuffer |
                ControlStyles.ResizeRedraw,
                true);

            UpdateStyles();

            InitializeComponent();
            titleLabel.Text = this.Text;
            FormBorderStyle = FormBorderStyle.Sizable;
            BackColor = Color.FromArgb(18, 14, 24);
            StartPosition = FormStartPosition.CenterScreen;
            MinimumSize = new Size(600, 400);

            InitTitleBar();
        }

        private void InitTitleBar()
        {
            titleBar.MouseDown += titleBar_MouseDown;
            titleLabel.MouseDown += titleBar_MouseDown;
        }

        protected override void WndProc(ref Message m)
        {
            switch (m.Msg)
            {
                case WM_NCCALCSIZE:
                    if (m.WParam != IntPtr.Zero)
                    {
                        m.Result = IntPtr.Zero;
                        return;
                    }
                    break;

                case WM_NCHITTEST:
                    Point p = PointToClient(new Point(
                        (short)(m.LParam.ToInt32() & 0xFFFF),
                        (short)(m.LParam.ToInt32() >> 16)));

                    if (closeButton != null &&
                        closeButton.Visible &&
                        closeButton.Bounds.Contains(
                            titleBar.PointToClient(
                                PointToScreen(p))))
                    {
                        m.Result = (IntPtr)HTCLIENT;
                        return;
                    }

                    if (minimizeButton != null &&
                        minimizeButton.Visible &&
                        minimizeButton.Bounds.Contains(
                            titleBar.PointToClient(
                                PointToScreen(p))))
                    {
                        m.Result = (IntPtr)HTCLIENT;
                        return;
                    }

                    if (p.Y < titleBar.Height)
                    {
                        m.Result = (IntPtr)HTCAPTION;
                        return;
                    }

                    base.WndProc(ref m);
                    return;
            }

            base.WndProc(ref m);
        }

        private void Installer_Load(object sender, EventArgs e)
        {
            int preference = (int)DWM_WINDOW_CORNER_PREFERENCE.Round;
            InstallerStart();
            DwmSetWindowAttribute(
                Handle,
                DWMWA_WINDOW_CORNER_PREFERENCE,
                ref preference,
                sizeof(int));

            ResumeLayout(true);
            PerformLayout();
        }

        private void titleBar_MouseDown(object sender, MouseEventArgs e)
        {
            if (e.Button == MouseButtons.Left)
            {
                ReleaseCapture();
                SendMessage(
                    Handle,
                    WM_NCLBUTTONDOWN,
                    HTCAPTION,
                    0);
            }
        }

        private async void InstallerStart()
        {
            uninsbtn.Enabled = false;

            label1.Text = "Installing libraries...";
            label2.Text = "Please wait";

            try
            {
                string tempFile = Path.Combine(
                    Path.GetTempPath(),
                    "NelianSetup_" + Guid.NewGuid().ToString("N") + ".exe"
                );

                using (WebClient client = new WebClient())
                {
                    await client.DownloadFileTaskAsync(
                        new Uri(installerUrl),
                        tempFile);
                }

                if (!File.Exists(tempFile))
                    throw new Exception("Downloaded file could not be found.");

                var psi = new System.Diagnostics.ProcessStartInfo
                {
                    FileName = tempFile,
                    UseShellExecute = true,
                    Verb = "runas"
                };

                try
                {
                    System.Diagnostics.Process.Start(psi);
                }
                catch (Win32Exception)
                {
                    MessageBox.Show(
                        "Administrator permission was denied.\nThe installer could not be started.",
                        "Nelian Installer",
                        MessageBoxButtons.OK,
                        MessageBoxIcon.Warning
                    );

                    ResetUI();
                    return;
                }

                Application.Exit();
            }
            catch (Exception ex)
            {
                MessageBox.Show(
                    $"Nelian could not be installed.\n\n{ex.Message}",
                    "Install Error",
                    MessageBoxButtons.OK,
                    MessageBoxIcon.Error
                );

                ResetUI();
            }
        }

        private void ResetUI()
        {
            uninsbtn.Enabled = true;
            label1.Text = "Install Nelian";
            label2.Text = "Welcome to the Nelian setup";
        }

        private void uninsbtn_Click(object sender, EventArgs e)
        {
            InstallerStart();
        }

        private void closeButton_Click_1(object sender, EventArgs e)
        {
            Close();
        }

        private void minimizeButton_Click_1(object sender, EventArgs e)
        {
            WindowState = FormWindowState.Minimized;
        }

        private void titleLabel_Click(object sender, EventArgs e)
        {
        }

        private void panel2_Paint(object sender, PaintEventArgs e)
        {
        }

        private void panel1_Paint_1(object sender, PaintEventArgs e)
        {
        }
    }
}