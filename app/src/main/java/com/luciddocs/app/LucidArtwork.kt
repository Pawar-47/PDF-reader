package com.luciddocs.app

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/**
 * Atmospheric backdrop inspired by the ClearBoost glass language: a quiet pearl/obsidian field
 * with soft cool and warm light folds. It sits once behind a screen, never per card.
 */
@Composable
fun LucidBackdrop(modifier: Modifier = Modifier) {
    val palette = LucidTheme.palette
    val dark = palette.background.luminance() < 0.45f
    Canvas(modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        drawRect(Brush.verticalGradient(listOf(palette.background, palette.backgroundSecondary, palette.background)))
        drawCircle(
            brush = Brush.radialGradient(
                listOf(palette.primary.copy(alpha = if (dark) 0.24f else 0.11f), Color.Transparent),
                center = Offset(w * 0.14f, h * 0.26f),
                radius = w * 0.92f,
            ),
            radius = w * 0.92f,
            center = Offset(w * 0.14f, h * 0.26f),
        )
        drawCircle(
            brush = Brush.radialGradient(
                listOf(palette.gradientStart.copy(alpha = if (dark) 0.16f else 0.15f), Color.Transparent),
                center = Offset(w * 0.90f, h * 0.22f),
                radius = w * 0.82f,
            ),
            radius = w * 0.82f,
            center = Offset(w * 0.90f, h * 0.22f),
        )
        drawCircle(
            brush = Brush.radialGradient(
                listOf(palette.warning.copy(alpha = if (dark) 0.10f else 0.07f), Color.Transparent),
                center = Offset(w * 0.80f, h * 0.80f),
                radius = w * 0.86f,
            ),
            radius = w * 0.86f,
            center = Offset(w * 0.80f, h * 0.80f),
        )
    }
}

/**
 * Reference home hero: a mountain-lake scene with a deep navy scrim and the brand promise.
 * Painted with Compose vectors so it stays sharp, offline and lightweight.
 */
@Composable
fun MountainLakeHero(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = MaterialTheme.shapes.large
    val description = "Open a document. Your Documents. Your Control. Powerful. Private. Offline."
    Surface(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .height(LucidSpace.heroHeight)
            .semantics {
                role = Role.Button
                contentDescription = description
            },
        shape = shape,
        color = Color.Transparent,
        shadowElevation = 3.dp,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(shape),
        ) {
            Canvas(Modifier.matchParentSize()) {
                val w = size.width
                val h = size.height
                drawRect(
                    Brush.verticalGradient(
                        colors = listOf(Color(0xFF3F9BE0), Color(0xFF93D0F4), Color(0xFFE6F4FF)),
                        endY = h * 0.62f,
                    ),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(Color(0x88FFF3C4), Color.Transparent),
                        center = Offset(w * 0.78f, h * 0.20f),
                        radius = h * 0.42f,
                    ),
                    radius = h * 0.42f,
                    center = Offset(w * 0.78f, h * 0.20f),
                )
                // Distant blue range.
                val far = Path().apply {
                    moveTo(0f, h * 0.62f)
                    lineTo(w * 0.10f, h * 0.44f)
                    lineTo(w * 0.18f, h * 0.51f)
                    lineTo(w * 0.34f, h * 0.22f)
                    lineTo(w * 0.43f, h * 0.37f)
                    lineTo(w * 0.53f, h * 0.29f)
                    lineTo(w * 0.67f, h * 0.52f)
                    lineTo(w * 0.80f, h * 0.34f)
                    lineTo(w, h * 0.54f)
                    lineTo(w, h * 0.66f)
                    lineTo(0f, h * 0.66f)
                    close()
                }
                drawPath(
                    far,
                    Brush.verticalGradient(
                        listOf(Color(0xFF86A9D6), Color(0xFF476C9C)),
                        startY = h * 0.20f,
                        endY = h * 0.66f,
                    ),
                )
                // Snow caps.
                val snowLeft = Path().apply {
                    moveTo(w * 0.34f, h * 0.22f)
                    lineTo(w * 0.395f, h * 0.315f)
                    lineTo(w * 0.37f, h * 0.30f)
                    lineTo(w * 0.34f, h * 0.35f)
                    lineTo(w * 0.315f, h * 0.30f)
                    lineTo(w * 0.29f, h * 0.31f)
                    close()
                }
                drawPath(snowLeft, Color(0xE6FFFFFF))
                val snowRight = Path().apply {
                    moveTo(w * 0.80f, h * 0.34f)
                    lineTo(w * 0.845f, h * 0.415f)
                    lineTo(w * 0.82f, h * 0.40f)
                    lineTo(w * 0.80f, h * 0.44f)
                    lineTo(w * 0.775f, h * 0.40f)
                    lineTo(w * 0.755f, h * 0.415f)
                    close()
                }
                drawPath(snowRight, Color(0xCCFFFFFF))
                // Near ridge.
                val near = Path().apply {
                    moveTo(0f, h * 0.64f)
                    lineTo(w * 0.16f, h * 0.53f)
                    lineTo(w * 0.30f, h * 0.62f)
                    lineTo(w * 0.48f, h * 0.47f)
                    lineTo(w * 0.62f, h * 0.60f)
                    lineTo(w * 0.78f, h * 0.50f)
                    lineTo(w, h * 0.62f)
                    lineTo(w, h * 0.68f)
                    lineTo(0f, h * 0.68f)
                    close()
                }
                drawPath(
                    near,
                    Brush.verticalGradient(
                        listOf(Color(0xFF2B5E82), Color(0xFF173B55)),
                        startY = h * 0.45f,
                        endY = h * 0.68f,
                    ),
                )
                // Lake.
                drawRect(
                    brush = Brush.verticalGradient(
                        listOf(Color(0xFF2E7DA5), Color(0xFF123B57)),
                        startY = h * 0.66f,
                        endY = h,
                    ),
                    topLeft = Offset(0f, h * 0.66f),
                    size = Size(w, h * 0.34f),
                )
                drawRect(
                    color = Color(0x33E0F2FE),
                    topLeft = Offset(w * 0.18f, h * 0.74f),
                    size = Size(w * 0.30f, 1.5.dp.toPx()),
                )
                drawRect(
                    color = Color(0x26E0F2FE),
                    topLeft = Offset(w * 0.52f, h * 0.80f),
                    size = Size(w * 0.28f, 1.5.dp.toPx()),
                )
                // Forest banks.
                val leftTrees = Path().apply {
                    moveTo(0f, h * 0.60f)
                    lineTo(w * 0.07f, h * 0.50f)
                    lineTo(w * 0.12f, h * 0.60f)
                    lineTo(w * 0.17f, h * 0.55f)
                    lineTo(w * 0.23f, h * 0.66f)
                    lineTo(w * 0.27f, h * 0.62f)
                    lineTo(w * 0.30f, h * 0.72f)
                    lineTo(w * 0.12f, h * 0.74f)
                    lineTo(0f, h * 0.70f)
                    close()
                }
                drawPath(leftTrees, Color(0xFF0C2B25))
                val rightTrees = Path().apply {
                    moveTo(w, h * 0.58f)
                    lineTo(w * 0.93f, h * 0.48f)
                    lineTo(w * 0.87f, h * 0.60f)
                    lineTo(w * 0.82f, h * 0.55f)
                    lineTo(w * 0.76f, h * 0.68f)
                    lineTo(w * 0.70f, h * 0.63f)
                    lineTo(w * 0.66f, h * 0.74f)
                    lineTo(w * 0.88f, h * 0.72f)
                    lineTo(w, h * 0.68f)
                    close()
                }
                drawPath(rightTrees, Color(0xFF0A241F))
                // Bottom scrim for legible white text.
                drawRect(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color(0x660F172A), Color(0xE60F172A)),
                        startY = h * 0.20f,
                        endY = h,
                    ),
                )
            }
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 18.dp, end = 74.dp, bottom = 16.dp),
            ) {
                Text(
                    text = "Your Documents.",
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "Your Control.",
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Powerful. Private. Offline.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.84f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 16.dp, bottom = 16.dp)
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(Color.White),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.ArrowForward,
                    contentDescription = null,
                    tint = Color(0xFF0F172A),
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}
