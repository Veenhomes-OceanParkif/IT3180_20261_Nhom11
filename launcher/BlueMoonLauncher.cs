using System;
using System.Collections.Generic;
using System.Diagnostics;
using System.Drawing;
using System.Drawing.Drawing2D;
using System.Drawing.Text;
using System.IO;
using System.IO.Compression;
using System.Linq;
using System.Net;
using System.Reflection;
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
        private static void Main(string[] args)
        {
            try { SetProcessDPIAware(); } catch { }
            Application.EnableVisualStyles();
            Application.SetCompatibleTextRenderingDefault(false);

            string capturePath = null;
            if (args != null)
            {
                for (int i = 0; i < args.Length - 1; i++)
                {
                    if (string.Equals(args[i], "--capture-splash", StringComparison.OrdinalIgnoreCase))
                    {
                        capturePath = args[i + 1];
                    }
                }
            }

            Application.Run(new SplashLauncherForm(capturePath));
        }
    }

    internal sealed class SplashLauncherForm : Form
    {
        private const string EmbeddedPayloadName = "BlueMoon.payload.zip";
        private const string ReleaseCacheFolder = "BlueMoon\\v2.0.1";
        private const string BrandTitle = "BLUEMOON";

        [DllImport("gdi32.dll")]
        private static extern IntPtr CreateRoundRectRgn(int x1, int y1, int x2, int y2, int cx, int cy);

        [DllImport("gdi32.dll")]
        private static extern bool DeleteObject(IntPtr hObject);

        private readonly float _dpiScale;
        private readonly int _cornerRadius;
        private readonly Stopwatch _animClock = new Stopwatch();
        private readonly System.Windows.Forms.Timer _animTimer;
        private readonly string _captureSplashPath;

        private float _targetProgress = 8f;
        private float _displayProgress = 0f;
        private bool _hoverClose = false;
        private RectangleF _closeHitBox;
        private bool _captured = false;

        private volatile bool _cancelled;
        private Process _spawnedBackend;
        private Process _desktopProcess;
        private Point _dragStart;
        private bool _dragging;

        public SplashLauncherForm(string captureSplashPath = null)
        {
            _captureSplashPath = captureSplashPath;

            using (Graphics g = CreateGraphics())
            {
                _dpiScale = g.DpiX / 96f;
            }
            if (_dpiScale < 1f) _dpiScale = 1f;

            int w = (int)Math.Round(480 * _dpiScale);
            int h = (int)Math.Round(270 * _dpiScale);
            _cornerRadius = (int)Math.Round(18 * _dpiScale);

            Text = "BlueMoon";
            FormBorderStyle = FormBorderStyle.None;
            StartPosition = FormStartPosition.CenterScreen;
            ClientSize = new Size(w, h);
            BackColor = Color.FromArgb(5, 9, 24);
            DoubleBuffered = true;
            ShowInTaskbar = true;
            KeyPreview = true;

            SetStyle(ControlStyles.UserPaint | ControlStyles.AllPaintingInWmPaint | ControlStyles.OptimizedDoubleBuffer, true);
            ApplyRoundedRegion();

            float closeSize = 28f * _dpiScale;
            float closePad = 12f * _dpiScale;
            _closeHitBox = new RectangleF(w - closeSize - closePad, closePad, closeSize, closeSize);

            _animTimer = new System.Windows.Forms.Timer { Interval = 16 };
            _animTimer.Tick += OnAnimationTick;

            MouseDown += OnFormMouseDown;
            MouseMove += OnFormMouseMove;
            MouseUp += OnFormMouseUp;
            MouseLeave += (s, e) => { if (_hoverClose) { _hoverClose = false; Invalidate(); } };
            KeyDown += (s, e) => { if (e.KeyCode == Keys.Escape) CancelAndExit(); };

            Shown += (s, e) =>
            {
                _animClock.Start();
                _animTimer.Start();
                if (!string.IsNullOrEmpty(_captureSplashPath))
                {
                    _targetProgress = 68f;
                }
                else
                {
                    Task.Run(() => RunStartupPipeline());
                }
            };
        }

        private void ApplyRoundedRegion()
        {
            IntPtr hrgn = CreateRoundRectRgn(0, 0, Width + 1, Height + 1, _cornerRadius, _cornerRadius);
            if (hrgn != IntPtr.Zero)
            {
                Region = Region.FromHrgn(hrgn);
                DeleteObject(hrgn);
            }
        }

        private void OnAnimationTick(object sender, EventArgs e)
        {
            if (IsDisposed) return;

            long ms = _animClock.ElapsedMilliseconds;
            if (ms > 430)
            {
                float diff = _targetProgress - _displayProgress;
                if (Math.Abs(diff) > 0.15f)
                {
                    _displayProgress += diff * 0.12f;
                }
                else
                {
                    _displayProgress = _targetProgress;
                }
            }

            Invalidate();

            if (!string.IsNullOrEmpty(_captureSplashPath) && !_captured && ms >= 1150)
            {
                _captured = true;
                try
                {
                    _displayProgress = 68f;
                    Refresh();
                    using (Bitmap bmp = new Bitmap(Width, Height))
                    {
                        using (Graphics g = Graphics.FromImage(bmp))
                        {
                            RenderSplashCanvas(g, Width, Height, 1f, 1f, 68f, false);
                        }
                        string dir = Path.GetDirectoryName(_captureSplashPath);
                        if (!string.IsNullOrEmpty(dir)) Directory.CreateDirectory(dir);
                        bmp.Save(_captureSplashPath, System.Drawing.Imaging.ImageFormat.Png);
                    }
                }
                catch { }
                Close();
            }
        }

        protected override void OnPaint(PaintEventArgs e)
        {
            long ms = _animClock.IsRunning ? _animClock.ElapsedMilliseconds : 0;

            // Beat 1 (0..380ms): Project name fades in cleanly
            float titleProgress = Clamp01(ms / 380f);
            float titleAlpha = EaseOutCubic(titleProgress);

            // Beat 2 (440..780ms): Slim progress bar appears right underneath
            float barProgress = Clamp01((ms - 440f) / 340f);
            float barAlpha = EaseOutCubic(barProgress);

            RenderSplashCanvas(e.Graphics, Width, Height, titleAlpha, barAlpha, _displayProgress, _hoverClose);
        }

        private void RenderSplashCanvas(Graphics g, int w, int h, float titleAlpha, float barAlpha, float progressValue, bool showClose)
        {
            g.SmoothingMode = SmoothingMode.AntiAlias;
            g.PixelOffsetMode = PixelOffsetMode.HighQuality;
            g.TextRenderingHint = TextRenderingHint.ClearTypeGridFit;

            Rectangle fullRect = new Rectangle(0, 0, w, h);

            // Deep midnight gradient background (Disney+ / Netflix inspired dark stage)
            using (LinearGradientBrush bg = new LinearGradientBrush(
                fullRect,
                Color.FromArgb(4, 7, 20),
                Color.FromArgb(11, 24, 58),
                LinearGradientMode.Vertical))
            {
                ColorBlend blend = new ColorBlend
                {
                    Positions = new[] { 0f, 0.55f, 1f },
                    Colors = new[]
                    {
                        Color.FromArgb(4, 7, 20),
                        Color.FromArgb(7, 15, 38),
                        Color.FromArgb(12, 27, 66)
                    }
                };
                bg.InterpolationColors = blend;
                g.FillRectangle(bg, fullRect);
            }

            // Soft ambient spotlight behind center wordmark
            float glowW = w * 0.72f;
            float glowH = h * 0.64f;
            using (GraphicsPath glowPath = new GraphicsPath())
            {
                glowPath.AddEllipse((w - glowW) / 2f, (h - glowH) / 2f - (8f * _dpiScale), glowW, glowH);
                using (PathGradientBrush pgb = new PathGradientBrush(glowPath))
                {
                    int centerA = (int)Math.Round(34 * titleAlpha);
                    pgb.CenterColor = Color.FromArgb(centerA, 56, 189, 248);
                    pgb.SurroundColors = new[] { Color.FromArgb(0, 7, 15, 38) };
                    g.FillPath(pgb, glowPath);
                }
            }

            // Centered vector wordmark: BLUEMOON (exact ink-to-ink optical spacing, DPI-proof)
            if (titleAlpha > 0.01f)
            {
                float liftOffset = (1f - titleAlpha) * 6f * _dpiScale;
                float emSize = 31f * _dpiScale;
                float gap = 9.5f * _dpiScale;

                using (FontFamily ff = new FontFamily("Segoe UI"))
                using (StringFormat sf = new StringFormat(StringFormat.GenericTypographic))
                {
                    GraphicsPath[] glyphPaths = new GraphicsPath[BrandTitle.Length];
                    RectangleF[] glyphBounds = new RectangleF[BrandTitle.Length];
                    float totalWidth = 0f;
                    float minTop = float.MaxValue;
                    float maxBottom = float.MinValue;

                    for (int i = 0; i < BrandTitle.Length; i++)
                    {
                        GraphicsPath gp = new GraphicsPath();
                        gp.AddString(BrandTitle[i].ToString(), ff, (int)FontStyle.Bold, emSize, PointF.Empty, sf);
                        RectangleF b = gp.GetBounds();
                        glyphPaths[i] = gp;
                        glyphBounds[i] = b;
                        totalWidth += b.Width;
                        if (b.Top < minTop) minTop = b.Top;
                        if (b.Bottom > maxBottom) maxBottom = b.Bottom;
                    }
                    totalWidth += gap * (BrandTitle.Length - 1);
                    float inkHeight = Math.Max(1f, maxBottom - minTop);

                    float targetLeft = (w - totalWidth) / 2f;
                    float targetTop = (h / 2f) - (inkHeight / 2f) - (13f * _dpiScale) + liftOffset;

                    using (GraphicsPath wordPath = new GraphicsPath())
                    {
                        float curX = targetLeft;
                        for (int i = 0; i < BrandTitle.Length; i++)
                        {
                            RectangleF b = glyphBounds[i];
                            float dx = curX - b.Left;
                            float dy = targetTop - minTop;
                            using (Matrix m = new Matrix())
                            {
                                m.Translate(dx, dy);
                                glyphPaths[i].Transform(m);
                            }
                            wordPath.AddPath(glyphPaths[i], false);
                            glyphPaths[i].Dispose();
                            curX += b.Width + gap;
                        }

                        int textA = (int)Math.Round(255 * titleAlpha);
                        int glowA = (int)Math.Round(55 * titleAlpha);

                        using (Matrix gm = new Matrix())
                        using (GraphicsPath glowWord = (GraphicsPath)wordPath.Clone())
                        using (Pen glowPen = new Pen(Color.FromArgb(glowA, 56, 189, 248), 2.2f * _dpiScale) { LineJoin = LineJoin.Round })
                        using (SolidBrush textBrush = new SolidBrush(Color.FromArgb(textA, 248, 250, 252)))
                        {
                            g.DrawPath(glowPen, glowWord);
                            g.FillPath(textBrush, wordPath);
                        }
                    }
                }
            }

            // Single slim pill progress bar appearing after the wordmark
            if (barAlpha > 0.01f)
            {
                float barW = 204f * _dpiScale;
                float barH = Math.Max(4f, 4.5f * _dpiScale);
                float barX = (w - barW) / 2f;
                float barY = (h / 2f) + (28f * _dpiScale);
                float radius = barH / 2f;

                int trackAlpha = (int)Math.Round(42 * barAlpha);
                using (GraphicsPath trackPath = CreatePillPath(barX, barY, barW, barH, radius))
                using (SolidBrush trackBrush = new SolidBrush(Color.FromArgb(trackAlpha, 226, 232, 240)))
                {
                    g.FillPath(trackBrush, trackPath);
                }

                float clamped = Math.Max(0f, Math.Min(100f, progressValue));
                if (clamped > 0.5f)
                {
                    float fillW = Math.Max(barH * 2f, barW * (clamped / 100f));
                    if (fillW > barW) fillW = barW;

                    int fillAlpha = (int)Math.Round(255 * barAlpha);
                    RectangleF gradRect = new RectangleF(barX, barY, Math.Max(fillW, 2f), barH);
                    using (GraphicsPath fillPath = CreatePillPath(barX, barY, fillW, barH, radius))
                    using (LinearGradientBrush fillBrush = new LinearGradientBrush(
                        gradRect,
                        Color.FromArgb(fillAlpha, 37, 99, 235),
                        Color.FromArgb(fillAlpha, 56, 189, 248),
                        LinearGradientMode.Horizontal))
                    {
                        g.FillPath(fillBrush, fillPath);
                    }
                }
            }

            // Subtle hover-only close button in top-right corner
            if (showClose)
            {
                using (SolidBrush hoverBg = new SolidBrush(Color.FromArgb(36, 255, 255, 255)))
                using (GraphicsPath closeBg = CreatePillPath(_closeHitBox.X, _closeHitBox.Y, _closeHitBox.Width, _closeHitBox.Height, 6f * _dpiScale))
                {
                    g.FillPath(hoverBg, closeBg);
                }
                float pad = 9f * _dpiScale;
                using (Pen xPen = new Pen(Color.FromArgb(190, 226, 232, 240), 1.5f * _dpiScale))
                {
                    xPen.StartCap = LineCap.Round;
                    xPen.EndCap = LineCap.Round;
                    g.DrawLine(xPen, _closeHitBox.Left + pad, _closeHitBox.Top + pad, _closeHitBox.Right - pad, _closeHitBox.Bottom - pad);
                    g.DrawLine(xPen, _closeHitBox.Right - pad, _closeHitBox.Top + pad, _closeHitBox.Left + pad, _closeHitBox.Bottom - pad);
                }
            }

            // Hairline outer border matching rounded window
            using (GraphicsPath borderPath = CreatePillPath(0.5f, 0.5f, w - 2f, h - 2f, (_cornerRadius * 0.5f)))
            using (Pen borderPen = new Pen(Color.FromArgb(40, 148, 163, 184), 1f))
            {
                g.DrawPath(borderPen, borderPath);
            }
        }

        private static GraphicsPath CreatePillPath(float x, float y, float w, float h, float r)
        {
            float d = Math.Min(Math.Min(w, h), r * 2f);
            GraphicsPath p = new GraphicsPath();
            if (d <= 1f)
            {
                p.AddRectangle(new RectangleF(x, y, w, h));
                return p;
            }
            p.AddArc(x, y, d, d, 180, 90);
            p.AddArc(x + w - d, y, d, d, 270, 90);
            p.AddArc(x + w - d, y + h - d, d, d, 0, 90);
            p.AddArc(x, y + h - d, d, d, 90, 90);
            p.CloseFigure();
            return p;
        }

        private static float Clamp01(float v)
        {
            if (v < 0f) return 0f;
            if (v > 1f) return 1f;
            return v;
        }

        private static float EaseOutCubic(float t)
        {
            float inv = 1f - t;
            return 1f - (inv * inv * inv);
        }

        private void OnFormMouseDown(object sender, MouseEventArgs e)
        {
            if (e.Button == MouseButtons.Left)
            {
                if (_closeHitBox.Contains(e.Location))
                {
                    CancelAndExit();
                    return;
                }
                _dragging = true;
                _dragStart = new Point(e.X, e.Y);
            }
        }

        private void OnFormMouseMove(object sender, MouseEventArgs e)
        {
            if (_dragging)
            {
                Point p = PointToScreen(e.Location);
                Location = new Point(p.X - _dragStart.X, p.Y - _dragStart.Y);
                return;
            }
            bool nearCorner = e.X >= Width - (72 * _dpiScale) && e.Y <= (60 * _dpiScale);
            Cursor = _closeHitBox.Contains(e.Location) ? Cursors.Hand : Cursors.Default;
            if (nearCorner != _hoverClose)
            {
                _hoverClose = nearCorner;
                Invalidate();
            }
        }

        private void OnFormMouseUp(object sender, MouseEventArgs e)
        {
            _dragging = false;
        }

        private void UpdateProgress(int percent, string stage = null, string detail = null)
        {
            if (IsDisposed || _cancelled) return;
            float clamped = Math.Max(0, Math.Min(100, percent));
            if (clamped > _targetProgress)
            {
                _targetProgress = clamped;
            }
        }

        private void FailWithMessage(string title, string message)
        {
            if (_cancelled) return;
            CleanupSpawnedBackend();
            if (InvokeRequired)
            {
                try { Invoke(new Action(() => FailWithMessage(title, message))); } catch { }
                return;
            }
            _animTimer.Stop();
            MessageBox.Show(this, message, title, MessageBoxButtons.OK, MessageBoxIcon.Error);
            Close();
        }

        private void CancelAndExit()
        {
            _cancelled = true;
            try { _animTimer.Stop(); } catch { }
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
                string javaHome;
                string backendJar;
                string desktopJar;
                string desktopLibs;
                string workDir;

                // MODE A: Single-file Offline Release EXE (with embedded BlueMoon.payload.zip)
                Assembly asm = Assembly.GetExecutingAssembly();
                bool hasEmbeddedBundle = asm.GetManifestResourceNames().Contains(EmbeddedPayloadName);

                string exeDir = AppDomain.CurrentDomain.BaseDirectory.TrimEnd(Path.DirectorySeparatorChar);
                string siblingRuntime = Path.Combine(exeDir, "runtime", "bin", "java.exe");
                string siblingBackend = Path.Combine(exeDir, "app", "bluemoon-backend.jar");

                if (hasEmbeddedBundle)
                {
                    string installDir = EnsureEmbeddedPayloadExtracted(asm);
                    if (string.IsNullOrEmpty(installDir) || _cancelled) return;

                    javaHome = Path.Combine(installDir, "runtime");
                    backendJar = Path.Combine(installDir, "app", "bluemoon-backend.jar");
                    desktopJar = Path.Combine(installDir, "app", "bluemoon-desktop.jar");
                    desktopLibs = Path.Combine(installDir, "app", "libs");
                    workDir = installDir;
                }
                // MODE B: Portable Offline Folder (BlueMoon.exe next to runtime/ and app/)
                else if (File.Exists(siblingRuntime) && File.Exists(siblingBackend))
                {
                    UpdateProgress(28);
                    javaHome = Path.Combine(exeDir, "runtime");
                    backendJar = siblingBackend;
                    desktopJar = Path.Combine(exeDir, "app", "bluemoon-desktop.jar");
                    desktopLibs = Path.Combine(exeDir, "app", "libs");
                    workDir = exeDir;
                }
                // MODE C: Source Repository Mode (BlueMoon.exe in git repo root)
                else
                {
                    string rootDir = ResolveProjectRoot();
                    string backendDir = Path.Combine(rootDir, "backend");
                    string desktopDir = Path.Combine(rootDir, "desktop-client");

                    if (!Directory.Exists(backendDir) || !Directory.Exists(desktopDir))
                    {
                        FailWithMessage("Không tìm thấy gói ứng dụng",
                            "BlueMoon.exe cần đi kèm thư mục app/ + runtime/ (bản Portable) hoặc đặt tại thư mục gốc mã nguồn.\r\n" +
                            "Đường dẫn hiện tại: " + rootDir);
                        return;
                    }

                    UpdateProgress(14);
                    javaHome = LocateJdk21();
                    if (string.IsNullOrEmpty(javaHome))
                    {
                        FailWithMessage("Chưa tìm thấy Java JDK 21",
                            "Chế độ chạy từ mã nguồn cần Java JDK 21 (hoặc sử dụng bản BlueMoon-v2.0.1-Windows-x64.exe trong GitHub Release để chạy offline không cần cài JDK).");
                        return;
                    }

                    backendJar = Path.Combine(backendDir, "target", "bluemoon-backend-1.0.0-SNAPSHOT.jar");
                    desktopJar = Path.Combine(desktopDir, "target", "bluemoon-desktop-1.0.0-SNAPSHOT.jar");
                    desktopLibs = Path.Combine(desktopDir, "target", "runtime-libs");
                    workDir = rootDir;

                    bool needBackendBuild = !File.Exists(backendJar);
                    bool needDesktopBuild = !File.Exists(desktopJar) || !Directory.Exists(desktopLibs)
                                            || Directory.GetFiles(desktopLibs, "javafx-controls-*.jar").Length == 0;

                    if (needBackendBuild || needDesktopBuild)
                    {
                        string mvnCmd = LocateMaven();
                        if (string.IsNullOrEmpty(mvnCmd))
                        {
                            FailWithMessage("Chưa tìm thấy Apache Maven",
                                "Lần chạy đầu tiên từ mã nguồn cần Apache Maven 3.9+ để biên dịch.\r\n" +
                                "Nếu không muốn cài Maven, hãy tải bản BlueMoon-v2.0.1-Windows-x64.exe trong mục Releases.");
                            return;
                        }

                        if (needBackendBuild && !_cancelled)
                        {
                            UpdateProgress(24);
                            string buildLog = Path.Combine(backendDir, "launcher-build.log");
                            int code = RunHiddenCommand(mvnCmd, "-B -ntp -DskipTests package", backendDir, javaHome, buildLog);
                            if (code != 0 || !File.Exists(backendJar))
                            {
                                FailWithMessage("Biên dịch Backend thất bại",
                                    "Không thể đóng gói Backend qua Maven (mã lỗi " + code + ").\r\nXem chi tiết tại: " + buildLog);
                                return;
                            }
                        }

                        if (needDesktopBuild && !_cancelled)
                        {
                            UpdateProgress(44);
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
                    }
                }

                if (_cancelled) return;

                string javaExe = Path.Combine(javaHome, "bin", "java.exe");
                string javawExe = Path.Combine(javaHome, "bin", "javaw.exe");
                if (!File.Exists(javawExe)) javawExe = javaExe;

                // Start Backend if not already listening on 8080
                if (IsBackendHealthy())
                {
                    UpdateProgress(82);
                    // Ensure smooth visual beat if backend was already up
                    while (_animClock.ElapsedMilliseconds < 950 && !_cancelled)
                    {
                        Thread.Sleep(50);
                    }
                }
                else
                {
                    UpdateProgress(55);
                    string logDir = Path.Combine(workDir, "logs");
                    Directory.CreateDirectory(logDir);
                    string runtimeLog = Path.Combine(logDir, "bluemoon-runtime.log");

                    ProcessStartInfo psi = new ProcessStartInfo
                    {
                        FileName = javaExe,
                        Arguments = "-Dfile.encoding=UTF-8 -jar \"" + backendJar + "\" --app.demo-seed.enabled=true",
                        WorkingDirectory = workDir,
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
                        int pct = Math.Min(85, 55 + (tick / 2));
                        UpdateProgress(pct);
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

                // Launch JavaFX Desktop Client directly via javaw.exe
                UpdateProgress(92);

                string args = string.Format(
                    "-Dfile.encoding=UTF-8 -Dbluemoon.api=http://localhost:8080 --module-path \"{0}\" --add-modules javafx.controls,javafx.graphics,javafx.base -cp \"{1};{0}\\*\" com.bluemoon.desktop.App",
                    desktopLibs, desktopJar);

                ProcessStartInfo uiPsi = new ProcessStartInfo
                {
                    FileName = javawExe,
                    Arguments = args,
                    WorkingDirectory = workDir,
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

                UpdateProgress(100);
                Thread.Sleep(280);

                if (!IsDisposed && !_cancelled)
                {
                    BeginInvoke(new Action(() =>
                    {
                        _animTimer.Stop();
                        Hide();
                        ShowInTaskbar = false;
                    }));
                }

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

        private string EnsureEmbeddedPayloadExtracted(Assembly asm)
        {
            string baseLocal = Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData);
            string targetDir = Path.Combine(baseLocal, ReleaseCacheFolder);
            string markerFile = Path.Combine(targetDir, ".ready-v2.0.1");
            string expectedJava = Path.Combine(targetDir, "runtime", "bin", "java.exe");
            string expectedBackend = Path.Combine(targetDir, "app", "bluemoon-backend.jar");

            if (File.Exists(markerFile) && File.Exists(expectedJava) && File.Exists(expectedBackend))
            {
                UpdateProgress(35);
                return targetDir;
            }

            UpdateProgress(12);

            if (Directory.Exists(targetDir))
            {
                try { Directory.Delete(targetDir, true); } catch { }
            }
            Directory.CreateDirectory(targetDir);

            using (Stream resStream = asm.GetManifestResourceStream(EmbeddedPayloadName))
            {
                if (resStream == null)
                {
                    FailWithMessage("Thiếu gói dữ liệu nhúng", "Không đọc được tài nguyên " + EmbeddedPayloadName);
                    return null;
                }
                using (ZipArchive archive = new ZipArchive(resStream, ZipArchiveMode.Read))
                {
                    int total = Math.Max(1, archive.Entries.Count);
                    int done = 0;
                    foreach (ZipArchiveEntry entry in archive.Entries)
                    {
                        if (_cancelled) return null;
                        string fullPath = Path.GetFullPath(Path.Combine(targetDir, entry.FullName));
                        if (!fullPath.StartsWith(Path.GetFullPath(targetDir), StringComparison.OrdinalIgnoreCase))
                            continue;

                        if (string.IsNullOrEmpty(entry.Name))
                        {
                            Directory.CreateDirectory(fullPath);
                        }
                        else
                        {
                            string parent = Path.GetDirectoryName(fullPath);
                            if (!string.IsNullOrEmpty(parent)) Directory.CreateDirectory(parent);
                            entry.ExtractToFile(fullPath, true);
                        }
                        done++;
                        if (done % 15 == 0 || done == total)
                        {
                            int pct = 12 + (int)Math.Round(36.0 * done / total);
                            UpdateProgress(pct);
                        }
                    }
                }
            }

            File.WriteAllText(markerFile, DateTime.UtcNow.ToString("o"), Encoding.UTF8);
            return targetDir;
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
