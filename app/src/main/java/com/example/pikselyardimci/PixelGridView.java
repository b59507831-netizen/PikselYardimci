package com.example.pikselyardimci;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.MotionEvent;
import android.view.View;

public class PixelGridView extends View {

    public interface CellListener {
        void onCell(int row, int col);
    }

    private ImageAnalyzer.Result res;
    private int selected = -1;
    private CellListener listener;
    private final Paint fill = new Paint();
    private final Paint line = new Paint();
    private final Paint hl = new Paint();
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);

    public PixelGridView(Context c) {
        super(c);
        line.setColor(0x55000000);
        line.setStrokeWidth(1f);
        hl.setStyle(Paint.Style.STROKE);
        hl.setStrokeWidth(3f);
        text.setColor(0xFFFFFFFF);
        text.setTextAlign(Paint.Align.CENTER);
    }

    public void setData(ImageAnalyzer.Result r) {
        res = r;
        invalidate();
    }

    public void setSelected(int s) {
        selected = s;
        invalidate();
    }

    public void setCellListener(CellListener l) {
        listener = l;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (res == null) return;
        int n = res.size;
        float s = Math.min(getWidth(), getHeight());
        float cell = s / (n + 1);
        text.setTextSize(cell * 0.6f);
        canvas.drawColor(0xFF161B26);

        int step = n <= 16 ? 1 : 2;
        for (int i = 0; i < n; i++) {
            if (i == 0 || (i + 1) % step == 0) {
                String t = String.valueOf(i + 1);
                canvas.drawText(t, cell + cell * i + cell / 2f, cell * 0.75f, text);
                canvas.drawText(t, cell / 2f, cell + cell * i + cell * 0.72f, text);
            }
        }

        for (int r = 0; r < n; r++) {
            for (int c = 0; c < n; c++) {
                float x = cell + c * cell;
                float y = cell + r * cell;
                int idx = res.cellEntry[r * n + c];
                if (idx < 0) {
                    fill.setColor(((r + c) & 1) == 0 ? 0xFFCCCCCC : 0xFFEEEEEE);
                    canvas.drawRect(x, y, x + cell, y + cell, fill);
                    continue;
                }
                int col = res.cellColor[r * n + c];
                fill.setColor(col);
                canvas.drawRect(x, y, x + cell, y + cell, fill);
                if (selected >= 0 && idx != selected) {
                    fill.setColor(0xB0161B26);
                    canvas.drawRect(x, y, x + cell, y + cell, fill);
                } else if (selected >= 0 && idx == selected) {
                    int rr = (col >> 16) & 255, gg = (col >> 8) & 255, bb = col & 255;
                    int lum = (rr * 299 + gg * 587 + bb * 114) / 1000;
                    hl.setColor(lum > 128 ? 0xFF000000 : 0xFFFFFFFF);
                    canvas.drawRect(x + 2, y + 2, x + cell - 2, y + cell - 2, hl);
                }
            }
        }

        for (int i = 0; i <= n; i++) {
            canvas.drawLine(cell, cell + i * cell, cell + n * cell, cell + i * cell, line);
            canvas.drawLine(cell + i * cell, cell, cell + i * cell, cell + n * cell, line);
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (res == null) return false;
        if (e.getAction() == MotionEvent.ACTION_UP) {
            int n = res.size;
            float cell = Math.min(getWidth(), getHeight()) / (n + 1);
            if (e.getX() >= cell && e.getY() >= cell) {
                int c = (int) ((e.getX() - cell) / cell);
                int r = (int) ((e.getY() - cell) / cell);
                if (c < n && r < n && listener != null) listener.onCell(r, c);
            }
        }
        return true;
    }
}
