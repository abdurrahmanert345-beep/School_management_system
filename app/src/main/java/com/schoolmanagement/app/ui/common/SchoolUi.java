package com.schoolmanagement.app.ui.common;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.Typeface;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.core.content.ContextCompat;

import com.google.android.material.card.MaterialCardView;

import com.schoolmanagement.app.R;
import com.schoolmanagement.app.ui.attendance.AttendanceChartView;
import com.schoolmanagement.app.ui.components.SchoolCard;

import java.util.Locale;

public final class SchoolUi {
    private SchoolUi() { }

    public static TextView addCard(LinearLayout container, String title, String body) {
        Context context = container.getContext();
        CardPalette palette = paletteFor(context, title);
        MaterialCardView surface = new SchoolCard(
                context, palette.background, palette.accent, 18, 2);

        TextView card = new TextView(context);
        card.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        card.setTextColor(palette.isHero ? Color.WHITE : color(context, R.color.text_primary));
        card.setLineSpacing(dp(context, 3), 1f);
        card.setGravity(android.view.Gravity.CENTER_VERTICAL);
        card.setPadding(dp(context, 18), dp(context, 16), dp(context, 18), dp(context, 16));
        card.setCompoundDrawablePadding(dp(context, 14));
        card.setText(styledText(context, title, body, palette.isHero));
        TypedValue ripple = new TypedValue();
        if (context.getTheme().resolveAttribute(android.R.attr.selectableItemBackground,
                ripple, true) && ripple.resourceId != 0) {
            Drawable foreground = ContextCompat.getDrawable(context, ripple.resourceId);
            if (foreground != null) card.setForeground(foreground);
        }

        Drawable icon = ContextCompat.getDrawable(context, palette.icon);
        if (icon != null) {
            icon = icon.mutate();
            icon.setTint(palette.isHero ? Color.WHITE : palette.accent);
            icon.setBounds(0, 0, dp(context, 28), dp(context, 28));
            card.setCompoundDrawablesRelative(icon, null, null, null);
        }

        surface.addView(card);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.setMargins(dp(context, 2), dp(context, 3), dp(context, 2), dp(context, 10));
        surface.setLayoutParams(params);
        container.addView(surface);
        animateIn(surface, Math.min(150, container.getChildCount() * 22L));
        return card;
    }

    public static TextView[] addMetricRow(LinearLayout container, String... labels) {
        Context context = container.getContext();
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rowParams.setMargins(0, dp(context, 4), 0, dp(context, 8));
        row.setLayoutParams(rowParams);
        TextView[] values = new TextView[labels.length];
        for (int i = 0; i < labels.length; i++) {
            MaterialCardView tile = new MaterialCardView(context);
            tile.setRadius(dp(context, 16));
            tile.setCardElevation(dp(context, 1));
            tile.setStrokeWidth(dp(context, 1));
            tile.setStrokeColor(color(context, R.color.secondary));
            tile.setCardBackgroundColor(color(context, R.color.surface));

            LinearLayout content = new LinearLayout(context);
            content.setOrientation(LinearLayout.VERTICAL);
            content.setPadding(dp(context, 12), dp(context, 13), dp(context, 12), dp(context, 13));
            TextView label = new TextView(context);
            label.setText(labels[i]);
            label.setTextColor(color(context, R.color.text_secondary));
            label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
            label.setMinHeight(dp(context, 30));
            TextView value = new TextView(context);
            value.setText("—");
            value.setTextColor(color(context, R.color.primary));
            value.setTextSize(TypedValue.COMPLEX_UNIT_SP, 21);
            value.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
            content.addView(label);
            content.addView(value);
            tile.addView(content);
            LinearLayout.LayoutParams tileParams = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            tileParams.setMargins(dp(context, 3), 0, dp(context, 3), 0);
            row.addView(tile, tileParams);
            values[i] = value;
        }
        container.addView(row);
        animateIn(row, Math.min(150, container.getChildCount() * 22L));
        return values;
    }

    public static AttendanceChartView addAttendanceChart(LinearLayout container, int present,
                                                          int absent, int leave) {
        AttendanceChartView chart = new AttendanceChartView(container.getContext());
        chart.setCounts(present, absent, leave);
        addChartView(container, chart);
        return chart;
    }

    public static AttendanceChartView addAttendanceChart(LinearLayout container, int present,
                                                          int absent, int leave, int notMarked) {
        AttendanceChartView chart = new AttendanceChartView(container.getContext());
        chart.setCounts(present, absent, leave, notMarked);
        addChartView(container, chart);
        return chart;
    }

    public static void animateIn(View view) {
        animateIn(view, 0);
    }

    public static void addHeading(LinearLayout container, String title) {
        Context context = container.getContext();
        LinearLayout row = new LinearLayout(context);
        row.setGravity(android.view.Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rowParams.setMargins(0, dp(context, 18), 0, dp(context, 8));
        row.setLayoutParams(rowParams);

        View accent = new View(context);
        GradientDrawable accentBackground = new GradientDrawable();
        accentBackground.setColor(color(context, R.color.primary));
        accentBackground.setCornerRadius(dp(context, 3));
        accent.setBackground(accentBackground);
        row.addView(accent, new LinearLayout.LayoutParams(dp(context, 4), dp(context, 22)));

        TextView heading = new TextView(context);
        heading.setText(title);
        heading.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        heading.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        heading.setTextColor(color(context, R.color.text_primary));
        LinearLayout.LayoutParams headingParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        headingParams.setMarginStart(dp(context, 10));
        row.addView(heading, headingParams);
        container.addView(row);
    }

    private static void addChartView(LinearLayout container, AttendanceChartView chart) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.setMargins(dp(container.getContext(), 2), dp(container.getContext(), 2),
                dp(container.getContext(), 2), dp(container.getContext(), 14));
        chart.setLayoutParams(params);
        container.addView(chart);
        animateIn(chart, Math.min(150, container.getChildCount() * 22L));
    }

    private static void animateIn(View view, long delay) {
        view.setAlpha(0f);
        view.setTranslationY(dp(view.getContext(), 10));
        view.animate().alpha(1f).translationY(0f)
                .setStartDelay(delay).setDuration(240).start();
    }

    private static CharSequence styledText(Context context, String title, String body,
                                           boolean hero) {
        String safeTitle = title == null ? "" : title;
        String safeBody = body == null ? "" : body;
        String value = safeBody.isEmpty() ? safeTitle : safeTitle + "\n" + safeBody;
        SpannableStringBuilder text = new SpannableStringBuilder(value);
        if (!safeTitle.isEmpty()) {
            text.setSpan(new StyleSpan(Typeface.BOLD), 0, safeTitle.length(),
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        if (!safeBody.isEmpty()) {
            int bodyStart = safeTitle.length() + 1;
            text.setSpan(new ForegroundColorSpan(hero
                            ? 0xFFEDE7FA : color(context, R.color.text_secondary)),
                    bodyStart, value.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        return text;
    }

    private static CardPalette paletteFor(Context context, String title) {
        String key = title == null ? "" : title.toLowerCase(Locale.US);
        if (key.contains("welcome back")) {
            return new CardPalette(color(context, R.color.primary),
                    color(context, R.color.primary), R.drawable.ic_home, true);
        }
        if (key.contains("attend")) {
            return new CardPalette(color(context, R.color.accent_purple),
                    color(context, R.color.card_purple), R.drawable.ic_calendar, false);
        }
        if (key.contains("assignment") || key.contains("submission")
                || key.contains("review") || key.contains("feedback")) {
            return new CardPalette(color(context, R.color.accent_purple),
                    color(context, R.color.card_purple), R.drawable.ic_assignment, false);
        }
        if (key.contains("result") || key.contains("marks")) {
            return new CardPalette(color(context, R.color.results_purple),
                    color(context, R.color.results_purple_light), R.drawable.ic_assignment, false);
        }
        if (key.contains("announcement")) {
            return new CardPalette(color(context, R.color.accent_purple),
                    color(context, R.color.card_purple), R.drawable.ic_announcement, false);
        }
        if (key.contains("material") || key.contains("timetable") || key.contains("study")) {
            return new CardPalette(color(context, R.color.accent_purple),
                    color(context, R.color.card_purple), R.drawable.ic_classes, false);
        }
        if (key.contains("profile") || key.contains("email") || key.contains("role")
                || key.contains("name")) {
            return new CardPalette(color(context, R.color.accent_purple),
                    color(context, R.color.card_purple), R.drawable.ic_profile, false);
        }
        if (key.contains("class") || key.contains("student") || key.contains("member")
                || key.contains("school")) {
            return new CardPalette(color(context, R.color.primary),
                    color(context, R.color.card_purple), R.drawable.ic_classes, false);
        }
        return new CardPalette(color(context, R.color.primary),
                color(context, R.color.surface), R.drawable.ic_home, false);
    }

    private static int color(Context context, int resourceId) {
        return ContextCompat.getColor(context, resourceId);
    }

    private static int dp(Context context, int value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }

    private static final class CardPalette {
        private final int accent;
        private final int background;
        private final int icon;
        private final boolean isHero;

        private CardPalette(int accent, int background, int icon, boolean isHero) {
            this.accent = accent;
            this.background = background;
            this.icon = icon;
            this.isHero = isHero;
        }
    }
}
