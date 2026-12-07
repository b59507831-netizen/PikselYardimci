package com.example.pikselyardimci;

import android.content.Context;
import android.content.SharedPreferences;

public class PaletteStore {

    // Sıra: 1. satır (6 renk, 2.-7. sütun), 2. satır (7), 3. satır (7), 4. satır (6, 1.-6. sütun),
    // en son ayraçtan sonraki alt sıra (7 renk)
    public static final int[] DEFAULT = {
        // Satır 1 (1. sütun gökkuşağı simgesi, renk değil)
        0xFF000000, 0xFFFFFFFF, 0xFFE1061E, 0xFFFFA24B, 0xFFFFD500, 0xFF2DFF00,
        // Satır 2
        0xFF00E676, 0xFF5B9BE8, 0xFFC25BC8, 0xFFFF69B4, 0xFF5E4024, 0xFFE31E28, 0xFFFF7A00,
        // Satır 3
        0xFFF5D130, 0xFF2ECC71, 0xFF2F7BE0, 0xFF8E3CAF, 0xFF9C6B3C, 0xFFFA6450, 0xFFFFBB70,
        // Satır 4 (7. sütun damlalık simgesi, renk değil)
        0xFFF8F078, 0xFF90EE9A, 0xFF9DC1F2, 0xFFDF8FDF, 0xFFFFC0CB, 0xFFC9A98A,
        // Alt sıra (ayraçtan sonra, senin eklediğin 7 renk)
        0xFF6CF5DC, 0xFF2FD6F7, 0xFF8A4AC8, 0xFFB05CFF, 0xFF1E2430, 0xFF6D7F96, 0xFF9AAECB
    };

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences("palette", Context.MODE_PRIVATE);
    }

    public static int[] get(Context c) {
        SharedPreferences s = sp(c);
        int[] p = new int[DEFAULT.length];
        for (int i = 0; i < p.length; i++) {
            p[i] = s.getInt("c" + i, DEFAULT[i]);
        }
        return p;
    }

    public static void set(Context c, int index, int color) {
        sp(c).edit().putInt("c" + index, color | 0xFF000000).apply();
    }

    public static void reset(Context c) {
        sp(c).edit().clear().apply();
    }

    public static String label(int i) {
        if (i < 6) return "Satır 1 · Sütun " + (i + 2);
        if (i < 13) return "Satır 2 · Sütun " + (i - 6 + 1);
        if (i < 20) return "Satır 3 · Sütun " + (i - 13 + 1);
        if (i < 26) return "Satır 4 · Sütun " + (i - 20 + 1);
        return "Alt sıra · Sütun " + (i - 26 + 1);
    }
}
