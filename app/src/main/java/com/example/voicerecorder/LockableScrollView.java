package com.example.voicerecorder;

import android.content.Context;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.widget.ScrollView;

/* JADX INFO: loaded from: classes3.dex */
public class LockableScrollView extends ScrollView {
    private boolean scrollEnabled;

    public LockableScrollView(Context context) {
        super(context);
        this.scrollEnabled = true;
    }

    public LockableScrollView(Context context, AttributeSet attrs) {
        super(context, attrs);
        this.scrollEnabled = true;
    }

    public LockableScrollView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        this.scrollEnabled = true;
    }

    public void setScrollEnabled(boolean enabled) {
        this.scrollEnabled = enabled;
    }

    @Override // android.widget.ScrollView, android.view.ViewGroup
    public boolean onInterceptTouchEvent(MotionEvent ev) {
        if (!this.scrollEnabled) {
            return false;
        }
        return super.onInterceptTouchEvent(ev);
    }

    @Override // android.widget.ScrollView, android.view.View
    public boolean onTouchEvent(MotionEvent ev) {
        if (!this.scrollEnabled) {
            return false;
        }
        return super.onTouchEvent(ev);
    }

    @Override // android.view.View
    public boolean canScrollVertically(int direction) {
        return this.scrollEnabled && super.canScrollVertically(direction);
    }
}
