package pt.aguiarvieira.filum.ui.common

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import pt.aguiarvieira.filum.model.FeedLayout
import pt.aguiarvieira.filum.ui.motion.layoutMorph

/** Phase (0..1) of the shared shimmer sweep, so every placeholder on screen glints together. */
private val LocalShimmer = staticCompositionLocalOf { { 0f } }

@Composable
private fun ShimmerHost(content: @Composable () -> Unit) {
    val transition = rememberInfiniteTransition(label = "shimmer")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1300, easing = LinearEasing), RepeatMode.Restart),
        label = "shimmer-phase",
    )
    CompositionLocalProvider(LocalShimmer provides { phase }, content = content)
}

/** A placeholder block: tonal surface with a soft highlight sweeping across it. */
@Composable
fun SkeletonBlock(modifier: Modifier = Modifier, shape: RoundedCornerShape = RoundedCornerShape(8.dp)) {
    // A tint of the text colour reads on any container (cards, rows, dark or light).
    val base = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.09f)
    val highlight = MaterialTheme.colorScheme.surfaceBright.copy(alpha = 0.7f)
    val phase = LocalShimmer.current
    Box(
        modifier
            .clip(shape)
            .background(base)
            .drawWithContent {
                val width = size.width
                val x = -width + phase() * width * 3f
                drawRect(
                    Brush.linearGradient(
                        listOf(Color.Transparent, highlight, Color.Transparent),
                        start = Offset(x, 0f),
                        end = Offset(x + width, size.height),
                    ),
                )
            },
    )
}

@Composable
private fun Line(width: Float, height: Dp = 14.dp) =
    SkeletonBlock(Modifier.fillMaxWidth(width).height(height), RoundedCornerShape(50))

/** Varied, stable proportions so the placeholders don't look stamped out. */
private fun variant(slot: Int) = slot % 4

/**
 * Placeholder posts shaped like [layout]'s, shown while the first page loads. Each sits in the same
 * slot as the post that replaces it, so the placeholders morph into the real posts (see layoutMorph).
 */
@Composable
fun FeedSkeleton(layout: FeedLayout, contentPadding: PaddingValues, count: Int = 8) {
    ShimmerHost {
        when (layout) {
            FeedLayout.List -> LazyColumn(contentPadding = contentPadding, userScrollEnabled = false, modifier = Modifier.readableWidth()) {
                items(count) { slot ->
                    val shape = MaterialTheme.shapes.medium
                    Column(Modifier.padding(horizontal = 8.dp, vertical = 2.dp).layoutMorph(slot, shape)) {
                        Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Line(0.45f, 10.dp)
                                Line(0.95f)
                                if (variant(slot) != 1) Line(0.6f)
                                Spacer(Modifier.height(4.dp))
                                Line(0.35f, 18.dp)
                            }
                            if (variant(slot) != 2) SkeletonBlock(Modifier.size(64.dp), RoundedCornerShape(16.dp))
                        }
                        HorizontalDivider(Modifier.padding(horizontal = 12.dp), color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }
            }
            FeedLayout.Card -> LazyColumn(
                contentPadding = contentPadding,
                verticalArrangement = Arrangement.spacedBy(12.dp),
                userScrollEnabled = false,
                modifier = Modifier.readableWidth(),
            ) {
                items(count) { slot ->
                    val shape = MaterialTheme.shapes.large
                    ElevatedCard(
                        shape = shape,
                        colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                        modifier = Modifier.padding(horizontal = 12.dp).fillMaxWidth().layoutMorph(slot, shape),
                    ) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Line(0.5f, 10.dp)
                            Line(0.9f, 22.dp)
                            Line(0.7f, 22.dp)
                        }
                        if (variant(slot) != 3) {
                            SkeletonBlock(
                                Modifier.padding(horizontal = 12.dp).fillMaxWidth().aspectRatio(if (variant(slot) == 1) 1f else 1.5f),
                                RoundedCornerShape(16.dp),
                            )
                        }
                        Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            SkeletonBlock(Modifier.width(96.dp).height(20.dp), RoundedCornerShape(50))
                            SkeletonBlock(Modifier.width(56.dp).height(20.dp), RoundedCornerShape(50))
                        }
                    }
                }
            }
            FeedLayout.Gallery -> LazyVerticalStaggeredGrid(
                columns = StaggeredGridCells.Adaptive(160.dp),
                contentPadding = contentPadding,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalItemSpacing = 8.dp,
                userScrollEnabled = false,
                modifier = Modifier.padding(horizontal = 8.dp),
            ) {
                items(count) { slot ->
                    val shape = MaterialTheme.shapes.large
                    Surface(shape = shape, color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.layoutMorph(slot, shape)) {
                        SkeletonBlock(
                            Modifier.fillMaxWidth().aspectRatio(listOf(0.8f, 1.3f, 1f, 0.66f)[variant(slot)]),
                            RoundedCornerShape(0.dp),
                        )
                    }
                }
            }
        }
    }
}
