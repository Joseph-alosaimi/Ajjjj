/*
    DroidFish - An Android chess program.
    Copyright (C) 2011-2026  Peter Österlund

    This program is free software: you can redistribute it and/or modify
    it under the terms of the GNU General Public License as published by
    the Free Software Foundation, either version 3 of the License, or
    (at your option) any later version.
*/

package org.petero.droidfish.activities;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.SharedPreferences.Editor;
import android.net.Uri;
import android.preference.PreferenceManager;

import org.json.JSONArray;
import org.json.JSONObject;
import org.petero.droidfish.BuildConfig;
import org.petero.droidfish.FileUtil;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;

/** Export / restore SharedPreferences as a JSON document via SAF URIs. */
public final class SettingsBackup {
    private SettingsBackup() {}

    /** e.g. 2026-10-01م (droidfish settings) نسخة احتياطية.json */
    public static String suggestedFileName() {
        java.text.SimpleDateFormat fmt = new java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US);
        return fmt.format(new java.util.Date()) + "م (droidfish settings) نسخة احتياطية.json";
    }

    public static void exportSettings(Context ctx, Uri uri) throws Exception {
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(ctx);
        JSONObject root = new JSONObject();
        root.put("app", "DroidFish");
        root.put("version", BuildConfig.VERSION_CODE);
        JSONObject data = new JSONObject();
        Map<String, ?> all = prefs.getAll();
        for (Map.Entry<String, ?> e : all.entrySet()) {
            Object v = e.getValue();
            if (v == null)
                continue;
            if (v instanceof Set) {
                JSONArray arr = new JSONArray();
                for (Object o : (Set<?>) v)
                    arr.put(String.valueOf(o));
                JSONObject wrap = new JSONObject();
                wrap.put("_set", arr);
                data.put(e.getKey(), wrap);
            } else if (v instanceof Float) {
                data.put(e.getKey(), ((Float) v).doubleValue());
            } else {
                data.put(e.getKey(), v);
            }
        }
        root.put("prefs", data);
        OutputStream os = ctx.getContentResolver().openOutputStream(uri, "wt");
        if (os == null)
            throw new IOException("Cannot open output stream");
        try (OutputStreamWriter w = new OutputStreamWriter(os, "UTF-8")) {
            w.write(root.toString(2));
        }
    }

    /** Apply bundled default_settings.json once on a fresh install. */
    public static void applyBundledDefaultsIfNeeded(Context ctx) {
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(ctx);
        if (prefs.getBoolean("bundledDefaultsApplied", false))
            return;
        try (InputStream is = ctx.getAssets().open("default_settings.json")) {
            String json = FileUtil.readFromStream(is);
            if (json == null)
                return;
            importFromJson(ctx, json, true);
            prefs.edit().putBoolean("bundledDefaultsApplied", true).apply();
        } catch (Exception ignore) {
        }
    }

    /** Restore preferences from JSON. Returns number of keys written. */
    public static int importSettings(Context ctx, Uri uri) throws Exception {
        String json;
        try (InputStream is = ctx.getContentResolver().openInputStream(uri)) {
            if (is == null)
                throw new IOException("Cannot open input stream");
            json = FileUtil.readFromStream(is);
        }
        if (json == null || json.trim().isEmpty())
            throw new IOException("Empty backup file");
        return importFromJson(ctx, json, true);
    }

    private static int importFromJson(Context ctx, String json, boolean overwrite) throws Exception {
        JSONObject root = new JSONObject(json);
        JSONObject data = root.has("prefs") ? root.getJSONObject("prefs") : root;
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(ctx);
        Map<String, ?> existing = prefs.getAll();
        Editor ed = prefs.edit();
        Iterator<String> keys = data.keys();
        int n = 0;
        while (keys.hasNext()) {
            String k = keys.next();
            if (!overwrite && existing.containsKey(k))
                continue;
            Object v = data.get(k);
            if (v == null || v == JSONObject.NULL) {
                ed.remove(k);
                n++;
                continue;
            }
            if (v instanceof JSONObject && ((JSONObject) v).has("_set")) {
                JSONArray arr = ((JSONObject) v).getJSONArray("_set");
                Set<String> set = new HashSet<>();
                for (int i = 0; i < arr.length(); i++)
                    set.add(arr.getString(i));
                ed.putStringSet(k, set);
            } else if (v instanceof Boolean) {
                ed.putBoolean(k, (Boolean) v);
            } else if (v instanceof Number) {
                Number num = (Number) v;
                Object prev = existing.get(k);
                if (prev instanceof Long)
                    ed.putLong(k, num.longValue());
                else if (prev instanceof Float)
                    ed.putFloat(k, num.floatValue());
                else if (prev instanceof Integer)
                    ed.putInt(k, num.intValue());
                else if (num instanceof Double || num instanceof Float)
                    ed.putFloat(k, num.floatValue());
                else if (num.longValue() > Integer.MAX_VALUE || num.longValue() < Integer.MIN_VALUE)
                    ed.putLong(k, num.longValue());
                else
                    ed.putInt(k, num.intValue());
            } else {
                ed.putString(k, String.valueOf(v));
            }
            n++;
        }
        ed.apply();
        return n;
    }
}
