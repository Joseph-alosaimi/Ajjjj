/*
    DroidFish - An Android chess program.
    Copyright (C) 2013  Peter Österlund, peterosterlund2@gmail.com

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

package org.petero.droidfish.activities.util;

import android.content.ContentResolver;
import android.net.Uri;
import android.util.Pair;

import org.petero.droidfish.DroidFishApp;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;

public class FENFile {
    private final File fileName;
    private Uri contentUri;
    private ContentResolver resolver;

    public FENFile(String fileName) {
        if (fileName != null && fileName.startsWith("content:")) {
            this.fileName = null;
            this.contentUri = Uri.parse(fileName);
            this.resolver = DroidFishApp.getContext().getContentResolver();
        } else {
            this.fileName = new File(fileName);
        }
    }

    public FENFile(Uri uri, ContentResolver resolver) {
        this.fileName = null;
        this.contentUri = uri;
        this.resolver = resolver;
    }

    public final String getName() {
        if (contentUri != null)
            return contentUri.toString();
        return fileName.getAbsolutePath();
    }

    public long lastModified() {
        if (fileName != null)
            return fileName.lastModified();
        return 0;
    }

    public static final class FenInfo {
        public int gameNo;
        public String fen;

        FenInfo(int gameNo, String fen) {
            this.gameNo = gameNo;
            this.fen = fen;
        }

        public String toString() {
            StringBuilder info = new StringBuilder(128);
            info.append(gameNo);
            info.append(". ");
            info.append(fen);
            return info.toString();
        }
    }

    public enum FenInfoResult {
        OK,
        OUT_OF_MEMORY;
    }

    /** Read all FEN strings (one per line) in a file. */
    public final Pair<FenInfoResult,ArrayList<FenInfo>> getFenInfo() {
        ArrayList<FenInfo> fensInFile = new ArrayList<>();
        try (InputStream is = openInputStream();
             BufferedReader f = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
            int fenNo = 1;
            while (true) {
                String line = f.readLine();
                if (line == null)
                    break; // EOF
                if ((line.length() == 0) || (line.charAt(0) == '#'))
                    continue;
                FenInfo fi = new FenInfo(fenNo++, line.trim());
                fensInFile.add(fi);
            }
        } catch (IOException ignore) {
        } catch (OutOfMemoryError e) {
            fensInFile.clear();
            fensInFile = null;
            return new Pair<>(FenInfoResult.OUT_OF_MEMORY, null);
        }
        return new Pair<>(FenInfoResult.OK, fensInFile);
    }

    private InputStream openInputStream() throws IOException {
        if (contentUri != null && resolver != null) {
            InputStream is = resolver.openInputStream(contentUri);
            if (is == null)
                throw new IOException("Cannot open content URI: " + contentUri);
            return is;
        }
        return new FileInputStream(fileName);
    }
}
