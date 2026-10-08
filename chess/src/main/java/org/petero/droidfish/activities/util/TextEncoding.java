/*
    DroidFish - An Android chess program.
    Copyright (C) 2011-2026  Peter Österlund

    This program is free software: you can redistribute it and/or modify
    it under the terms of the GNU General Public License as published by
    the Free Software Foundation, either version 3 of the License, or
    (at your option) any later version.
*/

package org.petero.droidfish.activities.util;

import java.nio.ByteBuffer;
import java.nio.charset.Charset;
import java.nio.charset.CharsetDecoder;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;

/** Detect encoding of PGN/FEN text bytes and decode to a Java String.
 *  Handles UTF-8 (with or without BOM), UTF-16 LE/BE, and Windows-1252/ISO-8859-1. */
public final class TextEncoding {
    private TextEncoding() {}

    public static String decode(byte[] data) {
        if (data == null)
            return "";
        return decode(data, 0, data.length);
    }

    public static String decode(byte[] data, int off, int len) {
        if (data == null || len <= 0)
            return "";
        if (off < 0 || off + len > data.length)
            throw new IllegalArgumentException("bad range");

        // UTF-16 BOM
        if (len >= 2) {
            int b0 = data[off] & 0xff;
            int b1 = data[off + 1] & 0xff;
            if (b0 == 0xFE && b1 == 0xFF)
                return new String(data, off, len, Charset.forName("UTF-16BE"));
            if (b0 == 0xFF && b1 == 0xFE)
                return new String(data, off, len, Charset.forName("UTF-16LE"));
        }

        int start = off;
        int n = len;
        // UTF-8 BOM
        if (n >= 3
                && (data[off] & 0xff) == 0xEF
                && (data[off + 1] & 0xff) == 0xBB
                && (data[off + 2] & 0xff) == 0xBF) {
            start += 3;
            n -= 3;
        }

        // Prefer strict UTF-8
        try {
            CharsetDecoder dec = StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT);
            return dec.decode(ByteBuffer.wrap(data, start, n)).toString();
        } catch (Exception ignore) {
        }

        // Windows-1252 covers Latin-1 plus typical chess-site punctuation
        try {
            return new String(data, start, n, "Windows-1252");
        } catch (Exception ignore) {
            return new String(data, start, n, StandardCharsets.ISO_8859_1);
        }
    }
}
