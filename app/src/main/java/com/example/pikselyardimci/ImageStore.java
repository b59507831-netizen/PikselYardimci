package com.example.pikselyardimci;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;

import java.io.File;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

public class ImageStore {

    private static int counter = 0;

    public static File dir(Context c) {
        File d = new File(c.getFilesDir(), "images");
        if (!d.exists()) d.mkdirs();
        return d;
    }

    public static List<File> list(Context c) {
        File[] fs = dir(c).listFiles();
        List<File> out = new ArrayList<>();
        if (fs == null) return out;
        Arrays.sort(fs, new Comparator<File>() {
            @Override
            public int compare(File a, File b) {
                return a.getName().compareTo(b.getName());
            }
        });
        for (File f : fs) {
            if (f.getName().endsWith(".png")) out.add(f);
        }
        return out;
    }

    public static Bitmap load(File f) {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inScaled = false;
        return BitmapFactory.decodeFile(f.getAbsolutePath(), o);
    }

    public static File save(Context c, Bitmap b) throws Exception {
        File f = new File(dir(c), System.currentTimeMillis() + "_" + (counter++) + ".png");
        FileOutputStream os = new FileOutputStream(f);
        try {
            b.compress(Bitmap.CompressFormat.PNG, 100, os);
        } finally {
            os.close();
        }
        return f;
    }
}
