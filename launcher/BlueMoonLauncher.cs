using System;
using System.Collections.Generic;
using System.Diagnostics;
using System.Drawing;
using System.Drawing.Drawing2D;
using System.IO;
using System.Linq;
using System.Net;
using System.Runtime.InteropServices;
using System.Text;
using System.Threading;
using System.Threading.Tasks;
using System.Windows.Forms;

namespace BlueMoonLauncher
{
    internal static class Program
    {
        [DllImport("user32.dll")]
        private static extern bool SetProcessDPIAware();

        [STAThread]
        private static void Main()
        {
            try { SetProcessDPIAware(); } catch { }
            Application.EnableVisualStyles();
            Application.SetCompatibleTextRenderingDefault(false);
            Application.Run(new SplashLauncherForm());
        }
    }

    internal sealed class ModernProgressBar : Control
    {
        private int _value;
        public int Value
        {
            get { return _value; }
            set
            {
                int clamped = Math.Max(0, Math.Min(100, value));
                if (_value != clamped)
                {
                    _value = clamped;
                    Invalidate();
                }
            }
        }

        public ModernProgressBar()
        {
            SetStyle(ControlStyles.UserPaint | ControlStyles.AllPaintingInWmPaint | ControlStyles.OptimizedDoubleBuffer, true);
            Height = 10;
        }

        protected override void OnPaint(PaintEventArgs e)
        {
            e.Graphics.SmoothingMode = SmoothingMode.AntiAlias;
            Rectangle rect = new Rectangle(0, 0, Width - 1, Height - 1);
            using (GraphicsPath bgPath = RoundedRect(rect, 5))
            using (SolidBrush bgBrush = new SolidBrush(Color.FromArgb(226, 232, 240)))
            {
                e.Graphics.FillPath(bgBrush, bgPath);
            }

            if (_value > 0)
            {
                int fillWidth = Math.Max(10, (int)Math.Round((Width - 1) * (_value / 100.0)));
                fillWidth = Math.Min(Width - 1, fillWidth);
                Rectangle fillRect = new Rectangle(0, 0, fillWidth, Height - 1);
                using (GraphicsPath fgPath = RoundedRect(fillRect, 5))
                using (LinearGradientBrush fgBrush = new LinearGradientBrush(
                    fillRect,
                    Color.FromArgb(30, 64, 175),
                    Color.FromArgb(37, 99, 235),
                    LinearGradientMode.Horizontal))
                {
                    e.Graphics.FillPath(fgBrush, fgPath);
                }
            }
        }

        private static GraphicsPath RoundedRect(Rectangle b, int r)
        {
            int d = r * 2;
            GraphicsPath p = new GraphicsPath();
            p.AddArc(b.X, b.Y, d, d, 180, 90);
            p.AddArc(b.Right - d, b.Y, d, d, 270, 90);
            p.AddArc(b.Right - d, b.Bottom - d, d, d, 0, 90);
            p.AddArc(b.X, b.Bottom - d, d, d, 90, 90);
            p.CloseFigure();
            return p;
        }
    }

    internal sealed class SplashLauncherForm : Form
    {
        private readonly Label _lblStage;
        private readonly Label _lblDetail;
        private readonly Label _lblPercent;
        private readonly ModernProgressBar _progressBar;
        private readonly Button _btnCancel;

        private volatile bool _cancelled;
        private Process _spawnedBackend;
        private Process _desktopProcess;
        private Point _dragStart;
        private bool _dragging;

        public SplashLauncherForm()
        {
            Text = "BlueMoon — Setting things up...";
            FormBorderStyle = FormBorderStyle.None;
            StartPosition = FormStartPosition.CenterScreen;
            Size = new Size(540, 265);
            BackColor = Color.White;
            DoubleBuffered = true;
            ShowInTaskbar = true;

            Panel topAccent = new Panel
            {
                Dock = DockStyle.Top,
                Height = 6,
                BackColor = Color.FromArgb(30, 58, 138)
            };
            Controls.Add(topAccent);

            _btnCancel = new Button
            {
                Text = "✕",
                FlatStyle = FlatStyle.Flat,
                Size = new Size(32, 28),
                Location = new Point(Width - 40, 12),
                ForeColor = Color.FromArgb(100, 116, 139),
                BackColor = Color.White,
                Font = new Font("Segoe UI", 9.5F, FontStyle.Regular),
                Cursor = Cursors.Hand,
                TabStop = false
            };
            _btnCancel.FlatAppearance.BorderSize = 0;
            _btnCancel.FlatAppearance.MouseOverBackColor = Color.FromArgb(254, 226, 226);
            _btnCancel.Click += (s, e) => CancelAndExit();
            Controls.Add(_btnCancel);

            Label lblTitle = new Label
            {
                Text = "BlueMoon Apartment Management",
                Font = new Font("Segoe UI", 14.5F, FontStyle.Bold),
                ForeColor = Color.FromArgb(15, 23, 42),
                AutoSize = true,
                Location = new Point(28, 22)
            };
            Controls.Add(lblTitle);

            Label lblSub = new Label
            {
                Text = "Hệ thống Quản lý Chung cư BlueMoon — Phiên bản v2.0.1",
                Font = new Font("Segoe UI", 9.2F, FontStyle.Regular),
                ForeColor = Color.FromArgb(100, 116, 139),
                AutoSize = true,
                Location = new Point(30, 52)
            };
            Controls.Add(lblSub);

            _lblStage = new Label
            {
                Text = "Setting things up — Đang khởi tạo hệ thống...",
                Font = new Font("Segoe UI", 10.2F, FontStyle.Bold),
                ForeColor = Color.FromArgb(30, 64, 175),
                AutoSize = false,
                Size = new Size(415, 24),
                Location = new Point(30, 92)
            };
            Controls.Add(_lblStage);

            _lblPercent = new Label
            {
                Text = "0%",
                Font = new Font("Segoe UI", 10F, FontStyle.Bold),
                ForeColor = Color.FromArgb(30, 64, 175),
                AutoSize = false,
                TextAlign = ContentAlignment.MiddleRight,
                Size = new Size(65, 24),
                Location = new Point(445, 92)
            };
            Controls.Add(_lblPercent);

            _progressBar = new ModernProgressBar
            {
                Location = new Point(30, 122),
                Size = new Size(480, 10),
                Value = 5
            };
            Controls.Add(_progressBar);

            _lblDetail = new Label
            {
                Text = "Đang kiểm tra môi trường Java JDK 21...",
                Font = new Font("Segoe UI", 9F, FontStyle.Regular),
                ForeColor = Color.FromArgb(71, 85, 105),
                AutoSize = false,
                Size = new Size(480, 36),
                Location = new Point(30, 140)
            };
            Controls.Add(_lblDetail);

            Panel infoBox = new Panel
            {
                Location = new Point(30, 184),
                Size = new Size(480, 60),
                BackColor = Color.FromArgb(248, 250, 252)
            };
            infoBox.Paint += (s, e) =>
            {
                using (Pen p = new Pen(Color.FromArgb(226, 232, 240)))
                {
                    e.Graphics.DrawRectangle(p, 0, 0, infoBox.Width - 1, infoBox.Height - 1);
                }
            };

            Label lblAccounts = new Label
            {
                Text = "Tài khoản mẫu sẵn sàng đăng nhập:\r\n" +
                       "ADMIN: admin / Admin@12345   |   QUẢN LÝ: quanly / Demo@12345   |   KẾ TOÁN: ketoan / Demo@12345",
                Font = new Font("Segoe UI", 8.2F, FontStyle.Regular),
                ForeColor = Color.FromArgb(51, 65, 85),
                Location = new Point(10, 8),
                Size = new Size(460, 44)
            };
            infoBox.Controls.Add(lblAccounts);
            Controls.Add(infoBox);

            // Allow dragging borderless window
            MouseDown += StartDrag;
            MouseMove += DoDrag;
            MouseUp += EndDrag;
            lblTitle.MouseDown += StartDrag;
            lblTitle.MouseMove += DoDrag;
            lblTitle.MouseUp += EndDrag;

            Shown += (s, e) => Task.Run(() => RunStartupPipeline());
        }

        protected override void OnPaint(PaintEventArgs e)
        {
            base.OnPaint(e);
            using (Pen borderPen = new Pen(Color.FromArgb(203, 213, 225), 1))
            {
                e.Graphics.DrawRectangle(borderPen, 0, 0, Width - 1, Height - 1);
            }
        }

        private void StartDrag(object sender, MouseEventArgs e)
        {
            if (e.Button == MouseButtons.Left)
            {
                _dragging = true;
                _dragStart = new Point(e.X, e.Y);
            }
        }

        private void DoDrag(object sender, MouseEventArgs e)
        {
            if (_dragging)
            {
                Point p = PointToScreen(e.Location);
                Location = new Point(p.X - _dragStart.X, p.Y - _dragStart.Y);
            }
        }

        private void EndDrag(object sender, MouseEventArgs e)
        {
            _dragging = false;
        }

        private void UpdateProgress(int percent, string stage, string detail)
        {
            if (IsDisposed || _cancelled) return;
            if (InvokeRequired)
            {
                try { BeginInvoke(new Action(() => UpdateProgress(percent, stage, detail))); } catch { }
                return;
            }
            _progressBar.Value = percent;
            _lblPercent.Text = percent + "%";
            if (!string.IsNullOrEmpty(stage)) _lblStage.Text = stage;
            if (!string.IsNullOrEmpty(detail)) _lblDetail.Text = detail;
        }

        private void FailWithMessage(string title, string message)
        {
            if (_cancelled) return;
            CleanupSpawnedBackend();
            if (InvokeRequired)
            {
                Invoke(new Action(() => FailWithMessage(title, message)));
                return;
            }
            MessageBox.Show(this, message, title, MessageBoxButtons.OK, MessageBoxIcon.Error);
            Close();
        }

        private void CancelAndExit()
        {
            _cancelled = true;
            try
            {
                if (_desktopProcess != null && !_desktopProcess.HasExited)
                    KillProcessTree(_desktopProcess.Id);
            }
            catch { }
            CleanupSpawnedBackend();
            Close();
        }

        private void RunStartupPipeline()
        {
            try
            {
                string rootDir = ResolveProjectRoot();
                string backendDir = Path.Combine(rootDir, "backend");
                string desktopDir = Path.Combine(rootDir, "desktop-client");

                if (!Directory.Exists(backendDir) || !Directory.Exists(desktopDir))
                {
                    FailWithMessage("Không tìm thấy thư mục dự án",
                        "BlueMoon.exe cần được đặt ở thư mục gốc của dự án (cùng cấp với thư mục backend và desktop-client).\r\n" +
                        "Đường dẫn hiện tại: " + rootDir);
                    return;
                }

                // STEP 1: Locate JDK 21
                UpdateProgress(10, "Setting things up — Kiểm tra môi trường...", "Đang dò tìm Java JDK 21 trên máy...");
                string javaHome = LocateJdk21();
                if (string.IsNullOrEmpty(javaHome))
                {
                    FailWithMessage("Chưa tìm thấy Java JDK 21",
                        "Hệ thống cần cài đặt Java JDK 21 để khởi chạy.\r\n\r\n" +
                        "Vui lòng cài JDK 21 (Adoptium Temurin / Oracle JDK 21) hoặc đặt biến môi trường JAVA_HOME trỏ tới thư mục JDK 21.");
                    return;
                }
                string javaExe = Path.Combine(javaHome, "bin", "java.exe");
                string javawExe = Path.Combine(javaHome, "bin", "javaw.exe");
                if (!File.Exists(javawExe)) javawExe = javaExe;

                string backendJar = Path.Combine(backendDir, "target", "bluemoon-backend-1.0.0-SNAPSHOT.jar");
                string desktopJar = Path.Combine(desktopDir, "target", "bluemoon-desktop-1.0.0-SNAPSHOT.jar");
                string desktopLibs = Path.Combine(desktopDir, "target", "runtime-libs");

                bool needBackendBuild = !File.Exists(backendJar);
                bool needDesktopBuild = !File.Exists(desktopJar) || !Directory.Exists(desktopLibs)
                                        || Directory.GetFiles(desktopLibs, "javafx-controls-*.jar").Length == 0;

                string mvnCmd = null;
                if (needBackendBuild || needDesktopBuild)
                {
                    mvnCmd = LocateMaven();
                    if (string.IsNullOrEmpty(mvnCmd))
                    {
                        FailWithMessage("Chưa tìm thấy Apache Maven",
                            "Lần chạy đầu tiên cần Apache Maven 3.9+ để biên dịch mã nguồn thành gói chạy.\r\n" +
                            "Vui lòng cài Apache Maven và thêm vào PATH rồi mở lại BlueMoon.exe.");
                        return;
                    }
                }

                if (_cancelled) return;

                // STEP 2: Build Backend JAR if first run
                if (needBackendBuild)
                {
                    UpdateProgress(22, "Setting things up — Biên dịch lần đầu...",
                        "Đang đóng gói máy chủ Backend (chỉ thực hiện lần đầu, khoảng 25–45 giây)...");
                    string buildLog = Path.Combine(backendDir, "launcher-build.log");
                    int code = RunHiddenCommand(mvnCmd, "-B -ntp -DskipTests package", backendDir, javaHome, buildLog);
                    if (code != 0 || !File.Exists(backendJar))
                    {
                        FailWithMessage("Biên dịch Backend thất bại",
                            "Không thể đóng gói Backend qua Maven (mã lỗi " + code + ").\r\nXem chi tiết tại: " + buildLog);
                        return;
                    }
                }

                if (_cancelled) return;

                // STEP 3: Build Desktop runtime libs if first run
                if (needDesktopBuild)
                {
                    UpdateProgress(42, "Setting things up — Chuẩn bị giao diện...",
                        "Đang chuẩn bị thư viện giao diện JavaFX 21 (chỉ thực hiện lần đầu)...");
                    string uiBuildLog = Path.Combine(desktopDir, "launcher-ui-build.log");
                    int code = RunHiddenCommand(
                        mvnCmd,
                        "-B -ntp -DskipTests package dependency:copy-dependencies \"-DincludeScope=runtime\" \"-DoutputDirectory=target/runtime-libs\"",
                        desktopDir, javaHome, uiBuildLog);
                    if (code != 0 || !File.Exists(desktopJar))
                    {
                        FailWithMessage("Biên dịch Desktop Client thất bại",
                            "Không thể chuẩn bị gói giao diện JavaFX (mã lỗi " + code + ").\r\nXem chi tiết tại: " + uiBuildLog);
                        return;
                    }
                }

                if (_cancelled) return;

                // STEP 4: Start Backend if not already listening on 8080
                if (IsBackendHealthy())
                {
                    UpdateProgress(82, "Setting things up — Kết nối máy chủ...",
                        "Đã phát hiện máy chủ Backend đang hoạt động tại http://localhost:8080.");
                }
                else
                {
                    UpdateProgress(55, "Setting things up — Khởi động máy chủ...",
                        "Đang khởi động Backend trên cổng 8080 và nạp dữ liệu mẫu (demo-seed.sql)...");
                    Directory.CreateDirectory(Path.Combine(backendDir, "target"));
                    string runtimeLog = Path.Combine(backendDir, "target", "bluemoon-runtime.log");

                    ProcessStartInfo psi = new ProcessStartInfo
                    {
                        FileName = javaExe,
                        Arguments = "-Dfile.encoding=UTF-8 -jar \"" + backendJar + "\" --app.demo-seed.enabled=true",
                        WorkingDirectory = backendDir,
                        UseShellExecute = false,
                        CreateNoWindow = true,
                        RedirectStandardOutput = true,
                        RedirectStandardError = true
                    };
                    psi.EnvironmentVariables["JAVA_HOME"] = javaHome;

                    _spawnedBackend = new Process { StartInfo = psi };
                    StreamWriter logWriter = new StreamWriter(new FileStream(runtimeLog, FileMode.Create, FileAccess.Write, FileShare.ReadWrite), Encoding.UTF8)
                    {
                        AutoFlush = true
                    };
                    _spawnedBackend.OutputDataReceived += (s, ev) => { if (ev.Data != null) { try { lock (logWriter) logWriter.WriteLine(ev.Data); } catch { } } };
                    _spawnedBackend.ErrorDataReceived += (s, ev) => { if (ev.Data != null) { try { lock (logWriter) logWriter.WriteLine(ev.Data); } catch { } } };
                    _spawnedBackend.Start();
                    _spawnedBackend.BeginOutputReadLine();
                    _spawnedBackend.BeginErrorReadLine();

                    bool ready = false;
                    for (int tick = 0; tick < 120 && !_cancelled; tick++)
                    {
                        if (_spawnedBackend.HasExited)
                        {
                            try { logWriter.Flush(); } catch { }
                            string tail = ReadLastLines(runtimeLog, 15);
                            FailWithMessage("Máy chủ Backend dừng đột ngột",
                                "Tiến trình Backend đã dừng trước khi sẵn sàng (kiểm tra cổng 8080 có bị chiếm không).\r\n\r\n" + tail);
                            return;
                        }
                        if (IsBackendHealthy())
                        {
                            ready = true;
                            break;
                        }
                        int pct = Math.Min(84, 55 + (tick / 2));
                        UpdateProgress(pct, "Setting things up — Khởi động máy chủ...",
                            "Đang nạp cơ sở dữ liệu và dịch vụ REST API... (" + ((tick + 1) / 2) + "s)");
                        Thread.Sleep(500);
                    }

                    if (_cancelled) return;
                    if (!ready)
                    {
                        FailWithMessage("Quá thời gian chờ máy chủ Backend",
                            "Backend chưa phản hồi tại http://localhost:8080/actuator/health sau 60 giây.\r\nXem log tại: " + runtimeLog);
                        return;
                    }
                }

                // STEP 5: Launch JavaFX Desktop Client directly via javaw.exe
                UpdateProgress(92, "Setting things up — Mở giao diện...",
                    "Máy chủ đã sẵn sàng. Đang mở cửa sổ BlueMoon Desktop Client...");

                string args = string.Format(
                    "-Dfile.encoding=UTF-8 -Dbluemoon.api=http://localhost:8080 --module-path \"{0}\" --add-modules javafx.controls,javafx.graphics,javafx.base -cp \"{1};{0}\\*\" com.bluemoon.desktop.App",
                    desktopLibs, desktopJar);

                ProcessStartInfo uiPsi = new ProcessStartInfo
                {
                    FileName = javawExe,
                    Arguments = args,
                    WorkingDirectory = desktopDir,
                    UseShellExecute = false,
                    CreateNoWindow = true
                };
                uiPsi.EnvironmentVariables["JAVA_HOME"] = javaHome;

                _desktopProcess = Process.Start(uiPsi);
                if (_desktopProcess == null)
                {
                    FailWithMessage("Không thể mở giao diện Desktop", "Không khởi chạy được tiến trình javaw.exe.");
                    return;
                }

                // Wait until JavaFX window appears (up to 10s), then hide splash
                for (int i = 0; i < 40 && !_cancelled; i++)
                {
                    if (_desktopProcess.HasExited)
                    {
                        FailWithMessage("Giao diện Desktop thoát sớm",
                            "Tiến trình giao diện JavaFX đã kết thúc ngay khi khởi động (mã " + _desktopProcess.ExitCode + ").");
                        return;
                    }
                    _desktopProcess.Refresh();
                    if (_desktopProcess.MainWindowHandle != IntPtr.Zero)
                    {
                        break;
                    }
                    Thread.Sleep(250);
                }

                UpdateProgress(100, "Hoàn tất!", "Đang chuyển sang cửa sổ đăng nhập BlueMoon...");
                Thread.Sleep(250);

                if (!IsDisposed && !_cancelled)
                {
                    BeginInvoke(new Action(() =>
                    {
                        Hide();
                        ShowInTaskbar = false;
                    }));
                }

                // Wait in background until user closes JavaFX Desktop window, then clean up Backend
                _desktopProcess.WaitForExit();
                CleanupSpawnedBackend();

                if (!IsDisposed)
                {
                    BeginInvoke(new Action(Close));
                }
            }
            catch (Exception ex)
            {
                FailWithMessage("Lỗi khởi chạy BlueMoon", ex.Message);
            }
        }

        private void CleanupSpawnedBackend()
        {
            try
            {
                if (_spawnedBackend != null && !_spawnedBackend.HasExited)
                {
                    KillProcessTree(_spawnedBackend.Id);
                }
            }
            catch { }
        }

        private static void KillProcessTree(int pid)
        {
            try
            {
                ProcessStartInfo psi = new ProcessStartInfo("taskkill", "/PID " + pid + " /T /F")
                {
                    UseShellExecute = false,
                    CreateNoWindow = true
                };
                using (Process p = Process.Start(psi))
                {
                    if (p != null) p.WaitForExit(5000);
                }
            }
            catch { }
        }

        private static bool IsBackendHealthy()
        {
            try
            {
                HttpWebRequest req = (HttpWebRequest)WebRequest.Create("http://127.0.0.1:8080/actuator/health");
                req.Method = "GET";
                req.Timeout = 1500;
                req.ReadWriteTimeout = 1500;
                using (HttpWebResponse resp = (HttpWebResponse)req.GetResponse())
                {
                    return (int)resp.StatusCode == 200;
                }
            }
            catch
            {
                return false;
            }
        }

        private static int RunHiddenCommand(string exe, string arguments, string workDir, string javaHome, string logPath)
        {
            ProcessStartInfo psi = new ProcessStartInfo
            {
                FileName = "cmd.exe",
                Arguments = "/c \"\"" + exe + "\" " + arguments + " > \"" + logPath + "\" 2>&1\"",
                WorkingDirectory = workDir,
                UseShellExecute = false,
                CreateNoWindow = true
            };
            psi.EnvironmentVariables["JAVA_HOME"] = javaHome;
            string curPath = Environment.GetEnvironmentVariable("PATH") ?? "";
            string mavenBin = Path.GetDirectoryName(exe) ?? "";
            psi.EnvironmentVariables["PATH"] = Path.Combine(javaHome, "bin") + ";" + mavenBin + ";" + curPath;

            using (Process p = Process.Start(psi))
            {
                if (p == null) return -1;
                p.WaitForExit();
                return p.ExitCode;
            }
        }

        private static string ResolveProjectRoot()
        {
            string exeDir = AppDomain.CurrentDomain.BaseDirectory.TrimEnd(Path.DirectorySeparatorChar);
            if (Directory.Exists(Path.Combine(exeDir, "backend")) && Directory.Exists(Path.Combine(exeDir, "desktop-client")))
                return exeDir;
            DirectoryInfo parent = Directory.GetParent(exeDir);
            if (parent != null && Directory.Exists(Path.Combine(parent.FullName, "backend")))
                return parent.FullName;
            return exeDir;
        }

        private static string LocateJdk21()
        {
            List<string> candidates = new List<string>();

            string envHome = Environment.GetEnvironmentVariable("JAVA_HOME");
            if (!string.IsNullOrWhiteSpace(envHome)) candidates.Add(envHome.Trim('"'));
            candidates.Add(@"D:\Tools\jdk21");

            string[] roots = new[]
            {
                @"C:\Program Files\Java",
                @"C:\Program Files\Eclipse Adoptium",
                @"C:\Program Files\Microsoft",
                @"C:\Program Files\BellSoft",
                @"C:\Program Files\Amazon Corretto",
                Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.UserProfile), ".jdks"),
                @"D:\Tools"
            };

            foreach (string r in roots)
            {
                try
                {
                    if (Directory.Exists(r))
                    {
                        foreach (string sub in Directory.GetDirectories(r))
                        {
                            if (Path.GetFileName(sub).IndexOf("21", StringComparison.OrdinalIgnoreCase) >= 0)
                                candidates.Add(sub);
                        }
                    }
                }
                catch { }
            }

            // Also check java.exe on PATH
            string pathEnv = Environment.GetEnvironmentVariable("PATH") ?? "";
            foreach (string seg in pathEnv.Split(';'))
            {
                string clean = seg.Trim().Trim('"');
                if (string.IsNullOrEmpty(clean)) continue;
                try
                {
                    string j = Path.Combine(clean, "java.exe");
                    if (File.Exists(j))
                    {
                        DirectoryInfo binParent = Directory.GetParent(clean);
                        if (binParent != null) candidates.Add(binParent.FullName);
                    }
                }
                catch { }
            }

            foreach (string c in candidates.Distinct(StringComparer.OrdinalIgnoreCase))
            {
                if (IsJava21OrNewer(c)) return c;
            }
            return null;
        }

        private static bool IsJava21OrNewer(string home)
        {
            try
            {
                string javaExe = Path.Combine(home, "bin", "java.exe");
                if (!File.Exists(javaExe)) return false;

                ProcessStartInfo psi = new ProcessStartInfo
                {
                    FileName = javaExe,
                    Arguments = "-version",
                    UseShellExecute = false,
                    CreateNoWindow = true,
                    RedirectStandardError = true,
                    RedirectStandardOutput = true
                };
                using (Process p = Process.Start(psi))
                {
                    if (p == null) return false;
                    string err = p.StandardError.ReadToEnd() + "\n" + p.StandardOutput.ReadToEnd();
                    p.WaitForExit(3000);
                    // Look for version "21... or 22/23/24/25
                    foreach (string token in err.Split(new[] { '"', ' ', '\r', '\n' }, StringSplitOptions.RemoveEmptyEntries))
                    {
                        int dot = token.IndexOf('.');
                        string majorStr = dot > 0 ? token.Substring(0, dot) : token;
                        int major;
                        if (int.TryParse(majorStr, out major) && major >= 21 && major < 100)
                            return true;
                    }
                }
            }
            catch { }
            return false;
        }

        private static string LocateMaven()
        {
            List<string> candidates = new List<string>();
            foreach (string envName in new[] { "MAVEN_HOME", "M2_HOME" })
            {
                string v = Environment.GetEnvironmentVariable(envName);
                if (!string.IsNullOrWhiteSpace(v))
                    candidates.Add(Path.Combine(v.Trim('"'), "bin", "mvn.cmd"));
            }

            string pathEnv = Environment.GetEnvironmentVariable("PATH") ?? "";
            foreach (string seg in pathEnv.Split(';'))
            {
                string clean = seg.Trim().Trim('"');
                if (!string.IsNullOrEmpty(clean))
                    candidates.Add(Path.Combine(clean, "mvn.cmd"));
            }

            candidates.Add(@"D:\Tools\apache-maven\bin\mvn.cmd");
            foreach (string root in new[] { @"D:\Tools", @"C:\Tools", @"C:\Program Files\Apache", @"C:\" })
            {
                try
                {
                    if (Directory.Exists(root))
                    {
                        foreach (string d in Directory.GetDirectories(root, "*maven*"))
                            candidates.Add(Path.Combine(d, "bin", "mvn.cmd"));
                    }
                }
                catch { }
            }

            return candidates.FirstOrDefault(File.Exists);
        }

        private static string ReadLastLines(string path, int count)
        {
            try
            {
                if (!File.Exists(path)) return "";
                string[] lines = File.ReadAllLines(path, Encoding.UTF8);
                return string.Join("\r\n", lines.Skip(Math.Max(0, lines.Length - count)));
            }
            catch
            {
                return "";
            }
        }
    }
}
