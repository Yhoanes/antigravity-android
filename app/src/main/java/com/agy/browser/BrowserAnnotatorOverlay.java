package com.agy.browser;

import android.app.Activity;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.File;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * Full-screen "Circle to Fix" screenshot annotator overlay.
 * Renders above all sheets (elevation 32dp), supports multi-color freehand drawing,
 * undo/clear, and saves the annotated PNG directly into Antigravity chat.
 */
final class BrowserAnnotatorOverlay {

    interface Callback {
        void onAnnotatedSaved(String filePath);
    }

    private final Activity activity;
    private final FrameLayout hostRoot;
    private final Bitmap baseBitmap;
    private final Callback callback;

    private final LinearLayout overlayRoot;
    private final DrawCanvasView drawView;

    BrowserAnnotatorOverlay(Activity activity, FrameLayout hostRoot, Bitmap bitmap, Callback callback) {
        this.activity = activity;
        this.hostRoot = hostRoot;
        this.baseBitmap = bitmap;
        this.callback = callback;

        overlayRoot = new LinearLayout(activity);
        overlayRoot.setOrientation(LinearLayout.VERTICAL);
        overlayRoot.setBackgroundColor(Color.parseColor("#F5101010"));
        overlayRoot.setClickable(true);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            overlayRoot.setElevation(dp(32));
            overlayRoot.setTranslationZ(dp(32));
        }

        LinearLayout topBar = new LinearLayout(activity);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        topBar.setBackgroundColor(Color.parseColor("#18191F"));
        topBar.setPadding(dp(10), dp(10), dp(10), dp(10));

        TextView title = new TextView(activity);
        title.setText("Circle to Fix");
        title.setTextColor(Color.WHITE);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        title.setTypeface(Typeface.DEFAULT_BOLD);

        View spacer = new View(activity);
        TextView btnUndo = makeChip("Undo", "#272A34", "#E4E4E7");
        TextView btnClear = makeChip("Clear", "#272A34", "#E4E4E7");
        TextView btnCancel = makeChip("Cancel", "#272A34", "#F87171");
        TextView btnSend = makeChip("Send to Chat", "#2563EB", "#FFFFFF");

        topBar.addView(title);
        topBar.addView(spacer, new LinearLayout.LayoutParams(0, 1, 1f));
        topBar.addView(btnUndo);
        topBar.addView(btnClear);
        topBar.addView(btnCancel);
        topBar.addView(btnSend);

        drawView = new DrawCanvasView(activity, bitmap);

        // Bottom color swatches + guidance bar
        LinearLayout bottomBar = new LinearLayout(activity);
        bottomBar.setOrientation(LinearLayout.HORIZONTAL);
        bottomBar.setGravity(Gravity.CENTER_VERTICAL);
        bottomBar.setBackgroundColor(Color.parseColor("#18191F"));
        bottomBar.setPadding(dp(12), dp(8), dp(12), dp(14));

        TextView hint = new TextView(activity);
        hint.setText("Draw to circle a bug, then tap Send to Chat");
        hint.setTextColor(Color.parseColor("#A1A1AA"));
        hint.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);

        View bSpacer = new View(activity);
        View swatchRed = makeSwatch("#EF4444");
        View swatchBlue = makeSwatch("#3B82F6");
        View swatchAmber = makeSwatch("#F59E0B");

        bottomBar.addView(hint);
        bottomBar.addView(bSpacer, new LinearLayout.LayoutParams(0, 1, 1f));
        bottomBar.addView(swatchRed);
        bottomBar.addView(swatchBlue);
        bottomBar.addView(swatchAmber);

        overlayRoot.addView(topBar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        overlayRoot.addView(drawView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        overlayRoot.addView(bottomBar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        swatchRed.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
                drawView.setStrokeColor(Color.parseColor("#EF4444"));
            }
        });
        swatchBlue.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
                drawView.setStrokeColor(Color.parseColor("#3B82F6"));
            }
        });
        swatchAmber.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
                drawView.setStrokeColor(Color.parseColor("#F59E0B"));
            }
        });
        btnUndo.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { drawView.undo(); }
        });
        btnClear.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { drawView.clear(); }
        });
        btnCancel.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { dismiss(); }
        });
        btnSend.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { saveAndSend(); }
        });
    }

    void show() {
        overlayRoot.setAlpha(0f);
        hostRoot.addView(overlayRoot, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        overlayRoot.bringToFront();
        overlayRoot.animate().alpha(1f).setDuration(160).start();
    }

    void dismiss() {
        hostRoot.removeView(overlayRoot);
        if (!baseBitmap.isRecycled()) {
            baseBitmap.recycle();
        }
    }

    private void saveAndSend() {
        Bitmap merged = drawView.exportMergedBitmap();
        File outDir = new File(activity.getFilesDir(), ".gemini/antigravity-app/scratch");
        outDir.mkdirs();
        File outFile = new File(outDir, "browser_annotated_" + System.currentTimeMillis() + ".png");
        try {
            FileOutputStream fos = new FileOutputStream(outFile);
            try {
                merged.compress(Bitmap.CompressFormat.PNG, 92, fos);
            } finally {
                fos.close();
            }
            merged.recycle();
            dismiss();
            if (callback != null) {
                callback.onAnnotatedSaved(outFile.getAbsolutePath());
            }
        } catch (Exception e) {
            merged.recycle();
            dismiss();
        }
    }

    private View makeSwatch(String hex) {
        View v = new View(activity);
        GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.OVAL);
        bg.setColor(Color.parseColor(hex));
        bg.setStroke(dp(2), Color.WHITE);
        v.setBackground(bg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(24), dp(24));
        lp.setMargins(dp(8), 0, 0, 0);
        v.setLayoutParams(lp);
        v.setClickable(true);
        return v;
    }

    private TextView makeChip(String label, String bgHex, String fgHex) {
        TextView tv = new TextView(activity);
        tv.setText(label);
        tv.setTextColor(Color.parseColor(fgHex));
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setPadding(dp(10), dp(6), dp(10), dp(6));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.parseColor(bgHex));
        bg.setCornerRadius(dp(8));
        tv.setBackground(bg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(dp(6), 0, 0, 0);
        tv.setLayoutParams(lp);
        return tv;
    }

    private int getStatusBarHeight() {
        int id = activity.getResources().getIdentifier("status_bar_height", "dimen", "android");
        return id > 0 ? activity.getResources().getDimensionPixelSize(id) : 0;
    }

    private int dp(int v) {
        return Math.round(v * activity.getResources().getDisplayMetrics().density);
    }

    private static final class Stroke {
        final Path path;
        final int color;
        Stroke(Path path, int color) {
            this.path = path;
            this.color = color;
        }
    }

    private static final class DrawCanvasView extends View {
        private final Bitmap bmp;
        private final List<Stroke> strokes = new ArrayList<Stroke>();
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF dstRect = new RectF();
        private int activeColor = Color.parseColor("#EF4444");
        private Path currentPath;

        DrawCanvasView(Context ctx, Bitmap bmp) {
            super(ctx);
            this.bmp = bmp;
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(6f, 4f * ctx.getResources().getDisplayMetrics().density));
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeJoin(Paint.Join.ROUND);
        }

        void setStrokeColor(int color) {
            this.activeColor = color;
        }

        void undo() {
            if (!strokes.isEmpty()) {
                strokes.remove(strokes.size() - 1);
                invalidate();
            }
        }

        void clear() {
            strokes.clear();
            invalidate();
        }

        private void computeDstRect() {
            float vw = getWidth();
            float vh = getHeight();
            if (vw <= 0 || vh <= 0 || bmp.getWidth() <= 0 || bmp.getHeight() <= 0) return;
            float scale = Math.min(vw / bmp.getWidth(), vh / bmp.getHeight());
            float dw = bmp.getWidth() * scale;
            float dh = bmp.getHeight() * scale;
            float left = (vw - dw) / 2f;
            float top = (vh - dh) / 2f;
            dstRect.set(left, top, left + dw, top + dh);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            computeDstRect();
            canvas.drawBitmap(bmp, null, dstRect, null);
            for (Stroke s : strokes) {
                paint.setColor(s.color);
                canvas.drawPath(s.path, paint);
            }
        }

        @Override
        public boolean onTouchEvent(MotionEvent event) {
            float x = event.getX();
            float y = event.getY();
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    currentPath = new Path();
                    currentPath.moveTo(x, y);
                    strokes.add(new Stroke(currentPath, activeColor));
                    invalidate();
                    return true;
                case MotionEvent.ACTION_MOVE:
                    if (currentPath != null) {
                        currentPath.lineTo(x, y);
                        invalidate();
                    }
                    return true;
                case MotionEvent.ACTION_UP:
                    currentPath = null;
                    return true;
            }
            return super.onTouchEvent(event);
        }

        Bitmap exportMergedBitmap() {
            Bitmap out = Bitmap.createBitmap(bmp.getWidth(), bmp.getHeight(), Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(out);
            c.drawBitmap(bmp, null, new RectF(0, 0, bmp.getWidth(), bmp.getHeight()), null);
            computeDstRect();
            if (dstRect.width() > 0 && dstRect.height() > 0) {
                c.save();
                float sx = bmp.getWidth() / dstRect.width();
                float sy = bmp.getHeight() / dstRect.height();
                c.scale(sx, sy);
                c.translate(-dstRect.left, -dstRect.top);
                for (Stroke s : strokes) {
                    paint.setColor(s.color);
                    c.drawPath(s.path, paint);
                }
                c.restore();
            }
            return out;
        }
    }
}
