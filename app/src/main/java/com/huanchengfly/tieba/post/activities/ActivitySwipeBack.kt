package com.huanchengfly.tieba.post.activities

import android.app.Activity
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import androidx.activity.ComponentActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.huanchengfly.tieba.post.ui.common.backGestureStart
import com.huanchengfly.tieba.post.ui.common.isBackDrag
import com.huanchengfly.tieba.post.ui.common.isDifferentDrag

/**
 * Routes use the Compose NavHost. An app-owned activity instead moves the window content,
 * with the previous activity drawn underneath by Android while the window is translucent.
 */
internal class ActivitySwipeBack(private val activity: ComponentActivity) {
    private var tracking = false
    private var captured = false
    private var settling = false
    private var discardGesture = false
    private var hideKeyboard = false
    private var startX = 0f
    private var startY = 0f
    private var draggedView: View? = null
    private var originalBackground: Drawable? = null
    private var restoreOpaque = false

    fun dispatch(event: MotionEvent, dispatchToScreen: (MotionEvent) -> Boolean): Boolean {
        val window = activity.window
        val decor = window.decorView
        val density = decor.resources.displayMetrics.density
        val slop = ViewConfiguration.get(activity).scaledTouchSlop.toFloat()
        if (discardGesture && event.actionMasked != MotionEvent.ACTION_DOWN) return true
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                if (settling) {
                    discardGesture = true
                    return true
                }
                val insets = ViewCompat.getRootWindowInsets(decor)
                val edge = maxOf(24 * density,
                    insets?.getInsets(WindowInsetsCompat.Type.systemGestures())?.left?.toFloat() ?: 0f)
                discardGesture = false
                startX = event.x
                startY = event.y
                hideKeyboard = insets?.isVisible(WindowInsetsCompat.Type.ime()) == true
                tracking = !activity.isTaskRoot && backGestureStart(startX, decor.width, edge, 56 * density, wide = false)
                captured = false
            }

            MotionEvent.ACTION_MOVE -> if (tracking) {
                val x = event.x - startX
                val y = event.y - startY
                if (!captured && isDifferentDrag(x, y, slop)) tracking = false
                else if (captured || isBackDrag(x, y, slop)) {
                    if (!captured) {
                        captured = true
                        val cancel = MotionEvent.obtain(event)
                        try {
                            cancel.action = MotionEvent.ACTION_CANCEL
                            dispatchToScreen(cancel)
                        } finally {
                            cancel.recycle()
                        }
                        if (!hideKeyboard && !activity.onBackPressedDispatcher.hasEnabledCallbacks()) prepareReveal(decor)
                    }
                    draggedView?.translationX = x.coerceIn(0f, decor.width.toFloat())
                    return true
                }
            }

            MotionEvent.ACTION_UP -> {
                tracking = false
                if (captured) {
                    captured = false
                    val complete = isBackDrag(event.x - startX, event.y - startY, 84 * density)
                    when {
                        !complete -> restore()
                        hideKeyboard -> WindowInsetsControllerCompat(window, decor).hide(WindowInsetsCompat.Type.ime())
                        else -> finishFromSwipe(decor.width)
                    }
                    return true
                }
            }

            MotionEvent.ACTION_CANCEL, MotionEvent.ACTION_POINTER_DOWN -> {
                tracking = false
                if (captured) {
                    restore()
                    // The child already received ACTION_CANCEL. Ignore later fingers until a fresh down.
                    discardGesture = true
                    captured = false
                    return true
                }
            }
        }
        return if (captured || settling) true else dispatchToScreen(event)
    }

    private fun prepareReveal(decor: View) {
        val content = decor.findViewById<View>(android.R.id.content) ?: return
        var layer = content
        while (layer.parent is View && layer.parent !== decor) layer = layer.parent as View

        val windowStyle = activity.obtainStyledAttributes(intArrayOf(android.R.attr.windowIsTranslucent))
        val alreadyTranslucent = try {
            windowStyle.getBoolean(0, false)
        } finally {
            windowStyle.recycle()
        }
        restoreOpaque = !alreadyTranslucent && Build.VERSION.SDK_INT >= 30 && activity.setTranslucent(true)
        if (!alreadyTranslucent && !restoreOpaque) return
        originalBackground = decor.background
        activity.window.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        draggedView = layer
    }

    private fun finishFromSwipe(width: Int) {
        val layer = draggedView
        if (layer == null || activity.onBackPressedDispatcher.hasEnabledCallbacks()) {
            activity.onBackPressedDispatcher.onBackPressed()
            if (!activity.isFinishing) restore()
            return
        }
        settling = true
        layer.animate().translationX(width.toFloat()).setDuration(150).withEndAction {
            if (activity.isFinishing) return@withEndAction
            if (Build.VERSION.SDK_INT >= 34) activity.overrideActivityTransition(Activity.OVERRIDE_TRANSITION_CLOSE, 0, 0)
            activity.onBackPressedDispatcher.onBackPressed()
            if (activity.isFinishing) {
                @Suppress("DEPRECATION")
                if (Build.VERSION.SDK_INT < 34) activity.overridePendingTransition(0, 0)
            } else {
                if (Build.VERSION.SDK_INT >= 34) activity.clearOverrideActivityTransition(Activity.OVERRIDE_TRANSITION_CLOSE)
                restore()
            }
        }.start()
    }

    private fun restore() {
        draggedView?.let { layer ->
            settling = true
            layer.animate().translationX(0f).setDuration(175).withEndAction {
                activity.window.setBackgroundDrawable(originalBackground)
                if (restoreOpaque && Build.VERSION.SDK_INT >= 30) activity.setTranslucent(false)
                originalBackground = null
                draggedView = null
                restoreOpaque = false
                settling = false
            }.start()
        }
    }
}
