/*
    DroidFish - An Android chess program.
    Copyright (C) 2011-2014  Peter Österlund, peterosterlund2@gmail.com

    This program is free software: you can redistribute it and/or modify
    it under the terms of the GNU General Public License as published by
    the Free Software Foundation, either version 3 of the License, or
    (at your option) any later version.

    This program is distributed in the hope that it will be useful,
    but WITHOUT ANY WARRANTY; without even the implied warranty of
    MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
    GNU General Public License for more details.

    You should have received a copy of the GNU General Public License
    along with this program.  If not, see <http://www.gnu.org/licenses/>.
*/

package org.petero.droidfish.engine;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.FileWriter;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.channels.FileChannel;
import java.text.SimpleDateFormat;
import java.util.ArrayDeque;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.Locale;

import org.petero.droidfish.DroidFishApp;
import org.petero.droidfish.EngineOptions;
import org.petero.droidfish.R;
import android.content.Context;
import android.util.Log;

/** Engine running as a process started from an external resource.
 *  If the engine process dies unexpectedly after it has been running, it is
 *  restarted transparently (up to MAX_RESTARTS times) and the UCI state
 *  (options, position, running search) is replayed. */
public class ExternalEngine extends UCIEngineBase {
    private static final String TAG = "ExternalEngine";
    private static final int MAX_RESTARTS = 3;
    protected final Context context;

    private File engineFileName;
    private File engineWorkDir;
    private final Report report;
    private volatile Process engineProc;
    private String exePath;
    private Thread startupThread;
    private Thread exitThread;
    private Thread stdInThread;
    private Thread stdErrThread;
    private Thread stdOutThread;
    private final LocalPipe inLines;
    private final LocalPipe outLines;
    private volatile boolean startedOk;
    private volatile boolean isRunning;
    private volatile boolean shuttingDown;

    // State used to replay the UCI session after an engine restart
    private final Object stateLock = new Object();
    private int restartCount = 0;
    private long procStartTime = 0;
    private boolean uciSent = false;
    private boolean newGameSent = false;
    private int pendingUciOk = 0;
    private int pendingReady = 0;
    private int swallowReady = 0;
    private boolean swallowUntilUciOk = false;
    private boolean searching = false;
    private boolean stopSent = false;
    private String lastPosition = null;
    private String lastGo = null;
    private final LinkedHashMap<String,String> setupOptions = new LinkedHashMap<>();
    private final ArrayDeque<String> stderrTail = new ArrayDeque<>();

    public ExternalEngine(String engine, String workDir, Report report) {
        context = DroidFishApp.getContext();
        this.report = report;
        engineFileName = new File(engine);
        engineWorkDir = new File(workDir);
        engineProc = null;
        startupThread = null;
        exitThread = null;
        stdInThread = null;
        stdErrThread = null;
        stdOutThread = null;
        inLines = new LocalPipe();
        outLines = new LocalPipe();
        startedOk = false;
        isRunning = false;
        shuttingDown = false;
    }

    protected String internalSFPath() {
        return context.getFilesDir().getAbsolutePath() + "/internal_sf";
    }

    /** Override to configure ProcessBuilder before the engine process starts.
     *  Subclasses can use this to set environment variables or other options. */
    protected void configureProcessBuilder(ProcessBuilder pb) {
        // Default: no-op
    }

    /** Return log file for engine stderr output. Tries external storage first,
     *  falls back to app-internal storage. Returns null if neither works. */
    private File getEngineLogFile() {
        String engineName = engineFileName.getName();
        if (engineName.startsWith("lib") && engineName.endsWith(".so"))
            engineName = engineName.substring(3, engineName.length() - 3);
        if (engineName.isEmpty())
            engineName = "engine";
        String logName = engineName + ".log";

        // Try external storage: DroidFish/uci/logs/
        try {
            File extDir = android.os.Environment.getExternalStorageDirectory();
            File logDir = new File(extDir, "DroidFish/uci/logs");
            if (logDir.isDirectory() || logDir.mkdirs()) {
                File logFile = new File(logDir, logName);
                return logFile;
            }
        } catch (Exception ignore) {
        }

        // Fallback: app-internal storage
        try {
            File logDir = new File(context.getFilesDir(), "engine-logs");
            logDir.mkdirs();
            return new File(logDir, logName);
        } catch (Exception ignore) {
        }
        return null;
    }

    /** Return true if directory contains at least one NNUE network file. */
    private static boolean hasNnueFile(File dir) {
        try {
            File[] files = dir.listFiles();
            if (files != null)
                for (File f : files)
                    if (f.getName().toLowerCase(Locale.US).endsWith(".nnue"))
                        return true;
        } catch (SecurityException ignore) {
        }
        return false;
    }

    @Override
    protected void startProcess() {
        try {
            File exeDir = new File(context.getFilesDir(), "engine");
            exeDir.mkdir();
            Log.d(TAG, "Engine exeDir: " + exeDir.getAbsolutePath());
            exePath = copyFile(engineFileName, exeDir);
            File exeFile = new File(exePath);
            Log.d(TAG, "Engine exe path: " + exePath);
            Log.d(TAG, "Engine exe exists: " + exeFile.exists() +
                       ", size: " + exeFile.length() +
                       ", canRead: " + exeFile.canRead() +
                       ", canExecute: " + exeFile.canExecute());
            chmod(exePath);
            cleanUpExeDir(exeDir, exePath);

            // A single writer thread serves all engine processes (also after restarts)
            stdOutThread = new Thread(() -> {
                try {
                    String line;
                    while ((line = outLines.readLine()) != null) {
                        if (Thread.currentThread().isInterrupted())
                            return;
                        Process ep = engineProc;
                        if (ep == null) {
                            if (shuttingDown)
                                return;
                            continue; // Engine is restarting, state is replayed later
                        }
                        try {
                            line += "\n";
                            ep.getOutputStream().write(line.getBytes());
                            ep.getOutputStream().flush();
                        } catch (IOException e) {
                            Log.w(TAG, "Engine write error: " + e.getMessage());
                            outLines.close();
                        }
                    }
                } catch (RuntimeException e) {
                    Log.w(TAG, "Engine writer thread failed: " + e.getMessage());
                }
            });
            stdOutThread.start();

            launchProcess();
        } catch (IOException | SecurityException ex) {
            Log.e(TAG, "Engine startup failed: " + ex.getMessage(), ex);
            report.reportError(context.getString(R.string.engine_startup_failed, ex.getMessage()));
        }
    }

    /** Start the engine process and the threads that communicate with it. */
    private void launchProcess() throws IOException {
        ProcessBuilder pb = new ProcessBuilder(exePath);
        File cwd = null;
        if (engineWorkDir.canRead() && engineWorkDir.isDirectory())
            cwd = engineWorkDir;
        // Engines (e.g. Stockfish) may look for their NNUE network next to the executable
        File engineDir = engineFileName.getParentFile();
        if (engineDir != null && engineDir.isDirectory() && engineDir.canRead() &&
            hasNnueFile(engineDir))
            cwd = engineDir;
        if (cwd != null)
            pb.directory(cwd);
        configureProcessBuilder(pb);
        Log.d(TAG, "Starting engine process...");
        final Process ep;
        synchronized (EngineUtil.nativeLock) {
            ep = pb.start();
        }
        synchronized (stateLock) {
            engineProc = ep;
            procStartTime = System.currentTimeMillis();
            stderrTail.clear();
        }
        Log.d(TAG, "Engine process started successfully");
        reNice();

        startupThread = new Thread(() -> {
            try {
                Thread.sleep(30000);
            } catch (InterruptedException e) {
                return;
            }
            if (shuttingDown || ep != engineProc)
                return;
            if (!startedOk) {
                Log.e(TAG, "Engine produced no output after 30s");
                report.reportError(context.getString(R.string.engine_not_responding, exePath));
            } else if (isRunning && !isUCI) {
                report.reportError(context.getString(R.string.uci_protocol_error));
            }
        });
        startupThread.start();

        // Start a thread to read the engine output
        final Thread inThread = new Thread(() -> {
            InputStream is = ep.getInputStream();
            InputStreamReader isr = new InputStreamReader(is);
            BufferedReader br = new BufferedReader(isr, 8192);
            String line;
            try {
                boolean first = true;
                while ((line = br.readLine()) != null) {
                    if (Thread.currentThread().isInterrupted())
                        return;
                    if (first)
                        Log.d(TAG, "Engine first output: " + line);
                    boolean drop = false;
                    synchronized (stateLock) {
                        if (swallowUntilUciOk) {
                            drop = true;
                            if (line.equals("uciok"))
                                swallowUntilUciOk = false;
                        } else if (line.equals("uciok")) {
                            if (pendingUciOk > 0)
                                pendingUciOk--;
                        } else if (line.equals("readyok")) {
                            if (swallowReady > 0) {
                                swallowReady--;
                                drop = true;
                            } else if (pendingReady > 0) {
                                pendingReady--;
                            }
                        } else if (line.startsWith("bestmove")) {
                            searching = false;
                        }
                    }
                    if (!drop)
                        inLines.addLine(line);
                    if (first) {
                        startedOk = true;
                        isRunning = true;
                        first = false;
                    }
                }
                Log.d(TAG, "Engine stdout stream ended");
            } catch (IOException e) {
                Log.w(TAG, "Engine stdout read error: " + e.getMessage());
            }
        });
        stdInThread = inThread;
        inThread.start();

        // Start a thread to read and log stderr (to logcat + log file)
        stdErrThread = new Thread(() -> {
            BufferedWriter logWriter = null;
            try {
                File logFile = getEngineLogFile();
                if (logFile != null) {
                    logWriter = new BufferedWriter(new FileWriter(logFile, true));
                    SimpleDateFormat sdf = new SimpleDateFormat(
                            "yyyy-MM-dd HH:mm:ss", Locale.US);
                    logWriter.write("--- Engine started " + sdf.format(new Date()) + " ---\n");
                    logWriter.flush();
                }
            } catch (IOException e) {
                Log.w(TAG, "Could not open engine log file: " + e.getMessage());
            }
            try (BufferedReader br = new BufferedReader(
                    new InputStreamReader(ep.getErrorStream()), 4096)) {
                String line;
                while ((line = br.readLine()) != null) {
                    if (Thread.currentThread().isInterrupted())
                        break;
                    Log.w(TAG, "Engine stderr: " + line);
                    synchronized (stderrTail) {
                        stderrTail.addLast(line);
                        while (stderrTail.size() > 4)
                            stderrTail.removeFirst();
                    }
                    if (logWriter != null) {
                        try {
                            logWriter.write(line);
                            logWriter.newLine();
                            logWriter.flush();
                        } catch (IOException ignore) {
                        }
                    }
                }
            } catch (IOException e) {
                // stream closed
            } finally {
                if (logWriter != null) {
                    try { logWriter.close(); } catch (IOException ignore) {}
                }
            }
        });
        stdErrThread.start();

        // Start a thread that detects engine termination
        exitThread = new Thread(() -> {
            int exitCode;
            try {
                exitCode = ep.waitFor();
            } catch (InterruptedException e) {
                return;
            }
            if (shuttingDown || ep != engineProc)
                return;
            onProcessExit(ep, exitCode, inThread);
        });
        exitThread.start();
    }

    /** Called when the engine process has terminated without being asked to. */
    private void onProcessExit(Process ep, int exitCode, Thread inThread) {
        isRunning = false;
        try {
            inThread.join(1000); // Let the GUI see the last output from the engine
        } catch (InterruptedException e) {
            return;
        }
        boolean canRestart;
        synchronized (stateLock) {
            if (System.currentTimeMillis() - procStartTime > 30000)
                restartCount = 0;
            canRestart = startedOk && uciSent && restartCount < MAX_RESTARTS;
            if (canRestart)
                restartCount++;
        }
        Log.w(TAG, "Engine process terminated, exit code " + exitCode +
                   (canRestart ? ", restarting" : ""));
        if (canRestart) {
            try {
                Thread.sleep(200);
                restartEngine();
                return;
            } catch (InterruptedException e) {
                return;
            } catch (IOException | RuntimeException e) {
                Log.e(TAG, "Engine restart failed: " + e.getMessage(), e);
            }
        }
        if (shuttingDown)
            return;
        StringBuilder msg = new StringBuilder();
        msg.append(context.getString(startedOk ? R.string.engine_terminated
                                               : R.string.failed_to_start_engine));
        msg.append(" (exit code ").append(exitCode).append(')');
        try {
            Thread.sleep(100); // Give the stderr reader time to collect the last lines
        } catch (InterruptedException ignore) {
        }
        synchronized (stderrTail) {
            for (String l : stderrTail)
                msg.append('\n').append(l);
        }
        inLines.close();
        report.reportError(msg.toString());
    }

    /** Start a new engine process and replay the UCI session to it. */
    private void restartEngine() throws IOException, InterruptedException {
        Process old = engineProc;
        if (old != null)
            old.destroy();
        synchronized (stateLock) {
            if (shuttingDown)
                return;
            engineProc = null;
            outLines.clear();
            launchProcess();

            swallowUntilUciOk = pendingUciOk == 0;
            outLines.addLine("uci");
            for (String opt : setupOptions.values())
                outLines.addLine(opt);
            if (newGameSent)
                outLines.addLine("ucinewgame");
            swallowReady = 1;
            outLines.addLine("isready");
            for (int i = 0; i < pendingReady; i++)
                outLines.addLine("isready");
            if (searching && lastPosition != null && lastGo != null) {
                outLines.addLine(lastPosition);
                outLines.addLine(lastGo);
                if (stopSent)
                    outLines.addLine("stop");
            } else if (lastPosition != null) {
                outLines.addLine(lastPosition);
            }
        }
    }

    /** Remember what the GUI has sent so it can be replayed after a restart. */
    private void trackCommand(String data) {
        if (data == null)
            return;
        String cmd = data.trim();
        if (cmd.equals("uci")) {
            uciSent = true;
            pendingUciOk++;
        } else if (cmd.startsWith("setoption")) {
            String[] tokens = cmd.split("\\s+");
            StringBuilder name = new StringBuilder();
            boolean inName = false;
            for (String t : tokens) {
                if (t.equals("name")) { inName = true; continue; }
                if (t.equals("value")) break;
                if (inName) name.append(t.toLowerCase(Locale.US)).append(' ');
            }
            setupOptions.put(name.toString().trim(), data);
        } else if (cmd.equals("isready")) {
            pendingReady++;
        } else if (cmd.equals("ucinewgame")) {
            newGameSent = true;
        } else if (cmd.startsWith("position")) {
            lastPosition = data;
        } else if (cmd.startsWith("go")) {
            lastGo = data;
            searching = true;
            stopSent = false;
        } else if (cmd.equals("stop")) {
            stopSent = true;
        }
    }

    /** Try to lower the engine process priority.
     *  Uses reflection to access the private "pid" field of the Process object
     *  because the standard Java Process API does not expose the native PID
     *  (prior to Java 9's Process.pid()). The priority is lowered via a JNI
     *  call to setpriority(2) so the engine doesn't starve the UI thread. */
    private void reNice() {
        try {
            java.lang.reflect.Field f = engineProc.getClass().getDeclaredField("pid");
            f.setAccessible(true);
            int pid = f.getInt(engineProc);
            EngineUtil.reNice(pid, 10);
        } catch (Throwable ignore) {
        }
    }

    /** Remove all files except exePath from exeDir. */
    private void cleanUpExeDir(File exeDir, String exePath) {
        try {
            exePath = new File(exePath).getCanonicalPath();
            File[] files = exeDir.listFiles();
            if (files == null)
                return;
            for (File f : files) {
                if (!f.getCanonicalPath().equals(exePath) && !keepExeDirFile(f))
                    f.delete();
            }
        } catch (IOException ignore) {
        }
    }

    private boolean keepExeDirFile(File f) {
        return InternalStockFish.keepExeDirFile(f);
    }

    private int hashMB = -1;
    private String gaviotaTbPath = "";
    private String syzygyPath = "";
    private boolean optionsInitialized = false;

    @Override
    public void initOptions(EngineOptions engineOptions) {
        super.initOptions(engineOptions);
        hashMB = getHashMB(engineOptions);
        setOption("Hash", hashMB);
        syzygyPath = engineOptions.getEngineRtbPath(false);
        setOption("SyzygyPath", syzygyPath);
        gaviotaTbPath = engineOptions.getEngineGtbPath(false);
        setOption("GaviotaTbPath", gaviotaTbPath);
        optionsInitialized = true;
    }

    @Override
    protected File getOptionsFile() {
        return new File(engineFileName.getAbsolutePath() + ".ini");
    }

    /** Reduce too large hash sizes. */
    private static int getHashMB(EngineOptions engineOptions) {
        int hashMB = engineOptions.hashMB;
        if (hashMB > 16 && !engineOptions.unSafeHash) {
            int maxMem = (int)(Runtime.getRuntime().maxMemory() / (1024*1024));
            if (maxMem < 16)
                maxMem = 16;
            if (hashMB > maxMem)
                hashMB = maxMem;
        }
        return hashMB;
    }

    @Override
    public boolean optionsOk(EngineOptions engineOptions) {
        if (!optionsInitialized)
            return true;
        if (hashMB != getHashMB(engineOptions))
            return false;
        if (hasOption("gaviotatbpath") && !gaviotaTbPath.equals(engineOptions.getEngineGtbPath(false)))
            return false;
        if (hasOption("syzygypath") && !syzygyPath.equals(engineOptions.getEngineRtbPath(false)))
            return false;
        return true;
    }

    @Override
    public String readLineFromEngine(int timeoutMillis) {
        String ret = inLines.readLine(timeoutMillis);
        if (ret == null)
            return null;
        if (ret.length() > 0) {
//            System.out.printf("Engine -> GUI: %s\n", ret);
        }
        return ret;
    }

    @Override
    public void writeLineToEngine(String data) {
        synchronized (stateLock) {
            trackCommand(data);
            outLines.addLine(data);
        }
    }

    @Override
    public void shutDown() {
        shuttingDown = true;
        if (startupThread != null)
            startupThread.interrupt();
        if (exitThread != null)
            exitThread.interrupt();
        super.shutDown();
        Process proc = engineProc;
        if (proc != null) {
            for (int i = 0; i < 25; i++) {
                try {
                    proc.exitValue();
                    break;
                } catch (IllegalThreadStateException e) {
                    try { Thread.sleep(10); } catch (InterruptedException ignore) { }
                }
            }
            proc.destroy();
        }
        engineProc = null;
        outLines.close();
        inLines.close();
        if (stdInThread != null)
            stdInThread.interrupt();
        if (stdErrThread != null)
            stdErrThread.interrupt();
        if (stdOutThread != null)
            stdOutThread.interrupt();
    }

    protected String copyFile(File from, File exeDir) throws IOException {
        File to = new File(exeDir, "engine.exe");
        new File(internalSFPath()).delete();
        if (to.exists() && (from.length() == to.length()) && (from.lastModified() == to.lastModified()))
            return to.getAbsolutePath();
        try (FileInputStream fis = new FileInputStream(from);
             FileChannel inFC = fis.getChannel();
             FileOutputStream fos = new FileOutputStream(to);
             FileChannel outFC = fos.getChannel()) {
            long cnt = outFC.transferFrom(inFC, 0, inFC.size());
            if (cnt < inFC.size())
                throw new IOException("File copy failed");
        } finally {
            to.setLastModified(from.lastModified());
        }
        return to.getAbsolutePath();
    }

    protected void chmod(String exePath) throws IOException {
        if (!EngineUtil.chmod(exePath))
            throw new IOException("chmod failed");
    }
}
