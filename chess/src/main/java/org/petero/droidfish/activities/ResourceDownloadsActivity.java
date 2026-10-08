/*
    DroidFish - An Android chess program.
    Copyright (C) 2026  Peter Österlund, peterosterlund2@gmail.com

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

package org.petero.droidfish.activities;

import android.Manifest;
import android.app.AlertDialog;
import android.app.ProgressDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.preference.PreferenceManager;
import android.provider.Settings;
import android.text.InputType;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.RecyclerView;
import androidx.viewpager2.widget.ViewPager2;

import com.google.android.material.tabs.TabLayout;
import com.google.android.material.tabs.TabLayoutMediator;

import org.petero.droidfish.DroidFishApp;
import org.petero.droidfish.R;
import org.petero.droidfish.Util;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.GZIPInputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Download engines, opening books (Polyglot/ABK/CTG), PGN collections and
 * endgame tablebases (Gaviota/Syzygy) directly into the DroidFish folders,
 * so that they are immediately usable by the program.
 */
public class ResourceDownloadsActivity extends AppCompatActivity {
    /** Result extra: path of a downloaded PGN file that should be opened. */
    public static final String EXTRA_LOAD_PGN = "org.petero.droidfish.resourceLoadPgn";
    /** Result extra: true if tablebase files were downloaded. */
    public static final String EXTRA_TB_CHANGED = "org.petero.droidfish.resourceTbChanged";

    private static final String PREF_PREFIX = "resourceDownload_";
    private static final int PERM_REQUEST_STORAGE = 4711;
    private static final long LARGE_DOWNLOAD = 150L * 1024 * 1024;

    private enum Kind { ENGINE, BOOK, PGN, GTB, RTB }
    private enum Pack { NONE, ZIP, TAR, TAR_GZ, LISTING }

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final Intent resultData = new Intent();
    private final List<ResourceAdapter> adapters = new ArrayList<>();
    private volatile boolean cancelled = false;
    private Runnable pendingAfterPermission = null;

    /** Description of one downloadable resource. */
    private static class Item {
        final String id;
        final String title;
        final String subtitle;
        final Kind kind;
        final Pack pack;
        final String url;
        final String destName;      // Target file name (NONE / TAR / TAR_GZ)
        final String[] exts;        // Extensions to keep (ZIP / LISTING)
        final int maxPieces;        // Max pieces for LISTING (0 = no limit)
        final long approxSize;      // Approximate download size in bytes, 0 if unknown
        final String site;          // Web page describing the resource
        final boolean builtin;

        Item(String id, String title, String subtitle, Kind kind, Pack pack, String url,
             String destName, String[] exts, int maxPieces, long approxSize, String site,
             boolean builtin) {
            this.id = id;
            this.title = title;
            this.subtitle = subtitle;
            this.kind = kind;
            this.pack = pack;
            this.url = url;
            this.destName = destName;
            this.exts = exts;
            this.maxPieces = maxPieces;
            this.approxSize = approxSize;
            this.site = site;
            this.builtin = builtin;
        }
    }

    // ------------------------------------------------------------------------
    // Activity life cycle

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Util.setFullScreenMode(this, PreferenceManager.getDefaultSharedPreferences(this));
        setContentView(R.layout.activity_resource_downloads);
        setTitle(R.string.resource_downloads_title);

        TabLayout tabs = findViewById(R.id.resource_tabs);
        ViewPager2 pager = findViewById(R.id.resource_pager);
        pager.setOffscreenPageLimit(3);
        pager.setAdapter(new PageAdapter());
        new TabLayoutMediator(tabs, pager, (tab, position) -> {
            switch (position) {
            case 0: tab.setText(R.string.resource_tab_engines); break;
            case 1: tab.setText(R.string.resource_tab_opening_books); break;
            case 2: tab.setText(R.string.resource_tab_pgn); break;
            default: tab.setText(R.string.resource_tab_endgames); break;
            }
        }).attach();
        setResult(RESULT_OK, resultData);
    }

    @Override
    protected void attachBaseContext(Context newBase) {
        super.attachBaseContext(DroidFishApp.setLanguage(newBase, false));
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshLists();
    }

    @Override
    protected void onDestroy() {
        cancelled = true;
        executor.shutdownNow();
        super.onDestroy();
    }

    // ------------------------------------------------------------------------
    // Folders

    private static File baseDir() {
        return new File(Environment.getExternalStorageDirectory(), "DroidFish");
    }

    private static File dirFor(Kind kind) {
        switch (kind) {
        case ENGINE: return new File(baseDir(), "uci");
        case BOOK:   return new File(baseDir(), "book");
        case PGN:    return new File(baseDir(), "pgn");
        case GTB:    return new File(baseDir(), "gtb");
        default:     return new File(baseDir(), "rtb");
        }
    }

    // ------------------------------------------------------------------------
    // Catalog

    private static boolean isArm64() {
        for (String abi : Build.SUPPORTED_ABIS)
            if ("arm64-v8a".equals(abi))
                return true;
        return false;
    }

    private static boolean isArm32() {
        for (String abi : Build.SUPPORTED_ABIS)
            if ("armeabi-v7a".equals(abi))
                return true;
        return false;
    }

    private Item stockfish(String version, String tag, String arm64Asset, String arm7Asset,
                           long size) {
        String base = "https://github.com/official-stockfish/Stockfish/releases/download/" + tag + "/";
        String asset = isArm64() ? arm64Asset : (isArm32() ? arm7Asset : null);
        Pack pack = (asset != null && asset.endsWith(".tar.gz")) ? Pack.TAR_GZ : Pack.TAR;
        String abiText = isArm64() ? "ARM64" : (isArm32() ? "ARMv7" : Build.SUPPORTED_ABIS[0]);
        return new Item("sf_" + version, "Stockfish " + version,
                "UCI · NNUE · " + abiText + " · ~" + formatSize(size) + " · github.com/official-stockfish",
                Kind.ENGINE, pack, asset == null ? null : base + asset,
                "Stockfish " + version, null, 0, size,
                "https://github.com/official-stockfish/Stockfish/releases/tag/" + tag, false);
    }

    private List<Item> catalog(int tab) {
        List<Item> list = new ArrayList<>();
        final String gm = "https://raw.githubusercontent.com/gmcheems-org/free-opening-books/main/books/bin/";
        final String gmSite = "https://github.com/gmcheems-org/free-opening-books";
        final String hiarcs = "https://www.hiarcs.com/book-downloads/";
        final String hiarcsSite = "https://www.hiarcs.com/chess-opening-book-free.htm";
        final String pgnm = "https://www.pgnmentor.com/";
        final String pgnmSite = "https://www.pgnmentor.com/files.html";
        final String lichessTb = "https://tablebase.lichess.ovh/tables/standard/";
        switch (tab) {
        case 0:
            list.add(new Item("builtin_sf11", "Stockfish 11", getString(R.string.resource_builtin_engine),
                    Kind.ENGINE, Pack.NONE, null, null, null, 0, 0,
                    "https://github.com/official-stockfish/Stockfish/releases/tag/sf_11", true));
            list.add(new Item("builtin_cuckoo", "CuckooChess", getString(R.string.resource_builtin_engine),
                    Kind.ENGINE, Pack.NONE, null, null, null, 0, 0,
                    "https://github.com/peterosterlund2/droidfish", true));
            list.add(stockfish("19", "sf_19", "stockfish-android-arm64-universal.tar.gz",
                    "stockfish-android-armv7-neon.tar.gz", 80233187L));
            list.add(stockfish("18", "sf_18", "stockfish-android-armv8.tar",
                    "stockfish-android-armv7-neon.tar", 115578880L));
            list.add(stockfish("17.1", "sf_17.1", "stockfish-android-armv8.tar",
                    "stockfish-android-armv7-neon.tar", 81305600L));
            list.add(stockfish("16.1", "sf_16.1", "stockfish-android-armv8.tar",
                    "stockfish-android-armv7-neon.tar", 71516160L));
            list.add(stockfish("16", "sf_16", "stockfish-android-armv8.tar",
                    "stockfish-android-armv7-neon.tar", 42823680L));
            break;
        case 1:
            list.add(new Item("bk_gm2001", "GM2001.bin", "Polyglot (.bin) · 475 KB · gmcheems-org",
                    Kind.BOOK, Pack.NONE, gm + "gm2001.bin", "gm2001.bin", null, 0, 486656L, gmSite, false));
            list.add(new Item("bk_komodo", "Komodo.bin", "Polyglot (.bin) · 8.8 MB · gmcheems-org",
                    Kind.BOOK, Pack.NONE, gm + "komodo.bin", "komodo.bin", null, 0, 9250016L, gmSite, false));
            list.add(new Item("bk_rodent", "Rodent.bin", "Polyglot (.bin) · 2.7 MB · gmcheems-org",
                    Kind.BOOK, Pack.NONE, gm + "rodent.bin", "rodent.bin", null, 0, 2805680L, gmSite, false));
            list.add(new Item("bk_performance", "Performance.bin", "Polyglot (.bin) · 1.4 MB · python-chess",
                    Kind.BOOK, Pack.NONE,
                    "https://raw.githubusercontent.com/niklasf/python-chess/master/data/polyglot/performance.bin",
                    "performance.bin", null, 0, 1487264L, "https://github.com/niklasf/python-chess", false));
            list.add(new Item("bk_hiarcs_abk", "HIARCS Book Ref 2550 Lite (ABK)",
                    "Arena (.abk) · zip 12 MB · hiarcs.com",
                    Kind.BOOK, Pack.ZIP, hiarcs + "HIARCSBookRef2550Lite-abk.zip", null,
                    new String[]{".abk"}, 0, 12435531L, hiarcsSite, false));
            list.add(new Item("bk_prime_abk", "Prime.abk", "Arena (.abk) · 7.2 MB · Thibor/BookReaderAbk",
                    Kind.BOOK, Pack.NONE,
                    "https://raw.githubusercontent.com/Thibor/BookReaderAbk/master/Release/prime.abk",
                    "prime.abk", null, 0, 7600544L, "https://github.com/Thibor/BookReaderAbk", false));
            list.add(new Item("bk_hiarcs_ctg", "HIARCS Book Ref 2550 Lite (CTG)",
                    "ChessBase (.ctg/.ctb/.cto) · zip 58 MB · hiarcs.com",
                    Kind.BOOK, Pack.ZIP, hiarcs + "HIARCSBookRef2550Lite-ctg.zip", null,
                    new String[]{".ctg", ".ctb", ".cto"}, 0, 60803016L, hiarcsSite, false));
            list.add(new Item("bk_h12_ctg", "HIARCS 12 Book (CTG)",
                    "ChessBase (.ctg/.ctb/.cto) · zip 23 MB · hiarcs.com",
                    Kind.BOOK, Pack.ZIP, hiarcs + "H12Book.zip", null,
                    new String[]{".ctg", ".ctb", ".cto"}, 0, 23937638L, hiarcsSite, false));
            break;
        case 2:
            list.add(new Item("pgn_kasparov_db", "Kasparov vs Deep Blue 1997", "PGN · python-chess",
                    Kind.PGN, Pack.NONE,
                    "https://raw.githubusercontent.com/niklasf/python-chess/master/data/pgn/kasparov-deep-blue-1997.pgn",
                    "kasparov-deep-blue-1997.pgn", null, 0, 0, "https://github.com/niklasf/python-chess", false));
            list.add(new Item("pgn_wc1886", "World Championship 1886", "PGN · Steinitz – Zukertort · pgnmentor.com",
                    Kind.PGN, Pack.NONE, pgnm + "events/WorldChamp1886.pgn", "WorldChamp1886.pgn",
                    null, 0, 13757L, pgnmSite, false));
            list.add(new Item("pgn_wc1972", "World Championship 1972", "PGN · Fischer – Spassky · pgnmentor.com",
                    Kind.PGN, Pack.NONE, pgnm + "events/WorldChamp1972.pgn", "WorldChamp1972.pgn",
                    null, 0, 14997L, pgnmSite, false));
            list.add(new Item("pgn_cand1953", "Candidates 1953 (Zurich)", "PGN · pgnmentor.com",
                    Kind.PGN, Pack.NONE, pgnm + "events/Candidates1953.pgn", "Candidates1953.pgn",
                    null, 0, 135035L, pgnmSite, false));
            String[][] players = {
                {"Carlsen", "1.8 MB"}, {"Kasparov", "400 KB"}, {"Anand", "850 KB"},
                {"Fischer", "165 KB"}, {"Tal", "430 KB"}, {"Capablanca", "110 KB"}, {"Morphy", "33 KB"},
            };
            for (String[] p : players)
                list.add(new Item("pgn_player_" + p[0], p[0] + " – " + getString(R.string.resource_all_games),
                        "PGN · zip " + p[1] + " · pgnmentor.com",
                        Kind.PGN, Pack.ZIP, pgnm + "players/" + p[0] + ".zip", null,
                        new String[]{".pgn"}, 0, 0, pgnmSite, false));
            break;
        default:
            list.add(new Item("rtb_wdl_3", "Syzygy 3-men (WDL .rtbw)", "Syzygy · 5 files · tablebase.lichess.ovh",
                    Kind.RTB, Pack.LISTING, lichessTb + "3-4-5-wdl/", null, new String[]{".rtbw"}, 3, 0,
                    "https://tablebase.lichess.ovh/tables/standard/", false));
            list.add(new Item("rtb_dtz_3", "Syzygy 3-men (DTZ .rtbz)", "Syzygy · 5 files · tablebase.lichess.ovh",
                    Kind.RTB, Pack.LISTING, lichessTb + "3-4-5-dtz/", null, new String[]{".rtbz"}, 3, 0,
                    "https://tablebase.lichess.ovh/tables/standard/", false));
            list.add(new Item("rtb_wdl_4", "Syzygy 3-4 men (WDL .rtbw)", "Syzygy · 35 files · ~1 MB · tablebase.lichess.ovh",
                    Kind.RTB, Pack.LISTING, lichessTb + "3-4-5-wdl/", null, new String[]{".rtbw"}, 4, 0,
                    "https://tablebase.lichess.ovh/tables/standard/", false));
            list.add(new Item("rtb_dtz_4", "Syzygy 3-4 men (DTZ .rtbz)", "Syzygy · 35 files · ~1 MB · tablebase.lichess.ovh",
                    Kind.RTB, Pack.LISTING, lichessTb + "3-4-5-dtz/", null, new String[]{".rtbz"}, 4, 0,
                    "https://tablebase.lichess.ovh/tables/standard/", false));
            list.add(new Item("rtb_wdl_5", "Syzygy 3-4-5 men (WDL .rtbw)", "Syzygy · 145 files · ~380 MB · tablebase.lichess.ovh",
                    Kind.RTB, Pack.LISTING, lichessTb + "3-4-5-wdl/", null, new String[]{".rtbw"}, 5, 400L * 1024 * 1024,
                    "https://tablebase.lichess.ovh/tables/standard/", false));
            list.add(new Item("rtb_dtz_5", "Syzygy 3-4-5 men (DTZ .rtbz)", "Syzygy · 145 files · ~560 MB · tablebase.lichess.ovh",
                    Kind.RTB, Pack.LISTING, lichessTb + "3-4-5-dtz/", null, new String[]{".rtbz"}, 5, 590L * 1024 * 1024,
                    "https://tablebase.lichess.ovh/tables/standard/", false));
            list.add(new Item("gtb_3", "Gaviota 3-men (.gtb.cp4)", "Gaviota (GTB) · 5 files · tablebase.lichess.ovh",
                    Kind.GTB, Pack.LISTING, lichessTb + "Gaviota/", null, new String[]{".gtb.cp4"}, 3, 0,
                    "https://www.chessprogramming.org/Gaviota_Tablebases", false));
            list.add(new Item("gtb_4", "Gaviota 3-4 men (.gtb.cp4)", "Gaviota (GTB) · 35 files · ~7 MB · tablebase.lichess.ovh",
                    Kind.GTB, Pack.LISTING, lichessTb + "Gaviota/", null, new String[]{".gtb.cp4"}, 4, 0,
                    "https://www.chessprogramming.org/Gaviota_Tablebases", false));
            list.add(new Item("gtb_5", "Gaviota 3-4-5 men (.gtb.cp4)", "Gaviota (GTB) · 145 files · ~6.5 GB · tablebase.lichess.ovh",
                    Kind.GTB, Pack.LISTING, lichessTb + "Gaviota/", null, new String[]{".gtb.cp4"}, 5, 6500L * 1024 * 1024,
                    "https://www.chessprogramming.org/Gaviota_Tablebases", false));
            break;
        }
        return list;
    }

    private static Kind kindForTab(int tab) {
        switch (tab) {
        case 0: return Kind.ENGINE;
        case 1: return Kind.BOOK;
        case 2: return Kind.PGN;
        default: return Kind.RTB;
        }
    }

    // ------------------------------------------------------------------------
    // Installed state

    private SharedPreferences prefs() {
        return PreferenceManager.getDefaultSharedPreferences(this);
    }

    /** Files produced by the last successful download of an item. Primary file first. */
    private List<File> installedFiles(Item item) {
        List<File> ret = new ArrayList<>();
        String s = prefs().getString(PREF_PREFIX + item.id, "");
        if (s.isEmpty())
            return ret;
        for (String p : s.split("\n"))
            if (!p.isEmpty())
                ret.add(new File(p));
        return ret;
    }

    private boolean isInstalled(Item item) {
        if (item.builtin)
            return true;
        List<File> files = installedFiles(item);
        if (files.isEmpty())
            return false;
        for (File f : files)
            if (!f.exists() || f.length() == 0)
                return false;
        return true;
    }

    private void storeInstalled(Item item, List<File> files) {
        StringBuilder sb = new StringBuilder();
        for (File f : files) {
            if (sb.length() > 0)
                sb.append('\n');
            sb.append(f.getAbsolutePath());
        }
        prefs().edit().putString(PREF_PREFIX + item.id, sb.toString()).apply();
    }

    private void refreshLists() {
        for (ResourceAdapter a : adapters)
            a.notifyDataSetChanged();
    }

    // ------------------------------------------------------------------------
    // Pages

    private class PageAdapter extends RecyclerView.Adapter<PageVH> {
        @NonNull
        @Override
        public PageVH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.resource_download_page, parent, false);
            return new PageVH(v);
        }

        @Override
        public void onBindViewHolder(@NonNull PageVH holder, int position) {
            holder.bind(position);
        }

        @Override
        public int getItemCount() { return 4; }
    }

    private class PageVH extends RecyclerView.ViewHolder {
        final ListView list;
        final TextView folder;
        final Button fromUrl;

        PageVH(@NonNull View itemView) {
            super(itemView);
            list = itemView.findViewById(R.id.resource_list);
            folder = itemView.findViewById(R.id.resource_folder);
            fromUrl = itemView.findViewById(R.id.resource_from_url);
        }

        void bind(int tab) {
            ResourceAdapter adapter = new ResourceAdapter(ResourceDownloadsActivity.this, catalog(tab));
            adapters.add(adapter);
            list.setAdapter(adapter);
            list.setOnItemClickListener((parent, view, position, id) ->
                    showItemMenu(adapter.getItem(position)));
            Kind kind = kindForTab(tab);
            String dirs = dirFor(kind).getAbsolutePath();
            if (tab == 3)
                dirs = dirFor(Kind.GTB).getAbsolutePath() + "\n" + dirFor(Kind.RTB).getAbsolutePath();
            folder.setText(getString(R.string.resource_folder, dirs));
            fromUrl.setOnClickListener(v -> showDownloadFromUrlDialog(tab));
        }
    }

    private class ResourceAdapter extends ArrayAdapter<Item> {
        ResourceAdapter(Context ctx, List<Item> items) {
            super(ctx, 0, items);
        }

        @NonNull
        @Override
        public View getView(int position, View convertView, @NonNull ViewGroup parent) {
            if (convertView == null)
                convertView = LayoutInflater.from(getContext())
                        .inflate(R.layout.resource_download_row, parent, false);
            final Item item = getItem(position);
            TextView title = convertView.findViewById(R.id.resource_title);
            TextView sub = convertView.findViewById(R.id.resource_sub);
            Button btn = convertView.findViewById(R.id.resource_download);
            title.setText(item.title);
            boolean inst = isInstalled(item);
            String subText = item.subtitle;
            if (inst && !item.builtin)
                subText = "✔ " + getString(R.string.resource_installed) + " · " + subText;
            sub.setText(subText);
            btn.setFocusable(false);
            if (item.builtin) {
                btn.setEnabled(false);
                btn.setText(R.string.resource_builtin);
                btn.setOnClickListener(null);
            } else if (item.url == null) {
                btn.setEnabled(false);
                btn.setText(R.string.resource_download);
                btn.setOnClickListener(null);
                sub.setText(getString(R.string.resource_abi_unsupported, Build.SUPPORTED_ABIS[0]));
            } else {
                btn.setEnabled(true);
                btn.setText(inst ? R.string.resource_redownload : R.string.resource_download);
                btn.setOnClickListener(v -> startDownload(item));
            }
            return convertView;
        }
    }

    // ------------------------------------------------------------------------
    // Item actions

    private void showItemMenu(Item item) {
        final List<String> labels = new ArrayList<>();
        final List<Runnable> actions = new ArrayList<>();
        boolean inst = isInstalled(item);
        if (!item.builtin && item.url != null) {
            labels.add(getString(inst ? R.string.resource_redownload : R.string.resource_download));
            actions.add(() -> startDownload(item));
        }
        if (inst && !item.builtin) {
            List<File> files = installedFiles(item);
            if (!files.isEmpty()) {
                File primary = files.get(0);
                switch (item.kind) {
                case ENGINE:
                    labels.add(getString(R.string.resource_use_engine));
                    actions.add(() -> useEngine(primary));
                    break;
                case BOOK:
                    labels.add(getString(R.string.resource_use_book));
                    actions.add(() -> useBook(primary));
                    break;
                case PGN:
                    labels.add(getString(R.string.resource_open_pgn));
                    actions.add(() -> openPgn(primary));
                    break;
                default:
                    break;
                }
            }
            labels.add(getString(R.string.resource_delete));
            actions.add(() -> deleteItem(item));
        }
        if (item.site != null) {
            labels.add(getString(R.string.resource_open_site));
            actions.add(() -> openSite(item.site));
        }
        if (labels.isEmpty())
            return;
        new AlertDialog.Builder(this)
                .setTitle(item.title)
                .setItems(labels.toArray(new String[0]), (d, which) -> actions.get(which).run())
                .show();
    }

    private void openSite(String url) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (Exception e) {
            DroidFishApp.toast(url, Toast.LENGTH_LONG);
        }
    }

    private void deleteItem(Item item) {
        for (File f : installedFiles(item))
            //noinspection ResultOfMethodCallIgnored
            f.delete();
        prefs().edit().remove(PREF_PREFIX + item.id).apply();
        if (item.kind == Kind.GTB || item.kind == Kind.RTB)
            resultData.putExtra(EXTRA_TB_CHANGED, true);
        DroidFishApp.toast(R.string.resource_deleted, Toast.LENGTH_SHORT);
        refreshLists();
    }

    private void useEngine(File exe) {
        prefs().edit().putString("engine", exe.getAbsolutePath()).apply();
        DroidFishApp.toast(getString(R.string.resource_engine_selected, exe.getName()), Toast.LENGTH_SHORT);
    }

    private void useBook(File book) {
        File bookDir = dirFor(Kind.BOOK);
        String name = book.getAbsolutePath();
        String prefix = bookDir.getAbsolutePath() + File.separator;
        if (name.startsWith(prefix))
            name = name.substring(prefix.length());
        prefs().edit().putString("bookFile", name).apply();
        DroidFishApp.toast(getString(R.string.resource_book_selected, book.getName()), Toast.LENGTH_SHORT);
    }

    private void openPgn(File pgn) {
        resultData.putExtra(EXTRA_LOAD_PGN, pgn.getAbsolutePath());
        setResult(RESULT_OK, resultData);
        finish();
    }

    // ------------------------------------------------------------------------
    // Download from arbitrary link

    private void showDownloadFromUrlDialog(int tab) {
        final EditText input = new EditText(this);
        input.setHint("https://");
        input.setSingleLine(true);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = Math.round(16 * getResources().getDisplayMetrics().density);
        box.setPadding(pad, pad / 2, pad, 0);
        TextView help = new TextView(this);
        help.setText(R.string.resource_from_url_help);
        box.addView(help);
        box.addView(input);
        new AlertDialog.Builder(this)
                .setTitle(R.string.resource_download_from_url)
                .setView(box)
                .setPositiveButton(R.string.resource_download, (d, w) -> {
                    String url = input.getText().toString().trim();
                    Item item = itemFromUrl(tab, url);
                    if (item == null)
                        DroidFishApp.toast(R.string.resource_invalid_url, Toast.LENGTH_SHORT);
                    else
                        startDownload(item);
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private Item itemFromUrl(int tab, String url) {
        if (!(url.startsWith("http://") || url.startsWith("https://")))
            return null;
        String path = Uri.parse(url).getLastPathSegment();
        if (path == null || path.isEmpty())
            return null;
        String lower = path.toLowerCase(Locale.US);
        Kind kind = kindForTab(tab);
        String[] exts;
        switch (kind) {
        case ENGINE: exts = null; break;
        case BOOK:   exts = new String[]{".bin", ".abk", ".ctg", ".ctb", ".cto"}; break;
        case PGN:    exts = new String[]{".pgn"}; break;
        default:     exts = new String[]{".rtbw", ".rtbz", ".gtb.cp4", ".gtb.cp1", ".gtb.cp2", ".gtb.cp3", ".gtb"}; break;
        }
        if (kind == Kind.RTB && (lower.contains(".gtb")))
            kind = Kind.GTB;
        Pack pack = Pack.NONE;
        String destName = path;
        if (lower.endsWith(".zip")) {
            pack = Pack.ZIP;
            if (kind == Kind.ENGINE)
                exts = new String[]{""};
        } else if (lower.endsWith(".tar.gz") || lower.endsWith(".tgz")) {
            pack = Pack.TAR_GZ;
            destName = path.replaceAll("(?i)\\.(tar\\.gz|tgz)$", "");
        } else if (lower.endsWith(".tar")) {
            pack = Pack.TAR;
            destName = path.replaceAll("(?i)\\.tar$", "");
        }
        if (kind == Kind.RTB && pack == Pack.NONE && lower.endsWith(".gtb.cp4"))
            kind = Kind.GTB;
        return new Item("url_" + Integer.toHexString(url.hashCode()), path, url, kind, pack, url,
                destName, exts, 0, 0, url, false);
    }

    // ------------------------------------------------------------------------
    // Storage permission

    private boolean hasStorageAccess() {
        if (Build.VERSION.SDK_INT >= 30)
            return Environment.isExternalStorageManager();
        if (Build.VERSION.SDK_INT >= 23)
            return checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                    == PackageManager.PERMISSION_GRANTED;
        return true;
    }

    private void requestStorageAccess(Runnable then) {
        if (Build.VERSION.SDK_INT >= 30) {
            new AlertDialog.Builder(this)
                    .setTitle(R.string.resource_downloads_title)
                    .setMessage(R.string.resource_no_storage)
                    .setPositiveButton(android.R.string.ok, (d, w) -> {
                        try {
                            Intent i = new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                                    Uri.parse("package:" + getPackageName()));
                            startActivity(i);
                        } catch (Exception e) {
                            startActivity(new Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION));
                        }
                    })
                    .setNegativeButton(R.string.cancel, null)
                    .show();
        } else if (Build.VERSION.SDK_INT >= 23) {
            pendingAfterPermission = then;
            requestPermissions(new String[]{Manifest.permission.WRITE_EXTERNAL_STORAGE},
                    PERM_REQUEST_STORAGE);
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions,
                                           @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == PERM_REQUEST_STORAGE) {
            Runnable r = pendingAfterPermission;
            pendingAfterPermission = null;
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                if (r != null)
                    r.run();
            } else {
                DroidFishApp.toast(R.string.resource_no_storage, Toast.LENGTH_LONG);
            }
        }
    }

    // ------------------------------------------------------------------------
    // Download

    private void startDownload(Item item) {
        if (item.url == null)
            return;
        if (!hasStorageAccess()) {
            requestStorageAccess(() -> startDownload(item));
            return;
        }
        if (item.approxSize >= LARGE_DOWNLOAD) {
            new AlertDialog.Builder(this)
                    .setTitle(item.title)
                    .setMessage(getString(R.string.resource_large_warning, formatSize(item.approxSize)))
                    .setPositiveButton(R.string.resource_download, (d, w) -> doDownload(item))
                    .setNegativeButton(R.string.cancel, null)
                    .show();
        } else {
            doDownload(item);
        }
    }

    private void doDownload(Item item) {
        File dir = dirFor(item.kind);
        if (!dir.exists() && !dir.mkdirs()) {
            DroidFishApp.toast(getString(R.string.resource_download_failed, dir.getAbsolutePath()),
                    Toast.LENGTH_LONG);
            return;
        }
        cancelled = false;
        final ProgressDialog pd = new ProgressDialog(this);
        pd.setTitle(item.title);
        pd.setMessage(getString(R.string.resource_downloading));
        pd.setProgressStyle(ProgressDialog.STYLE_HORIZONTAL);
        pd.setIndeterminate(true);
        pd.setProgressNumberFormat(null);
        pd.setMax(100);
        pd.setCancelable(false);
        pd.setButton(DialogInterface.BUTTON_NEGATIVE, getString(R.string.cancel),
                (d, w) -> cancelled = true);
        pd.show();

        executor.execute(() -> {
            try {
                List<File> produced = runDownload(item, dir, pd);
                if (produced.isEmpty())
                    throw new IOException(getString(R.string.resource_nothing_extracted));
                ui.post(() -> {
                    if (isFinishing())
                        return;
                    pd.dismiss();
                    storeInstalled(item, produced);
                    if (item.kind == Kind.GTB || item.kind == Kind.RTB)
                        resultData.putExtra(EXTRA_TB_CHANGED, true);
                    refreshLists();
                    onDownloadFinished(item, produced);
                });
            } catch (Exception e) {
                final String msg = cancelled ? getString(R.string.resource_cancelled)
                        : getString(R.string.resource_download_failed,
                                    e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage());
                ui.post(() -> {
                    if (isFinishing())
                        return;
                    pd.dismiss();
                    refreshLists();
                    DroidFishApp.toast(msg, Toast.LENGTH_LONG);
                });
            }
        });
    }

    private void onDownloadFinished(Item item, List<File> produced) {
        File primary = produced.get(0);
        AlertDialog.Builder b = new AlertDialog.Builder(this).setTitle(R.string.resource_download_ok);
        switch (item.kind) {
        case ENGINE:
            b.setMessage(getString(R.string.resource_saved_to, primary.getAbsolutePath()))
             .setPositiveButton(R.string.resource_use_engine, (d, w) -> useEngine(primary))
             .setNegativeButton(R.string.resource_later, null);
            break;
        case BOOK: {
            File book = primary;
            for (File f : produced) {
                String n = f.getName().toLowerCase(Locale.US);
                if (n.endsWith(".ctg") || n.endsWith(".bin") || n.endsWith(".abk")) {
                    book = f;
                    break;
                }
            }
            final File useFile = book;
            b.setMessage(getString(R.string.resource_saved_to, useFile.getAbsolutePath()))
             .setPositiveButton(R.string.resource_use_book, (d, w) -> useBook(useFile))
             .setNegativeButton(R.string.resource_later, null);
            break;
        }
        case PGN:
            b.setMessage(getString(R.string.resource_saved_to, primary.getAbsolutePath()))
             .setPositiveButton(R.string.resource_open_pgn, (d, w) -> openPgn(primary))
             .setNegativeButton(R.string.resource_later, null);
            break;
        default:
            b.setMessage(getString(R.string.resource_tb_ready, produced.size(),
                                   dirFor(item.kind).getAbsolutePath()))
             .setPositiveButton(android.R.string.ok, null);
            break;
        }
        b.show();
    }

    /** Perform the download on a background thread. Returns produced files, primary first. */
    private List<File> runDownload(Item item, File dir, ProgressDialog pd) throws IOException {
        List<File> produced = new ArrayList<>();
        switch (item.pack) {
        case NONE: {
            File dest = new File(dir, item.destName);
            downloadFile(item.url, dest, pd, null);
            if (item.kind == Kind.ENGINE)
                //noinspection ResultOfMethodCallIgnored
                dest.setExecutable(true, false);
            produced.add(dest);
            break;
        }
        case ZIP: {
            HttpURLConnection conn = open(item.url);
            try (InputStream in = new ProgressInputStream(conn.getInputStream(),
                                                          conn.getContentLength(), pd, null);
                 ZipInputStream zin = new ZipInputStream(in)) {
                ZipEntry e;
                while ((e = zin.getNextEntry()) != null) {
                    if (e.isDirectory())
                        continue;
                    String name = new File(e.getName()).getName();
                    if (!acceptName(name, item.exts))
                        continue;
                    File dest = new File(dir, name);
                    writeStream(zin, dest);
                    if (item.kind == Kind.ENGINE)
                        //noinspection ResultOfMethodCallIgnored
                        dest.setExecutable(true, false);
                    produced.add(dest);
                }
            } finally {
                conn.disconnect();
            }
            sortPrimaryFirst(produced);
            break;
        }
        case TAR:
        case TAR_GZ: {
            HttpURLConnection conn = open(item.url);
            try (InputStream raw = new ProgressInputStream(conn.getInputStream(),
                                                           conn.getContentLength(), pd, null)) {
                InputStream in = item.pack == Pack.TAR_GZ ? new GZIPInputStream(raw, 65536) : raw;
                File dest = new File(dir, item.destName);
                if (extractEngineFromTar(in, dest)) {
                    //noinspection ResultOfMethodCallIgnored
                    dest.setExecutable(true, false);
                    produced.add(dest);
                }
            } finally {
                conn.disconnect();
            }
            break;
        }
        case LISTING: {
            List<String> names = fetchListing(item);
            if (names.isEmpty())
                throw new IOException("empty listing");
            for (int i = 0; i < names.size(); i++) {
                if (cancelled)
                    throw new IOException("cancelled");
                String name = names.get(i);
                File dest = new File(dir, name);
                final String fileInfo = getString(R.string.resource_files_progress, i + 1, names.size())
                        + "\n" + name;
                if (!(dest.exists() && dest.length() > 0))
                    downloadFile(item.url + name, dest, pd, fileInfo);
                produced.add(dest);
            }
            break;
        }
        }
        return produced;
    }

    /** Put the most useful file first (main book file / pgn). */
    private static void sortPrimaryFirst(List<File> files) {
        String[] pref = {".ctg", ".abk", ".bin", ".pgn"};
        for (String ext : pref) {
            for (int i = 0; i < files.size(); i++) {
                if (files.get(i).getName().toLowerCase(Locale.US).endsWith(ext)) {
                    File f = files.remove(i);
                    files.add(0, f);
                    return;
                }
            }
        }
    }

    private static boolean acceptName(String name, String[] exts) {
        if (exts == null)
            return true;
        String lower = name.toLowerCase(Locale.US);
        for (String ext : exts) {
            if (ext.isEmpty()) {
                if (!lower.contains("."))
                    return true;
            } else if (lower.endsWith(ext)) {
                return true;
            }
        }
        return false;
    }

    /** Parse an HTTP directory index and return the matching file names. */
    private List<String> fetchListing(Item item) throws IOException {
        HttpURLConnection conn = open(item.url);
        String html;
        try (InputStream in = conn.getInputStream()) {
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[16384];
            int n;
            while ((n = in.read(buf)) > 0)
                bos.write(buf, 0, n);
            html = bos.toString("UTF-8");
        } finally {
            conn.disconnect();
        }
        Set<String> names = new LinkedHashSet<>();
        Matcher m = Pattern.compile("href=\"([^\"/?]+)\"").matcher(html);
        while (m.find()) {
            String name = Uri.decode(m.group(1));
            if (!acceptName(name, item.exts))
                continue;
            if (item.maxPieces > 0 && pieceCount(name) > item.maxPieces)
                continue;
            names.add(name);
        }
        return new ArrayList<>(names);
    }

    /** Number of pieces in a tablebase file name, e.g. KQvKR.rtbw -> 4, kqkr.gtb.cp4 -> 4. */
    private static int pieceCount(String fileName) {
        int dot = fileName.indexOf('.');
        String base = dot >= 0 ? fileName.substring(0, dot) : fileName;
        int cnt = 0;
        for (int i = 0; i < base.length(); i++) {
            char c = Character.toLowerCase(base.charAt(i));
            if ("kqrbnp".indexOf(c) >= 0)
                cnt++;
        }
        return cnt;
    }

    private HttpURLConnection open(String urlStr) throws IOException {
        String current = urlStr;
        for (int redirects = 0; redirects < 8; redirects++) {
            if (cancelled)
                throw new IOException("cancelled");
            HttpURLConnection conn = (HttpURLConnection) new URL(current).openConnection();
            conn.setConnectTimeout(20000);
            conn.setReadTimeout(60000);
            conn.setInstanceFollowRedirects(false);
            conn.setRequestProperty("User-Agent", "DroidFish/" + org.petero.droidfish.BuildConfig.VERSION_NAME);
            int code = conn.getResponseCode();
            if (code >= 300 && code < 400) {
                String loc = conn.getHeaderField("Location");
                conn.disconnect();
                if (loc == null)
                    throw new IOException("HTTP " + code);
                current = new URL(new URL(current), loc).toString();
                continue;
            }
            if (code != HttpURLConnection.HTTP_OK) {
                conn.disconnect();
                throw new IOException("HTTP " + code);
            }
            return conn;
        }
        throw new IOException("Too many redirects");
    }

    private void downloadFile(String url, File dest, ProgressDialog pd, String info) throws IOException {
        HttpURLConnection conn = open(url);
        try (InputStream in = new ProgressInputStream(conn.getInputStream(),
                                                      conn.getContentLength(), pd, info)) {
            writeStream(in, dest);
        } finally {
            conn.disconnect();
        }
    }

    /** Write stream to dest via a temporary file, so that partial files are never left behind. */
    private void writeStream(InputStream in, File dest) throws IOException {
        File tmp = new File(dest.getAbsolutePath() + ".part");
        boolean ok = false;
        try (OutputStream out = new FileOutputStream(tmp)) {
            byte[] buf = new byte[65536];
            int n;
            while ((n = in.read(buf)) > 0) {
                if (cancelled)
                    throw new IOException("cancelled");
                out.write(buf, 0, n);
            }
            ok = true;
        } finally {
            if (!ok)
                //noinspection ResultOfMethodCallIgnored
                tmp.delete();
        }
        if (dest.exists() && !dest.delete())
            throw new IOException("Cannot replace " + dest.getName());
        if (!tmp.renameTo(dest))
            throw new IOException("rename failed");
    }

    /** Read a tar stream and extract the engine executable to dest. */
    private boolean extractEngineFromTar(InputStream in, File dest) throws IOException {
        byte[] header = new byte[512];
        String longName = null;
        boolean found = false;
        while (true) {
            if (!readFully(in, header))
                break;
            boolean allZero = true;
            for (byte b : header)
                if (b != 0) { allZero = false; break; }
            if (allZero)
                break;
            String name = cString(header, 0, 100);
            String prefix = cString(header, 345, 155);
            if (!prefix.isEmpty() && header[257] == 'u')
                name = prefix + "/" + name;
            long size = parseOctal(header, 124, 12);
            char type = (char) header[156];
            if (longName != null) {
                name = longName;
                longName = null;
            }
            long padded = (size + 511) & ~511L;
            if (type == 'L') {
                byte[] nb = new byte[(int) padded];
                if (!readFully(in, nb))
                    break;
                longName = cString(nb, 0, (int) size);
                continue;
            }
            String base = new File(name).getName();
            boolean regular = type == '0' || type == 0;
            boolean candidate = regular && !found && size > 512 * 1024 &&
                    base.toLowerCase(Locale.US).startsWith("stockfish") && !base.contains(".");
            if (candidate) {
                InputStream limited = new LimitedInputStream(in, size);
                writeStream(limited, dest);
                skipFully(in, padded - size);
                found = true;
                // Remaining entries are sources and documentation, not needed.
                break;
            } else {
                skipFully(in, padded);
            }
        }
        return found;
    }

    private static boolean readFully(InputStream in, byte[] buf) throws IOException {
        int off = 0;
        while (off < buf.length) {
            int n = in.read(buf, off, buf.length - off);
            if (n < 0)
                return false;
            off += n;
        }
        return true;
    }

    private static void skipFully(InputStream in, long n) throws IOException {
        byte[] buf = new byte[8192];
        while (n > 0) {
            int r = in.read(buf, 0, (int) Math.min(buf.length, n));
            if (r < 0)
                throw new IOException("Unexpected end of archive");
            n -= r;
        }
    }

    private static String cString(byte[] b, int off, int len) {
        int end = off;
        while (end < off + len && end < b.length && b[end] != 0)
            end++;
        try {
            return new String(b, off, end - off, "UTF-8").trim();
        } catch (java.io.UnsupportedEncodingException e) {
            return "";
        }
    }

    private static long parseOctal(byte[] b, int off, int len) {
        long v = 0;
        boolean started = false;
        for (int i = off; i < off + len; i++) {
            byte c = b[i];
            if (c >= '0' && c <= '7') {
                v = v * 8 + (c - '0');
                started = true;
            } else if (started || (c != ' ' && c != 0)) {
                break;
            }
        }
        return v;
    }

    private static String formatSize(long bytes) {
        if (bytes >= 1024L * 1024 * 1024)
            return String.format(Locale.US, "%.1f GB", bytes / (1024.0 * 1024 * 1024));
        if (bytes >= 1024L * 1024)
            return String.format(Locale.US, "%.0f MB", bytes / (1024.0 * 1024));
        if (bytes >= 1024L)
            return String.format(Locale.US, "%.0f KB", bytes / 1024.0);
        return bytes + " B";
    }

    /** Input stream that reports download progress and supports cancellation. */
    private class ProgressInputStream extends FilterInputStream {
        private final long total;
        private final ProgressDialog pd;
        private final String info;
        private long done = 0;
        private long lastUpdate = 0;

        ProgressInputStream(InputStream in, long total, ProgressDialog pd, String info) {
            super(in);
            this.total = total;
            this.pd = pd;
            this.info = info;
            if (info != null)
                ui.post(() -> pd.setMessage(info));
            if (total > 0)
                ui.post(() -> {
                    pd.setIndeterminate(false);
                    pd.setProgress(0);
                });
        }

        @Override
        public int read() throws IOException {
            if (cancelled)
                throw new IOException("cancelled");
            int r = super.read();
            if (r >= 0)
                count(1);
            return r;
        }

        @Override
        public int read(@NonNull byte[] b, int off, int len) throws IOException {
            if (cancelled)
                throw new IOException("cancelled");
            int r = super.read(b, off, len);
            if (r > 0)
                count(r);
            return r;
        }

        private void count(int n) {
            done += n;
            long now = System.currentTimeMillis();
            if (now - lastUpdate < 150)
                return;
            lastUpdate = now;
            final long d = done;
            final String base = info != null ? info : getString(R.string.resource_downloading);
            if (total > 0) {
                final int pct = (int) (d * 100 / total);
                ui.post(() -> {
                    pd.setProgress(pct);
                    pd.setMessage(base + "\n" + formatSize(d) + " / " + formatSize(total));
                });
            } else {
                ui.post(() -> pd.setMessage(base + "\n" + formatSize(d)));
            }
        }
    }

    /** Input stream limited to a fixed number of bytes from an underlying stream. */
    private static class LimitedInputStream extends FilterInputStream {
        private long left;

        LimitedInputStream(InputStream in, long size) {
            super(in);
            left = size;
        }

        @Override
        public int read() throws IOException {
            if (left <= 0)
                return -1;
            int r = super.read();
            if (r >= 0)
                left--;
            return r;
        }

        @Override
        public int read(@NonNull byte[] b, int off, int len) throws IOException {
            if (left <= 0)
                return -1;
            int r = super.read(b, off, (int) Math.min(len, left));
            if (r > 0)
                left -= r;
            return r;
        }

        @Override
        public void close() {
            // Do not close the underlying tar stream.
        }
    }
}
