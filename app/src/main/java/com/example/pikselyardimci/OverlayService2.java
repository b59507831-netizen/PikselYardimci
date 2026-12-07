package com.example.pikselyardimci;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.PixelFormat;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.IBinder;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

public class OverlayService extends Service {

    private WindowManager wm;
    private ImageView icon;
    private WindowManager.LayoutParams iconLp;
    private LinearLayout panel;
    private WindowManager.LayoutParams panelLp;
    private FrameLayout content;
    private int pw, ph;
    private boolean land;

    // Detay ekranı durumu
    private Bitmap currentBmp;
    private int forceSize = 0;
    private boolean allowCustom = true;
    private int selectedEntry = -1;
    private ImageAnalyzer.Result result;
    private PixelGridView gridView;
    private List<View> rowViews = new ArrayList<>();
    private TextView selInfo;
    private TextView stopView;
    private boolean stopRequested;

    // Oyundaki çizim ekranının koordinatları (1600x720 ekran görüntüsüne göre)
    private static final float REF_W = 1600f;
    private static final float REF_H = 720f;
    private static final float CANVAS_L = 336f;
    private static final float CANVAS_T = 153f;
    private static final float CANVAS_SIZE = 537f;
    private static final float[] COL_X = {918f, 974f, 1030f, 1086f, 1142f, 1198f, 1254f};
    private static final float[] ROW_Y = {152f, 208f, 264f, 320f, 389f};

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public void onCreate() {
        super.onCreate();
        wm = (WindowManager) getSystemService(Context.WINDOW_SERVICE);
        startForegroundNotification();
        createIcon();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && "STOP".equals(intent.getAction())) {
            stopSelf();
            return START_NOT_STICKY;
        }
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        if (PaintService.instance != null) PaintService.instance.cancel();
        removeStopView();
        removePanel();
        if (icon != null) {
            try {
                wm.removeView(icon);
            } catch (Exception e) {
                // yok say
            }
            icon = null;
        }
        super.onDestroy();
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    private int overlayType() {
        return Build.VERSION.SDK_INT >= 26
                ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                : WindowManager.LayoutParams.TYPE_PHONE;
    }

    private void startForegroundNotification() {
        String ch = "pikselyardimci";
        NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(new NotificationChannel(ch, "Piksel Yardımcı",
                    NotificationManager.IMPORTANCE_LOW));
        }
        Intent stop = new Intent(this, OverlayService.class);
        stop.setAction("STOP");
        PendingIntent pi = PendingIntent.getService(this, 1, stop,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder b;
        if (Build.VERSION.SDK_INT >= 26) {
            b = new Notification.Builder(this, ch);
        } else {
            b = new Notification.Builder(this);
        }
        b.setContentTitle("Piksel Yardımcı çalışıyor")
                .setContentText("Durdurmak için dokun")
                .setSmallIcon(R.drawable.ic_launcher)
                .setContentIntent(pi);
        startForeground(1, b.build());
    }

    // ---------- Yüzen simge ----------

    private void createIcon() {
        icon = new ImageView(this);
        icon.setImageResource(R.drawable.ic_launcher);
        int sz = dp(52);
        iconLp = new WindowManager.LayoutParams(sz, sz, overlayType(),
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
                PixelFormat.TRANSLUCENT);
        iconLp.gravity = Gravity.TOP | Gravity.START;
        iconLp.x = dp(8);
        iconLp.y = dp(120);

        icon.setOnTouchListener(new View.OnTouchListener() {
            float sx, sy;
            int ox, oy;
            boolean moved;

            @Override
            public boolean onTouch(View v, MotionEvent e) {
                switch (e.getAction()) {
                    case MotionEvent.ACTION_DOWN:
                        sx = e.getRawX();
                        sy = e.getRawY();
                        ox = iconLp.x;
                        oy = iconLp.y;
                        moved = false;
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        float dx = e.getRawX() - sx;
                        float dy = e.getRawY() - sy;
                        if (Math.abs(dx) > dp(6) || Math.abs(dy) > dp(6)) moved = true;
                        if (moved) {
                            iconLp.x = ox + (int) dx;
                            iconLp.y = oy + (int) dy;
                            wm.updateViewLayout(icon, iconLp);
                        }
                        return true;
                    case MotionEvent.ACTION_UP:
                        if (!moved) showPanel();
                        return true;
                }
                return false;
            }
        });
        wm.addView(icon, iconLp);
    }

    // ---------- Ana panel ----------

    private TextView label(String s, int sp, int color) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        return t;
    }

    private Button btn(String s, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(s);
        b.setAllCaps(false);
        b.setTextSize(12);
        b.setMinHeight(0);
        b.setMinimumHeight(0);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setPadding(dp(10), dp(6), dp(10), dp(6));
        b.setOnClickListener(l);
        return b;
    }

    private void showPanel() {
        if (panel != null) return;
        DisplayMetrics dm = getResources().getDisplayMetrics();
        land = dm.widthPixels > dm.heightPixels;
        pw = (int) (dm.widthPixels * 0.92f);
        ph = (int) (dm.heightPixels * 0.92f);

        icon.setVisibility(View.GONE);

        panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xF2232B3A);
        bg.setCornerRadius(dp(8));
        panel.setBackground(bg);
        panel.setClipToOutline(true);

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setBackgroundColor(0xFF2F3B52);
        header.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(44)));

        TextView title = label("  Piksel Yardımcı  (buradan sürükle)", 15, 0xFFFFFFFF);
        title.setLayoutParams(new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.MATCH_PARENT, 1f));
        title.setGravity(Gravity.CENTER_VERTICAL);
        title.setOnTouchListener(new View.OnTouchListener() {
            float sx, sy;
            int ox, oy;

            @Override
            public boolean onTouch(View v, MotionEvent e) {
                switch (e.getAction()) {
                    case MotionEvent.ACTION_DOWN:
                        sx = e.getRawX();
                        sy = e.getRawY();
                        ox = panelLp.x;
                        oy = panelLp.y;
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        panelLp.x = ox + (int) (e.getRawX() - sx);
                        panelLp.y = oy + (int) (e.getRawY() - sy);
                        wm.updateViewLayout(panel, panelLp);
                        return true;
                }
                return true;
            }
        });
        header.addView(title);

        TextView close = label("  ✕  ", 20, 0xFFFFFFFF);
        close.setGravity(Gravity.CENTER);
        close.setLayoutParams(new LinearLayout.LayoutParams(dp(56),
                LinearLayout.LayoutParams.MATCH_PARENT));
        close.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                hidePanel();
            }
        });
        header.addView(close);

        content = new FrameLayout(this);
        content.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        panel.addView(header);
        panel.addView(content);

        panelLp = new WindowManager.LayoutParams(pw, ph, overlayType(),
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
                PixelFormat.TRANSLUCENT);
        panelLp.gravity = Gravity.TOP | Gravity.START;
        panelLp.x = (dm.widthPixels - pw) / 2;
        panelLp.y = (dm.heightPixels - ph) / 2;
        wm.addView(panel, panelLp);

        showList();
    }

    private void hidePanel() {
        removePanel();
        if (icon != null) icon.setVisibility(View.VISIBLE);
    }

    private void removePanel() {
        if (panel != null) {
            try {
                wm.removeView(panel);
            } catch (Exception e) {
                // yok say
            }
            panel = null;
        }
        content = null;
        currentBmp = null;
        gridView = null;
        rowViews.clear();
    }

    // ---------- Resim listesi ----------

    private void showList() {
        if (content == null) return;
        content.removeAllViews();
        ScrollView sv = new ScrollView(this);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(8), dp(8), dp(8), dp(8));
        box.addView(label("Bir resim seç:", 14, 0xFFFFFFFF));

        List<File> files = ImageStore.list(this);
        if (files.isEmpty()) {
            box.addView(label("Henüz resim yok. Uygulamayı açıp \"Resim ekle\" ile yükle.", 14, 0xFFFFCC66));
        }
        GridLayout grid = new GridLayout(this);
        grid.setColumnCount(land ? 6 : 3);
        for (final File f : files) {
            LinearLayout item = new LinearLayout(this);
            item.setOrientation(LinearLayout.VERTICAL);
            item.setPadding(dp(6), dp(6), dp(6), dp(6));
            ImageView iv = new ImageView(this);
            Bitmap b = ImageStore.load(f);
            if (b != null) {
                BitmapDrawable bd = new BitmapDrawable(getResources(), b);
                bd.setFilterBitmap(false);
                iv.setImageDrawable(bd);
            }
            iv.setBackgroundColor(0xFF444C5C);
            iv.setLayoutParams(new LinearLayout.LayoutParams(dp(88), dp(88)));
            item.addView(iv);
            item.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    openDetail(f);
                }
            });
            grid.addView(item);
        }
        box.addView(grid);
        sv.addView(box);
        content.addView(sv);
    }

    // ---------- Detay ekranı ----------

    private void openDetail(File f) {
        Bitmap b = ImageStore.load(f);
        if (b == null) {
            Toast.makeText(this, "Resim açılamadı", Toast.LENGTH_SHORT).show();
            return;
        }
        currentBmp = b;
        forceSize = 0;
        allowCustom = true;
        selectedEntry = -1;
        buildDetail();
    }

    private void buildDetail() {
        if (content == null || currentBmp == null) return;
        result = ImageAnalyzer.analyze(currentBmp, PaletteStore.get(this), forceSize, allowCustom);
        content.removeAllViews();
        rowViews.clear();

        LinearLayout main = new LinearLayout(this);
        main.setOrientation(land ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
        main.setPadding(dp(6), dp(6), dp(6), dp(6));

        int side;
        if (land) {
            side = Math.min(ph - dp(44) - dp(16), (int) (pw * 0.55f));
        } else {
            side = Math.min(pw - dp(12), (int) ((ph - dp(44)) * 0.5f));
        }

        gridView = new PixelGridView(this);
        gridView.setLayoutParams(new LinearLayout.LayoutParams(side, side));
        gridView.setData(result);
        gridView.setSelected(selectedEntry);
        gridView.setCellListener(new PixelGridView.CellListener() {
            @Override
            public void onCell(int row, int col) {
                int idx = result.cellEntry[row * result.size + col];
                if (idx >= 0) selectEntry(idx);
            }
        });
        main.addView(gridView);

        LinearLayout right = new LinearLayout(this);
        right.setOrientation(LinearLayout.VERTICAL);
        right.setPadding(dp(8), 0, 0, 0);
        if (land) {
            right.setLayoutParams(new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.MATCH_PARENT, 1f));
        } else {
            right.setLayoutParams(new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        }

        LinearLayout controls = new LinearLayout(this);
        controls.setOrientation(LinearLayout.HORIZONTAL);
        controls.addView(btn("◀ Liste", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showList();
            }
        }));
        controls.addView(btn("Boyut: " + (forceSize == 0 ? "Oto (" + result.size + ")" : String.valueOf(forceSize)),
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        forceSize = forceSize == 0 ? 16 : (forceSize == 16 ? 32 : 0);
                        selectedEntry = -1;
                        buildDetail();
                    }
                }));
        controls.addView(btn("Özel renk: " + (allowCustom ? "Açık" : "Kapalı"),
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        allowCustom = !allowCustom;
                        selectedEntry = -1;
                        buildDetail();
                    }
                }));
        right.addView(controls);

        LinearLayout controls2 = new LinearLayout(this);
        controls2.setOrientation(LinearLayout.HORIZONTAL);
        controls2.addView(btn("▶ Hepsini otomatik boya", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                List<Integer> all = new ArrayList<>();
                int skipped = 0;
                for (int i = 0; i < result.entries.size(); i++) {
                    if (result.entries.get(i).paletteIndex >= 0) all.add(i);
                    else skipped++;
                }
                if (skipped > 0) {
                    Toast.makeText(OverlayService.this, skipped
                            + " özel renk atlanacak (satırdaki Boya ile tek tek boyarsın)", Toast.LENGTH_LONG).show();
                }
                startPaint(all);
            }
        }));
        right.addView(controls2);

        int customCount = 0;
        for (ImageAnalyzer.Entry e : result.entries) if (e.paletteIndex < 0) customCount++;
        right.addView(label(result.size + "×" + result.size + " • " + result.entries.size() + " renk"
                + (customCount > 0 ? " (" + customCount + " özel)" : "")
                + (result.transparent > 0 ? " • " + result.transparent + " şeffaf (boş bırak)" : ""),
                12, 0xFFCCD6E8));
        right.addView(label("Renge dokun: o renkli pikseller ızgarada parlar.", 11, 0xFF9FB0CC));
        selInfo = label("Bir renge dokun: hex kodu burada görünür.", 14, 0xFFFFE08A);
        selInfo.setPadding(0, dp(4), 0, dp(4));
        right.addView(selInfo);

        ScrollView sv = new ScrollView(this);
        sv.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);

        for (int i = 0; i < result.entries.size(); i++) {
            final int idx = i;
            ImageAnalyzer.Entry e = result.entries.get(i);
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(6), dp(5), dp(6), dp(5));
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            rlp.bottomMargin = dp(3);
            row.setLayoutParams(rlp);
            row.setBackgroundColor(i == selectedEntry ? 0xFF4A6FA5 : 0x33FFFFFF);

            View sw = new View(this);
            GradientDrawable gd = new GradientDrawable();
            gd.setColor(e.color);
            gd.setStroke(dp(1), 0xFFFFFFFF);
            sw.setBackground(gd);
            LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(dp(34), dp(34));
            slp.rightMargin = dp(8);
            sw.setLayoutParams(slp);
            row.addView(sw);

            String hexs = String.format("#%06X", e.color & 0xFFFFFF);
            String txt;
            if (e.paletteIndex >= 0) {
                txt = PaletteStore.label(e.paletteIndex) + "\n" + hexs + " • " + e.count + " piksel";
            } else {
                txt = "ÖZEL " + hexs + "\nGökkuşağı ile ekle • " + e.count + " piksel";
            }
            TextView tv = label(txt, 12, 0xFFFFFFFF);
            tv.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            row.addView(tv);

            row.addView(btn("Boya", new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    List<Integer> one = new ArrayList<>();
                    one.add(idx);
                    startPaint(one);
                }
            }));

            row.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    selectEntry(idx);
                }
            });
            rowViews.add(row);
            list.addView(row);
        }
        sv.addView(list);
        right.addView(sv);
        main.addView(right);
        content.addView(main);
    }

    private void select
