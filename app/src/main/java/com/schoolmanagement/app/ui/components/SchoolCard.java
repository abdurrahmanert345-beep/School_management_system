package com.schoolmanagement.app.ui.components;

import android.content.Context;

import com.google.android.material.card.MaterialCardView;

public final class SchoolCard extends MaterialCardView {
    public SchoolCard(Context context, int backgroundColor, int strokeColor,
                      int cornerRadiusDp, int elevationDp) {
        super(context);
        float density = context.getResources().getDisplayMetrics().density;
        setRadius(dp(density, cornerRadiusDp));
        setCardElevation(dp(density, elevationDp));
        setStrokeWidth(dp(density, 1));
        setStrokeColor(strokeColor);
        setCardBackgroundColor(backgroundColor);
    }

    private static int dp(float density, int value) {
        return Math.round(value * density);
    }
}
