/*
    DroidFish - An Android chess program.
    Copyright (C) 2020  Peter Österlund, peterosterlund2@gmail.com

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

import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.Resources;
import android.graphics.drawable.StateListDrawable;
import android.net.Uri;
import android.os.Build;
import android.provider.DocumentsContract;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;

import com.caverock.androidsvg.SVG;
import com.caverock.androidsvg.SVGParseException;

import org.petero.droidfish.R;
import org.petero.droidfish.SVGPictureDrawable;

import java.io.File;

public class FileBrowseUtil {

    public static String getPickAction(boolean pickDirectory) {
        // Kept for compatibility; callers should use createOpenDocumentIntent() instead.
        return pickDirectory ? Intent.ACTION_OPEN_DOCUMENT_TREE
                             : Intent.ACTION_OPEN_DOCUMENT;
    }

    /** System document picker for opening a file (PGN, FEN, etc.). */
    public static Intent createOpenDocumentIntent(String mimeType) {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType(mimeType != null ? mimeType : "*/*");
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
                | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        if (Build.VERSION.SDK_INT >= 19)
            i.putExtra(Intent.EXTRA_MIME_TYPES, extraMimeTypes(mimeType));
        if (Build.VERSION.SDK_INT >= 26)
            i.putExtra(DocumentsContract.EXTRA_INITIAL_URI, suggestedStartUri());
        return i;
    }

    /** System document picker for creating/saving a file. */
    public static Intent createCreateDocumentIntent(String mimeType, String suggestedName) {
        Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType(mimeType != null ? mimeType : "application/x-chess-pgn");
        if (suggestedName != null && !suggestedName.isEmpty())
            i.putExtra(Intent.EXTRA_TITLE, suggestedName);
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
                | Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        if (Build.VERSION.SDK_INT >= 26)
            i.putExtra(DocumentsContract.EXTRA_INITIAL_URI, suggestedStartUri());
        return i;
    }

    /** System picker for a directory. */
    public static Intent createOpenTreeIntent() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
                | Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION
                | Intent.FLAG_GRANT_PREFIX_URI_PERMISSION);
        if (Build.VERSION.SDK_INT >= 26)
            i.putExtra(DocumentsContract.EXTRA_INITIAL_URI, suggestedStartUri());
        return i;
    }

    private static String[] extraMimeTypes(String primary) {
        if (primary != null && primary.contains("pgn"))
            return new String[]{"application/x-chess-pgn", "application/vnd.chess-pgn",
                    "text/plain", "application/octet-stream", "*/*"};
        if (primary != null && primary.contains("fen"))
            return new String[]{"application/x-chess-fen", "text/plain",
                    "application/octet-stream", "*/*"};
        if (primary != null && primary.contains("json"))
            return new String[]{"application/json", "text/plain", "*/*"};
        return new String[]{"*/*"};
    }

    private static Uri suggestedStartUri() {
        try {
            File ext = android.os.Environment.getExternalStorageDirectory();
            File pgn = new File(ext, "DroidFish/pgn");
            if (!pgn.isDirectory())
                pgn = ext;
            return Uri.fromFile(pgn);
        } catch (Exception e) {
            return null;
        }
    }

    public static boolean hasBrowser(PackageManager pMan, boolean pickDirectory) {
        // Always use the system document picker (SAF). The old OI File Manager
        // action is no longer required.
        return true;
    }

    public static void setBrowseImage(Resources r, ImageView button, boolean visible) {
        button.setVisibility(visible ? View.VISIBLE : View.GONE);

        try {
            SVG svg = SVG.getFromResource(r, R.raw.open_file);
            button.setBackgroundDrawable(new SVGPictureDrawable(svg));
        } catch (SVGParseException ignore) {
        }

        try {
            SVG touched = SVG.getFromResource(r, R.raw.touch);
            StateListDrawable sld = new StateListDrawable();
            sld.addState(new int[]{android.R.attr.state_pressed}, new SVGPictureDrawable(touched));
            button.setImageDrawable(sld);
        } catch (SVGParseException ignore) {
        }

        int bWidth  = Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP,
                                                           36, r.getDisplayMetrics()));
        int bHeight = Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP,
                                                           32, r.getDisplayMetrics()));
        ViewGroup.LayoutParams lp = button.getLayoutParams();
        lp.width = bWidth;
        lp.height = bHeight;
        button.setLayoutParams(lp);
        button.setPadding(0,0,0,0);
        button.setScaleType(ImageView.ScaleType.FIT_XY);
    }
}
