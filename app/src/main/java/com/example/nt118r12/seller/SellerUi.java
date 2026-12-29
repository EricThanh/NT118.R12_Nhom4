package com.example.nt118r12.seller;

import android.app.Activity;
import android.view.ViewGroup;
import com.example.nt118r12.SystemBars;

final class SellerUi {
    private SellerUi() {
    }

    static void applyLightStatusBar(Activity activity) {
        SystemBars.lightBars(activity);
        ViewGroup content = activity.findViewById(android.R.id.content);
        if (content != null && content.getChildCount() > 0 && content.getChildAt(0) instanceof ViewGroup) {
            ViewGroup screen = (ViewGroup) content.getChildAt(0);
            SystemBars.padTop(screen);
            if (screen.getChildCount() > 0) {
                SystemBars.padBottom(screen.getChildAt(screen.getChildCount() - 1), true);
            }
        }
    }
}
