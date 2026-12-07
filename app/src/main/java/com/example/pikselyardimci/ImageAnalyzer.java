package com.example.pikselyardimci;

import android.graphics.Bitmap;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

public class ImageAnalyzer {

    // Palete "yeterince yakın" sayılma eşiği (ağırlıklı renk farkı karesi)
    private static final int PAL_THRESHOLD = 9000;
    // Özel renkleri birleştirme eşiği
    private static final int CUSTOM_MERGE = 1800;

    public static class Entry {
        public int color;        // ARGB
        public int paletteIndex; // -1 ise özel renk (palette yok)
        public int count;
    }

    public static class Result {
        public int size;
        public int[] cellEntry;  // her piksel için Entry indeksi, -1 = şeffaf
        public int[] cellColor;  // gösterilecek renk
        public List<Entry> entries = new ArrayList<>();
        public int transparent;
    }

    private static int dist(int a, int b) {
        int dr = ((a >> 16) & 255) - ((b >> 16) & 255);
        int dg = ((a >> 8) & 255) - ((b >> 8) & 255);
        int db = (a & 255) - (b & 255);
        return 2 * dr * dr + 4 * dg * dg + 3 * db * db;
    }

    public static Result analyze(Bitmap src, int[] palette, int forceSize, boolean allowCustom) {
        int size = forceSize;
        if (size != 16 && size != 32) {
            size = Math.max(src.getWidth(), src.getHeight()) <= 16 ? 16 : 32;
        }
        Bitmap bmp = src;
        if (src.getWidth() != size || src.getHeight() != size) {
            boolean smooth = src.getWidth() > size * 2 || src.getHeight() > size * 2;
            bmp = Bitmap.createScaledBitmap(src, size, size, smooth);
        }
        int total = size * size;
        int[] px = new int[total];
        bmp.getPixels(px, 0, size, 0, 0, size, size);

        Result res = new Result();
        res.size = size;
        res.cellEntry = new int[total];
        res.cellColor = new int[total];

        final List<Entry> raw = new ArrayList<>();
        int[] palMap = new int[palette.length];
        Arrays.fill(palMap, -1);
        int[] rawIdx = new int[total];

        for (int i = 0; i < total; i++) {
            int p = px[i];
            if (((p >>> 24) & 255) < 128) {
                rawIdx[i] = -1;
                res.transparent++;
                continue;
            }
            int rgb = p | 0xFF000000;
            int best = 0;
            int bd = Integer.MAX_VALUE;
            for (int k = 0; k < palette.length; k++) {
                int d = dist(rgb, palette[k]);
                if (d < bd) {
                    bd = d;
                    best = k;
                }
            }
            int ei;
            if (!allowCustom || bd <= PAL_THRESHOLD) {
                if (palMap[best] < 0) {
                    Entry e = new Entry();
                    e.color = palette[best];
                    e.paletteIndex = best;
                    palMap[best] = raw.size();
                    raw.add(e);
                }
                ei = palMap[best];
            } else {
                ei = -1;
                for (int j = 0; j < raw.size(); j++) {
                    Entry e = raw.get(j);
                    if (e.paletteIndex < 0 && dist(rgb, e.color) <= CUSTOM_MERGE) {
                        ei = j;
                        break;
                    }
                }
                if (ei < 0) {
                    Entry e = new Entry();
                    e.color = rgb;
                    e.paletteIndex = -1;
                    raw.add(e);
                    ei = raw.size() - 1;
                }
            }
            raw.get(ei).count++;
            rawIdx[i] = ei;
        }

        // Çok kullanılandan aza doğru sırala
        int n = raw.size();
        Integer[] order = new Integer[n];
        for (int i = 0; i < n; i++) order[i] = i;
        Arrays.sort(order, new Comparator<Integer>() {
            @Override
            public int compare(Integer a, Integer b) {
                return raw.get(b).count - raw.get(a).count;
            }
        });
        int[] newIndex = new int[n];
        for (int k = 0; k < n; k++) {
            newIndex[order[k]] = k;
            res.entries.add(raw.get(order[k]));
        }
        for (int i = 0; i < total; i++) {
            if (rawIdx[i] < 0) {
                res.cellEntry[i] = -1;
                res.cellColor[i] = 0;
            } else {
                int ni = newIndex[rawIdx[i]];
                res.cellEntry[i] = ni;
                res.cellColor[i] = res.entries.get(ni).color;
            }
        }
        return res;
    }
}
