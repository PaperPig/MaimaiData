package com.paperpig.maimaidata.ui.compose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.paperpig.maimaidata.widgets.MaimaiDxBackgroundView

/**
 * 托管 MaimaiDxBackgroundView 动态背景，并跟随宿主生命周期与 active 状态启停动画。
 */
@Composable
fun AndroidMaimaiDxBackground(
    active: Boolean,
    modifier: Modifier = Modifier,
    showCorners: Boolean = true
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val backgroundView = remember(context) {
        MaimaiDxBackgroundView(context)
    }

    DisposableEffect(backgroundView, showCorners) {
        backgroundView.showCorners = showCorners
        onDispose {}
    }

    DisposableEffect(backgroundView, lifecycleOwner, active) {
        val syncAnimationState = {
            val isResumed = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
            if (active && isResumed) {
                backgroundView.resumeAnimation()
            } else {
                backgroundView.pauseAnimation()
            }
        }
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> if (active) backgroundView.resumeAnimation()
                Lifecycle.Event.ON_PAUSE,
                Lifecycle.Event.ON_STOP -> backgroundView.pauseAnimation()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        syncAnimationState()
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            backgroundView.pauseAnimation()
        }
    }

    AndroidView(
        factory = { backgroundView },
        update = { view ->
            view.showCorners = showCorners
        },
        modifier = modifier.clipToBounds()
    )
}
