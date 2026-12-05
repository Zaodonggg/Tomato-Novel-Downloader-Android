package com.caspion.tomato.liquid

import android.view.Choreographer
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine

/** 等到下一個畫面影格（Android） */
suspend fun awaitFrame() {
    suspendCancellableCoroutine<Unit> { cont ->
        val callback = Choreographer.FrameCallback { cont.resume(Unit) }
        Choreographer.getInstance().postFrameCallback(callback)
        cont.invokeOnCancellation { Choreographer.getInstance().removeFrameCallback(callback) }
    }
}
