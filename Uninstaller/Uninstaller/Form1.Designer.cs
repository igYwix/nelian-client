namespace Uninstaller
{
    partial class Installer
    {
        /// <summary>
        ///  Required designer variable.
        /// </summary>
        private System.ComponentModel.IContainer components = null;

        /// <summary>
        ///  Clean up any resources being used.
        /// </summary>
        /// <param name="disposing">true if managed resources should be disposed; otherwise, false.</param>
        protected override void Dispose(bool disposing)
        {
            if (disposing && (components != null))
            {
                components.Dispose();
            }
            base.Dispose(disposing);
        }

        #region Windows Form Designer generated code

        private void InitializeComponent()
        {
            System.ComponentModel.ComponentResourceManager resources = new System.ComponentModel.ComponentResourceManager(typeof(Installer));
            titleBar = new Panel();
            titleLabel = new Label();
            closeButton = new Button();
            minimizeButton = new Button();
            label1 = new Label();
            label2 = new Label();
            uninsbtn = new Button();
            panel1 = new Panel();
            panel2 = new Panel();
            titleBar.SuspendLayout();
            panel1.SuspendLayout();
            panel2.SuspendLayout();
            SuspendLayout();
            // 
            // titleBar
            // 
            titleBar.BackColor = Color.FromArgb(14, 11, 18);
            titleBar.Controls.Add(titleLabel);
            titleBar.Controls.Add(closeButton);
            titleBar.Controls.Add(minimizeButton);
            titleBar.Dock = DockStyle.Top;
            titleBar.Location = new Point(0, 0);
            titleBar.Name = "titleBar";
            titleBar.Size = new Size(800, 42);
            titleBar.TabIndex = 0;
            // 
            // titleLabel
            // 
            titleLabel.AutoSize = true;
            titleLabel.Font = new Font("Yu Gothic UI", 10F, FontStyle.Bold);
            titleLabel.ForeColor = Color.FromArgb(165, 158, 175);
            titleLabel.Location = new Point(17, 11);
            titleLabel.Name = "titleLabel";
            titleLabel.Size = new Size(50, 19);
            titleLabel.TabIndex = 1;
            titleLabel.Text = "Nelian";
            titleLabel.Click += titleLabel_Click;
            // 
            // closeButton
            // 
            closeButton.Anchor = AnchorStyles.Top | AnchorStyles.Right;
            closeButton.BackColor = Color.Transparent;
            closeButton.FlatAppearance.BorderSize = 0;
            closeButton.FlatAppearance.MouseDownBackColor = Color.FromArgb(120, 35, 55);
            closeButton.FlatAppearance.MouseOverBackColor = Color.FromArgb(90, 28, 45);
            closeButton.FlatStyle = FlatStyle.Flat;
            closeButton.Font = new Font("Segoe UI", 10F);
            closeButton.ForeColor = Color.FromArgb(210, 205, 218);
            closeButton.Location = new Point(758, 0);
            closeButton.Name = "closeButton";
            closeButton.Size = new Size(42, 42);
            closeButton.TabIndex = 3;
            closeButton.Text = "×";
            closeButton.UseVisualStyleBackColor = false;
            closeButton.Click += closeButton_Click_1;
            // 
            // minimizeButton
            // 
            minimizeButton.Anchor = AnchorStyles.Top | AnchorStyles.Right;
            minimizeButton.BackColor = Color.Transparent;
            minimizeButton.FlatAppearance.BorderSize = 0;
            minimizeButton.FlatAppearance.MouseOverBackColor = Color.FromArgb(30, 25, 38);
            minimizeButton.FlatStyle = FlatStyle.Flat;
            minimizeButton.Font = new Font("Segoe UI", 10F);
            minimizeButton.ForeColor = Color.FromArgb(180, 174, 190);
            minimizeButton.Location = new Point(716, 0);
            minimizeButton.Name = "minimizeButton";
            minimizeButton.Size = new Size(42, 42);
            minimizeButton.TabIndex = 2;
            minimizeButton.Text = "—";
            minimizeButton.UseVisualStyleBackColor = false;
            minimizeButton.Click += minimizeButton_Click_1;
            // 
            // label1
            // 
            label1.AutoSize = true;
            label1.BackColor = Color.Transparent;
            label1.Font = new Font("Yu Gothic UI", 26F, FontStyle.Bold);
            label1.ForeColor = Color.FromArgb(235, 231, 240);
            label1.Location = new Point(38, 35);
            label1.Name = "label1";
            label1.Size = new Size(250, 47);
            label1.TabIndex = 4;
            label1.Text = "Install Nelian";
            // 
            // label2
            // 
            label2.AutoSize = true;
            label2.BackColor = Color.Transparent;
            label2.Font = new Font("Yu Gothic UI", 13F);
            label2.ForeColor = Color.FromArgb(165, 158, 175);
            label2.Location = new Point(42, 85);
            label2.Name = "label2";
            label2.Size = new Size(240, 25);
            label2.TabIndex = 5;
            label2.Text = "Welcome to the Nelian setup";
            // 
            // uninsbtn
            // 
            uninsbtn.BackColor = Color.FromArgb(91, 55, 125);
            uninsbtn.Cursor = Cursors.Hand;
            uninsbtn.FlatAppearance.BorderSize = 0;
            uninsbtn.FlatAppearance.MouseDownBackColor = Color.FromArgb(67, 40, 93);
            uninsbtn.FlatAppearance.MouseOverBackColor = Color.FromArgb(108, 67, 147);
            uninsbtn.FlatStyle = FlatStyle.Flat;
            uninsbtn.Font = new Font("Segoe UI", 11F, FontStyle.Bold);
            uninsbtn.ForeColor = Color.FromArgb(245, 242, 248);
            uninsbtn.Location = new Point(38, 16);
            uninsbtn.Name = "uninsbtn";
            uninsbtn.Size = new Size(175, 48);
            uninsbtn.TabIndex = 6;
            uninsbtn.Text = "Install Nelian";
            uninsbtn.UseVisualStyleBackColor = false;
            uninsbtn.Click += uninsbtn_Click;
            // 
            // panel1
            // 
            panel1.BackColor = Color.FromArgb(22, 17, 29);
            panel1.Controls.Add(label1);
            panel1.Controls.Add(label2);
            panel1.Dock = DockStyle.Fill;
            panel1.Location = new Point(0, 42);
            panel1.Name = "panel1";
            panel1.Size = new Size(800, 328);
            panel1.TabIndex = 8;
            panel1.Paint += panel1_Paint_1;
            // 
            // panel2
            // 
            panel2.BackColor = Color.FromArgb(18, 14, 24);
            panel2.Controls.Add(uninsbtn);
            panel2.Dock = DockStyle.Bottom;
            panel2.Location = new Point(0, 370);
            panel2.Name = "panel2";
            panel2.Size = new Size(800, 80);
            panel2.TabIndex = 9;
            panel2.Paint += panel2_Paint;
            // 
            // Installer
            // 
            AutoScaleDimensions = new SizeF(7F, 15F);
            AutoScaleMode = AutoScaleMode.Font;
            BackColor = Color.FromArgb(18, 14, 24);
            ClientSize = new Size(800, 450);
            Controls.Add(panel1);
            Controls.Add(panel2);
            Controls.Add(titleBar);
            FormBorderStyle = FormBorderStyle.None;
            Icon = (Icon)resources.GetObject("$this.Icon");
            MaximizeBox = false;
            MinimizeBox = false;
            Name = "Installer";
            StartPosition = FormStartPosition.CenterScreen;
            Text = "Install Nelian and Interface Components";
            Load += Installer_Load;
            titleBar.ResumeLayout(false);
            titleBar.PerformLayout();
            panel1.ResumeLayout(false);
            panel1.PerformLayout();
            panel2.ResumeLayout(false);
            panel2.PerformLayout();
            ResumeLayout(false);
        }

        #endregion

        private Panel titleBar;
        private Label titleLabel;
        private Button minimizeButton;
        private Button closeButton;
        private Label label1;
        private Label label2;
        private Button uninsbtn;
        private Panel panel1;
        private Panel panel2;
    }
}