package com.calibre.launcher.presentation.home.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import com.calibre.launcher.data.prefs.FlapAnimationStyle

@Composable
fun SplitFlapText(
    text: String,
    style: TextStyle,
    color: Color,
    animationStyle: FlapAnimationStyle,
    modifier: Modifier = Modifier,
    maxLines: Int = 1
) {
    when (animationStyle) {
        FlapAnimationStyle.INSTANT_SNAP -> {
            Text(
                text = text,
                style = style,
                color = color,
                maxLines = maxLines,
                overflow = TextOverflow.Ellipsis,
                modifier = modifier
            )
        }

        FlapAnimationStyle.ODOMETER_ROLL -> {
            AnimatedContent(
                targetState = text,
                transitionSpec = {
                    (slideInVertically(tween(150)) { it / 2 } + fadeIn(tween(120))) togetherWith
                        (slideOutVertically(tween(150)) { -it / 2 } + fadeOut(tween(100)))
                },
                label = "odometer_roll",
                modifier = modifier
            ) { target ->
                Text(
                    text = target,
                    style = style,
                    color = color,
                    maxLines = maxLines,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        FlapAnimationStyle.SPLIT_FLAP_3D -> {
            AnimatedContent(
                targetState = text,
                transitionSpec = {
                    (fadeIn(tween(140)) + slideInVertically(tween(160)) { -it / 3 }) togetherWith
                        (fadeOut(tween(100)) + slideOutVertically(tween(120)) { it / 3 })
                },
                label = "split_flap_3d",
                modifier = modifier
            ) { target ->
                val isFlipping = transition.currentState != transition.targetState
                Text(
                    text = target,
                    style = style,
                    color = color,
                    maxLines = maxLines,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.graphicsLayer {
                        cameraDistance = 12f * density
                        rotationX = if (isFlipping) -14f else 0f
                        transformOrigin = TransformOrigin(0.5f, 0.5f)
                    }
                )
            }
        }
    }
}
