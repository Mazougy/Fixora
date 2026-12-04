package com.adamOmar.fixora.views;

import android.content.Context;
import android.util.AttributeSet;
import android.view.View;
import android.widget.LinearLayout;

/** Keeps the vote and comment controls on one line when there is enough room. */
public final class ReportActionsLayout extends LinearLayout {
    public ReportActionsLayout(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int orientation = HORIZONTAL;
        if (MeasureSpec.getMode(widthMeasureSpec) != MeasureSpec.UNSPECIFIED) {
            // Each control gets the full available width when measuring whether both fit.
            int requiredWidth = getPaddingLeft() + getPaddingRight();
            for (int i = 0; i < getChildCount(); i++) {
                View child = getChildAt(i);
                if (child.getVisibility() == GONE) continue;
                measureChildWithMargins(child, widthMeasureSpec, 0, heightMeasureSpec, 0);
                LayoutParams params = (LayoutParams) child.getLayoutParams();
                requiredWidth += child.getMeasuredWidth() + params.leftMargin + params.rightMargin;
            }
            if (requiredWidth > MeasureSpec.getSize(widthMeasureSpec)) orientation = VERTICAL;
        }
        setOrientation(orientation);
        super.onMeasure(widthMeasureSpec, heightMeasureSpec);
    }
}
