package com.example.chessera;

import android.view.MotionEvent;
import android.view.View;
import androidx.dynamicanimation.animation.DynamicAnimation;
import androidx.dynamicanimation.animation.SpringAnimation;
import androidx.dynamicanimation.animation.SpringForce;

/**
 * Reusable Apple-grade Liquid Press OnTouchListener powered by `androidx.dynamicanimation.SpringAnimation`.
 * Compresses any View to scaleX/Y = 0.92f and elevates alpha brightness on ACTION_DOWN,
 * then springs back with DAMPING_RATIO_LOW_BOUNCE & STIFFNESS_MEDIUM_LOW on ACTION_UP / ACTION_CANCEL.
 */
public class LiquidPressTouchListener implements View.OnTouchListener {

    private static final float PRESSED_SCALE = 0.92f;

    @Override
    public boolean onTouch(View v, MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                animateScale(v, PRESSED_SCALE, SpringForce.DAMPING_RATIO_NO_BOUNCY, SpringForce.STIFFNESS_MEDIUM);
                v.setAlpha(1.0f);
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                animateScale(v, 1.0f, SpringForce.DAMPING_RATIO_LOW_BOUNCY, 400f);
                break;
        }
        return false; // Preserve click listeners
    }

    private void animateScale(View view, float target, float damping, float stiffness) {
        SpringAnimation animX = new SpringAnimation(view, DynamicAnimation.SCALE_X, target);
        animX.getSpring().setDampingRatio(damping).setStiffness(stiffness);
        animX.start();

        SpringAnimation animY = new SpringAnimation(view, DynamicAnimation.SCALE_Y, target);
        animY.getSpring().setDampingRatio(damping).setStiffness(stiffness);
        animY.start();
    }
}
