package com.huanchengfly.tieba.post.activities

import android.view.MotionEvent
import com.yalantis.ucrop.UCropActivity

class ImageCropActivity : UCropActivity() {
    private val swipeBack by lazy { ActivitySwipeBack(this) }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean =
        swipeBack.dispatch(event) { super.dispatchTouchEvent(it) }
}
