package com.example.pikselyardimci;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

public class MainActivity extends Activity {

    private static final int REQ_PICK = 1;
    private static final int REQ_OVERLAY = 2;

    private LinearLayout listBox;

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    private Button btn(String s, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(s);
        b.setAllCaps(false);
        b.setOnClickListener(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(8);
        b.setLayoutParams(lp);
        return b;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ScrollView sv = new ScrollView(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16), dp(32), dp(16), dp(24));

        TextView title = new TextView(this);
        title.setText("Piksel Yardımcı");
        title.setTextSize(24);
        title.setTextColor(0xFF222222);
        root.addView(title);

        TextView info = new TextView(this);
        info.setText("1) Resim ekle (16x16 veya 32x32)\n2) Yüzen simgeyi başlat\n3) Oyuna geç, simgeye dokun, resmi seç.\nRenklerin palette nerede olduğunu gösterir.");
        info.setTextSize(14);
        info.setPadding(0, dp(8), 0, dp(8));
        root.addView(info);

        root.addView(btn("Resim ekle (galeriden)", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent i = new Intent(Intent.ACTION_GET_CONTENT);
                i.setType("image/*");
                i.addCategory(Intent.CATEGORY_OPENABLE);
                i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
                startActivityForResult(i, REQ_PICK);
            }
        }));
        root.addView(btn("Yüzen simgeyi başlat", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startOverlay();
            }
        }));
        root.addView(btn("Yüzen simgeyi durdur", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                stopService(new Intent(MainActivity.this, OverlayService.class));
            }
        }));
        root.addView(btn("Paleti düzenle", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showPaletteDialog();
            }
        }));

        TextView t2 = new TextView(this);
        t2.setText("Yüklenen resimler");
        t2.setTextSize(18);
        t2.setTextColor(0xFF222222);
        t2.setPadding(0, dp(20), 0, dp(4));
        root.addView(t2);

        listBox = new LinearLayout(this);
        listBox.setOrientation(LinearLayout.VERTICAL);
        root.addView(listBox);

        sv.addView(root);
        setContentView(sv);
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshList();
    }

    private void startOverlay() {
        if (Build.VERSION.SDK_INT >= 23 && !Settings.canDrawOverlays(this)) {
            Toast.makeText(this, "Önce \"diğer uygulamaların üzerinde göster\" iznini aç", Toast.LENGTH_LONG).show();
            Intent i = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:" + getPackageName()));
            startActivityForResult(i, REQ_OVERLAY);
            return;
        }
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 3);
        }
        Intent s = new Intent(this, OverlayService.class);
        if (Build.VERSION.SDK_INT >= 26) {
            startForegroundService(s);
        } else {
            startService(s);
        }
        Toast.makeText(this, "Yüzen simge başladı. Oyuna geçebilirsin.", Toast.LENGTH_LONG).show();
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == REQ_PICK && res == RESULT_OK && data != null) {
            List<Uri> uris = new ArrayList<>();
            ClipData cd = data.getClipData();
            if (cd != null) {
                for (int i = 0; i < cd.getItemCount(); i++) uris.add(cd.getItemAt(i).getUri());
            } else if (data.getData() != null) {
                uris.add(data.getData());
            }
            int ok = 0;
            for (Uri u : uris) {
                try {
                    Bitmap b = decode(u);
                    if (b != null) {
                        ImageStore.save(this, b);
                        ok++;
                    }
                } catch (Exception e) {
                    // bu resmi atla
                }
            }
            Toast.makeText(this, ok + " resim eklendi", Toast.LENGTH_SHORT).show();
            refreshList();
        }
    }

    private Bitmap decode(Uri u) throws Exception {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        InputStream in = getContentResolver().openInputStream(u);
        if (in == null) return null;
        BitmapFactory.decodeStream(in, null, o);
        in.close();
        int s = 1;
        while (Math.max(o.outWidth, o.outHeight) / s > 1024) s *= 2;
        BitmapFactory.Options o2 = new BitmapFactory.Options();
        o2.inSampleSize = s;
        o2.inScaled = false;
        in = getContentResolver().openInputStream(u);
        if (in == null) return null;
        Bitmap b = BitmapFactory.decodeStream(in, null, o2);
        in.close();
        return b;
    }

    private void refreshList() {
        listBox.removeAllViews();
        List<File> files = ImageStore.list(this);
        if (files.isEmpty()) {
            TextView t = new TextView(this);
            t.setText("Henüz resim yok.");
            listBox.addView(t);
            return;
        }
        int num = 1;
        for (final File f : files) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, dp(6), 0, dp(6));

            ImageView iv = new ImageView(this);
            Bitmap b = ImageStore.load(f);
            if (b != null) {
                BitmapDrawable bd = new BitmapDrawable(getResources(), b);
                bd.setFilterBitmap(false);
                iv.setImageDrawable(bd);
                iv.setBackgroundColor(0xFFDDDDDD);
            }
            iv.setLayoutParams(new LinearLayout.LayoutParams(dp(64), dp(64)));
            row.addView(iv);

            TextView name = new TextView(this);
            String dim = (b != null) ? (b.getWidth() + "x" + b.getHeight()) : "?";
            name.setText("Resim " + num + "  (" + dim + ")");
            name.setPadding(dp(12), 0, dp(12), 0);
            LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            name.setLayoutParams(nlp);
            row.addView(name);

            Button del = new Button(this);
            del.setText("Sil");
            del.setAllCaps(false);
            del.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    f.delete();
                    refreshList();
                }
            });
            row.addView(del);

            listBox.addView(row);
            num++;
        }
    }

    private void showPaletteDialog() {
        final int[] pal = PaletteStore.get(this);
        ScrollView sv = new ScrollView(this);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(12), dp(8), dp(12), dp(8));

        final AlertDialog.Builder builder = new AlertDialog.Builder(this);
        final AlertDialog[] holder = new AlertDialog[1];

        for (int i = 0; i < pal.length; i++) {
            final int idx = i;
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, dp(5), 0, dp(5));

            View sw = new View(this);
            GradientDrawable gd = new GradientDrawable();
            gd.setColor(pal[i]);
            gd.setStroke(dp(1), 0xFF888888);
            sw.setBackground(gd);
            sw.setLayoutParams(new LinearLayout.LayoutParams(dp(32), dp(32)));
            row.addView(sw);

            TextView tv = new TextView(this);
            tv.setText(PaletteStore.label(i) + "   " + String.format("#%06X", pal[i] & 0xFFFFFF));
            tv.setPadding(dp(10), 0, 0, 0);
            row.addView(tv);

            row.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (holder[0] != null) holder[0].dismiss();
                    editColor(idx);
                }
            });
            box.addView(row);
        }
        sv.addView(box);

        builder.setTitle("Palet (rengi değiştirmek için dokun)");
        builder.setView(sv);
        builder.setPositiveButton("Kapat", null);
        builder.setNeutralButton("Varsayılana dön", new DialogInterface.OnClickListener() {
            @Override
            public void onClick(DialogInterface d, int w) {
                PaletteStore.reset(MainActivity.this);
                Toast.makeText(MainActivity.this, "Palet sıfırlandı", Toast.LENGTH_SHORT).show();
            }
        });
        holder[0] = builder.show();
    }

    private void editColor(final int idx) {
        final EditText et = new EditText(this);
        et.setText(String.format("#%06X", PaletteStore.get(this)[idx] & 0xFFFFFF));
        new AlertDialog.Builder(this)
                .setTitle(PaletteStore.label(idx) + " - HEX renk")
                .setView(et)
                .setPositiveButton("Kaydet", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int w) {
                        String s = et.getText().toString().trim();
                        if (!s.startsWith("#")) s = "#" + s;
                        try {
                            PaletteStore.set(MainActivity.this, idx, Color.parseColor(s));
                        } catch (Exception e) {
                            Toast.makeText(MainActivity.this, "Geçersiz renk. Örnek: #FF8800", Toast.LENGTH_LONG).show();
                        }
                        showPaletteDialog();
                    }
                })
                .setNegativeButton("İptal", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int w) {
                        showPaletteDialog();
                    }
                })
                .show();
    }
}
