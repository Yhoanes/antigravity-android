package com.agy.browser;

import android.content.Context;
import android.graphics.PorterDuff;
import android.graphics.drawable.Drawable;
import android.widget.ImageView;

/**
 * Loads crisp Android VectorDrawable XML icons (24x24 Material/Lucide SVG paths)
 * by resource name so it works identically across both release (com.agy) and dev (com.agy.dev) packages.
 */
final class BrowserIcons {

    enum Type {
        BACK("ic_browser_back"),
        FORWARD("ic_browser_forward"),
        RELOAD("ic_browser_reload"),
        STOP("ic_browser_stop"),
        LOCK("ic_browser_lock"),
        GLOBE("ic_browser_globe"),
        DESKTOP("ic_browser_desktop"),
        TABLET("ic_browser_tablet"),
        MOBILE("ic_browser_mobile"),
        ROTATE("ic_browser_rotate"),
        FULLSCREEN("ic_browser_fullscreen"),
        SPLIT("ic_browser_split"),
        DEVTOOLS("ic_browser_devtools"),
        INSPECT("ic_browser_inspect"),
        SEND_CHAT("ic_browser_send_chat"),
        MOON("ic_browser_moon"),
        PLUS("ic_browser_plus"),
        MINIMIZE("ic_browser_minimize"),
        CLOSE("ic_browser_close"),
        TRASH("ic_browser_trash"),
        SEND("ic_browser_send"),
        MORE("ic_browser_more"),
        PEN("ic_browser_pen"),
        FIND("ic_browser_find");

        final String resName;
        Type(String resName) { this.resName = resName; }
    }

    private BrowserIcons() {}

    static void apply(ImageView iv, Type type, int color, int sizeDp) {
        Context ctx = iv.getContext();
        int resId = ctx.getResources().getIdentifier(type.resName, "drawable", ctx.getPackageName());
        if (resId == 0) return;
        Drawable d = ctx.getResources().getDrawable(resId, ctx.getTheme());
        if (d != null) {
            d = d.mutate();
            d.setColorFilter(color, PorterDuff.Mode.SRC_IN);
            int px = Math.round(sizeDp * ctx.getResources().getDisplayMetrics().density);
            d.setBounds(0, 0, px, px);
            iv.setImageDrawable(d);
            iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
            int pad = Math.max(0, (iv.getLayoutParams() != null && iv.getLayoutParams().width > px)
                    ? (iv.getLayoutParams().width - px) / 2 : 0);
            iv.setPadding(pad, pad, pad, pad);
        }
    }
}
