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

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Locale;

import android.os.Environment;
import android.util.Log;

/** Stockfish 11 engine running as a process started from bundled native library. */
public class InternalStockFish extends ExternalEngine {
    private static final String TAG = "InternalStockFish";

    public InternalStockFish(Report report, String workDir) {
        super("", workDir, report);
    }

    @Override
    protected File getOptionsFile() {
        File extDir = Environment.getExternalStorageDirectory();
        return new File(extDir, "/DroidFish/uci/stockfish.ini");
    }

    @Override
    protected boolean editableOption(String name) {
        name = name.toLowerCase(Locale.US);
        if (!super.editableOption(name))
            return false;
        if (name.equals("skill level") || name.equals("write debug log") ||
            name.equals("write search log"))
            return false;
        return true;
    }

    @Override
    protected String copyFile(File from, File exeDir) throws IOException {
        String exePath = EngineUtil.internalStockFishPath(context);
        File exe = new File(exePath);
        Log.d(TAG, "Internal Stockfish 11 path: " + exePath
                + " exists=" + exe.exists()
                + " size=" + exe.length()
                + " canExec=" + exe.canExecute());
        if (!exe.exists()) {
            File to = new File(exeDir, "engine.exe");
            copyAssetFile(EngineUtil.internalStockFishName(), to);
            exePath = to.getAbsolutePath();
        }
        return exePath;
    }

    @Override
    protected void chmod(String exePath) {
        File f = new File(exePath);
        if (f.getParent() != null && f.getParent().equals(context.getApplicationInfo().nativeLibraryDir))
            return;
        try {
            super.chmod(exePath);
        } catch (IOException e) {
            Log.w(TAG, "chmod failed: " + e.getMessage());
        }
    }

    private void copyAssetFile(String assetName, File targetFile) throws IOException {
        try (InputStream is = context.getAssets().open(assetName);
             OutputStream os = new FileOutputStream(targetFile)) {
            byte[] buf = new byte[8192];
            int len;
            while ((len = is.read(buf)) > 0)
                os.write(buf, 0, len);
        }
    }

    public static boolean keepExeDirFile(File f) {
        return false;
    }
}
