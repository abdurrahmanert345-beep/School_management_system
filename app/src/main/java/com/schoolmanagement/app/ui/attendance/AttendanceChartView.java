package com.schoolmanagement.app.ui.attendance;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.drawable.GradientDrawable;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.util.AttributeSet;
import android.view.View;

import androidx.core.content.ContextCompat;

import com.schoolmanagement.app.R;

import java.util.Locale;

public final class AttendanceChartView extends View {
    private static final String[] LABELS = {"Present", "Absent", "Leave", "Not marked"};
    private static final int[] COLOR_IDS = {
            R.color.success, R.color.error, R.color.warning, R.color.text_secondary
    };

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int[] counts = new int[4];
    private boolean includeUnmarked;
    private boolean percentageMode;

    public AttendanceChartView(Context context) {
        this(context, null);
    }

    public AttendanceChartView(Context context, AttributeSet attrs) {
        super(context, attrs);
        GradientDrawable background = new GradientDrawable();
        background.setColor(ContextCompat.getColor(context, R.color.surface));
        background.setCornerRadius(dp(20));
        background.setStroke(dp(1), ContextCompat.getColor(context, R.color.secondary));
        setBackground(background);
        setElevation(dp(3));
        setPadding(dp(16), dp(14), dp(16), dp(14));
        setClickable(true);
        setFocusable(true);
        setOnClickListener(v -> {
            percentageMode = !percentageMode;
            setContentDescription(percentageMode
                    ? "Attendance breakdown showing percentages. Tap to show counts."
                    : "Attendance breakdown showing counts. Tap to show percentages.");
            invalidate();
        });
        setContentDescription("Attendance breakdown showing counts. Tap to show percentages.");
    }

    public void setCounts(int present, int absent, int leave) {
        setCounts(present, absent, leave, -1);
    }

    public void setCounts(int present, int absent, int leave, int notMarked) {
        counts[0] = Math.max(0, present);
        counts[1] = Math.max(0, absent);
        counts[2] = Math.max(0, leave);
        includeUnmarked = notMarked >= 0;
        counts[3] = Math.max(0, notMarked);
        requestLayout();
        invalidate();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int rows = includeUnmarked ? 4 : 3;
        int desiredHeight = getPaddingTop() + dp(30) + rows * dp(34) + getPaddingBottom();
        int width = resolveSize(getSuggestedMinimumWidth(), widthMeasureSpec);
        int height = resolveSize(desiredHeight, heightMeasureSpec);
        setMeasuredDimension(width, height);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int rows = includeUnmarked ? 4 : 3;
        int total = 0;
        for (int i = 0; i < rows; i++) total += counts[i];

        float left = getPaddingLeft();
        float right = getWidth() - getPaddingRight();
        float titleBaseline = getPaddingTop() + dp(15);
        paint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        paint.setTextSize(sp(14));
        paint.setColor(ContextCompat.getColor(getContext(), R.color.text_primary));
        paint.setTextAlign(Paint.Align.LEFT);
        canvas.drawText(percentageMode ? "Attendance · percentages" : "Attendance · counts",
                left, titleBaseline, paint);

        paint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.NORMAL));
        paint.setTextSize(sp(11));
        paint.setColor(ContextCompat.getColor(getContext(), R.color.text_secondary));
        paint.setTextAlign(Paint.Align.RIGHT);
        canvas.drawText(total + (total == 1 ? " mark" : " marks"), right, titleBaseline, paint);

        float labelWidth = dp(72);
        float countWidth = dp(58);
        float barLeft = left + labelWidth + dp(6);
        float barRight = Math.max(barLeft + dp(30), right - countWidth - dp(8));
        float barHeight = dp(8);
        float rowTop = getPaddingTop() + dp(31);
        float rowHeight = dp(34);
        for (int i = 0; i < rows; i++) {
            float centerY = rowTop + i * rowHeight + dp(11);
            paint.setTextAlign(Paint.Align.LEFT);
            paint.setTextSize(sp(11));
            paint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.NORMAL));
            paint.setColor(ContextCompat.getColor(getContext(), R.color.text_secondary));
            canvas.drawText(LABELS[i], left, centerY + dp(4), paint);

            float barTop = centerY - barHeight / 2;
            paint.setColor(ContextCompat.getColor(getContext(), R.color.secondary));
            canvas.drawRoundRect(barLeft, barTop, barRight, barTop + barHeight,
                    barHeight / 2, barHeight / 2, paint);
            if (total > 0 && counts[i] > 0) {
                float fraction = (float) counts[i] / total;
                paint.setColor(ContextCompat.getColor(getContext(), COLOR_IDS[i]));
                canvas.drawRoundRect(barLeft, barTop,
                        barLeft + Math.max(barHeight, (barRight - barLeft) * fraction),
                        barTop + barHeight, barHeight / 2, barHeight / 2, paint);
            }

            float percent = total == 0 ? 0 : 100f * counts[i] / total;
            paint.setTextAlign(Paint.Align.RIGHT);
            paint.setTextSize(sp(10));
            paint.setColor(ContextCompat.getColor(getContext(), R.color.text_primary));
            String value = percentageMode
                    ? String.format(Locale.US, "%.0f%%", percent)
                    : String.valueOf(counts[i]);
            canvas.drawText(value, right, centerY + dp(4), paint);
        }
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private float sp(int value) {
        return value * getResources().getDisplayMetrics().scaledDensity;
    }
}
