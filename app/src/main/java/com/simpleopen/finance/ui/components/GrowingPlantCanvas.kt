package com.simpleopen.finance.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.simpleopen.finance.R
import com.simpleopen.finance.domain.model.PlantStage
import kotlin.math.cos
import kotlin.math.sin

/**
 * Minimalist 5-stage procedural growing plant rendered in Compose Canvas
 * using Simple Open semantic colors (adapts cleanly to Light, Dark, and AMOLED).
 */
@Composable
fun GrowingPlantCanvas(
    stage: PlantStage,
    percent: Int,
    modifier: Modifier = Modifier,
) {
    val plantDescription = stringResource(R.string.goals_plant_cd, percent)
    val potColor = MaterialTheme.colorScheme.outline
    val soilColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
    val stemColor = MaterialTheme.colorScheme.secondary
    val leafHighlight = MaterialTheme.colorScheme.secondary.copy(alpha = 0.72f)
    val bloomColor = MaterialTheme.colorScheme.tertiary
    val bloomCenter = MaterialTheme.colorScheme.primary

    val growthAnim by animateFloatAsState(
        targetValue = when (stage) {
            PlantStage.SEED -> 0.15f
            PlantStage.SPROUT -> 0.35f
            PlantStage.STEM -> 0.65f
            PlantStage.BUD -> 0.85f
            PlantStage.BLOOM -> 1.0f
        },
        animationSpec = spring(dampingRatio = 0.75f, stiffness = 220f),
        label = "plant_growth",
    )

    Canvas(
        modifier = modifier
            .size(72.dp)
            .semantics { contentDescription = plantDescription },
    ) {
        val w = size.width
        val h = size.height
        val cx = w * 0.5f
        val potTopY = h * 0.68f

        drawPotAndSoil(w = w, h = h, potTopY = potTopY, potColor = potColor, soilColor = soilColor)

        val baseY = potTopY - h * 0.06f
        if (stage == PlantStage.SEED) {
            drawOval(
                color = stemColor,
                topLeft = Offset(cx - w * 0.06f, baseY - h * 0.08f),
                size = Size(w * 0.12f, h * 0.09f),
            )
            return@Canvas
        }

        val stemTopY = baseY - (h * 0.44f * growthAnim)
        drawLine(
            color = stemColor,
            start = Offset(cx, baseY),
            end = Offset(cx, stemTopY),
            strokeWidth = 3.2.dp.toPx(),
            cap = StrokeCap.Round,
        )

        val lowerLeafY = baseY - (baseY - stemTopY) * 0.45f
        drawLeafPair(
            cx = cx,
            y = lowerLeafY,
            w = w,
            h = h,
            spreadX = 0.22f,
            tipX = 0.24f,
            liftY = 0.12f,
            leftColor = stemColor,
            rightColor = leafHighlight,
        )

        if (stage == PlantStage.STEM || stage == PlantStage.BUD || stage == PlantStage.BLOOM) {
            val upperLeafY = stemTopY + (baseY - stemTopY) * 0.28f
            drawLeafPair(
                cx = cx,
                y = upperLeafY,
                w = w,
                h = h,
                spreadX = 0.20f,
                tipX = 0.18f,
                liftY = 0.14f,
                leftColor = leafHighlight,
                rightColor = stemColor,
            )
        }

        if (stage == PlantStage.BUD) {
            drawOval(
                color = bloomColor,
                topLeft = Offset(cx - w * 0.07f, stemTopY - h * 0.11f),
                size = Size(w * 0.14f, h * 0.13f),
            )
        }

        if (stage == PlantStage.BLOOM) {
            drawBloomFlower(
                center = Offset(cx, stemTopY - h * 0.04f),
                width = w,
                petalColor = bloomColor,
                centerColor = bloomCenter,
            )
        }
    }
}

private fun DrawScope.drawPotAndSoil(
    w: Float,
    h: Float,
    potTopY: Float,
    potColor: Color,
    soilColor: Color,
) {
    val potBottomY = h * 0.92f
    val potPath = Path().apply {
        moveTo(w * 0.26f, potTopY)
        lineTo(w * 0.74f, potTopY)
        lineTo(w * 0.66f, potBottomY)
        lineTo(w * 0.34f, potBottomY)
        close()
    }
    drawPath(potPath, color = potColor)
    drawRoundRect(
        color = potColor,
        topLeft = Offset(w * 0.22f, potTopY - h * 0.06f),
        size = Size(w * 0.56f, h * 0.08f),
        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
    )
    drawOval(
        color = soilColor,
        topLeft = Offset(w * 0.30f, potTopY - h * 0.09f),
        size = Size(w * 0.40f, h * 0.06f),
    )
}

private fun DrawScope.drawLeafPair(
    cx: Float,
    y: Float,
    w: Float,
    h: Float,
    spreadX: Float,
    tipX: Float,
    liftY: Float,
    leftColor: Color,
    rightColor: Color,
) {
    val leftLeaf = Path().apply {
        moveTo(cx, y)
        quadraticTo(cx - w * spreadX, y - h * liftY, cx - w * tipX, y - h * 0.025f)
        quadraticTo(cx - w * 0.12f, y + h * 0.05f, cx, y)
        close()
    }
    val rightLeaf = Path().apply {
        moveTo(cx, y)
        quadraticTo(cx + w * spreadX, y - h * liftY, cx + w * tipX, y - h * 0.025f)
        quadraticTo(cx + w * 0.12f, y + h * 0.05f, cx, y)
        close()
    }
    drawPath(leftLeaf, color = leftColor)
    drawPath(rightLeaf, color = rightColor)
}

private fun DrawScope.drawBloomFlower(
    center: Offset,
    width: Float,
    petalColor: Color,
    centerColor: Color,
) {
    val petalRadius = width * 0.085f
    val offsetDist = width * 0.095f
    for (deg in 0 until 360 step 60) {
        val rad = Math.toRadians(deg.toDouble())
        val px = center.x + (cos(rad) * offsetDist).toFloat()
        val py = center.y + (sin(rad) * offsetDist).toFloat()
        drawCircle(color = petalColor, radius = petalRadius, center = Offset(px, py))
    }
    drawCircle(color = centerColor, radius = width * 0.065f, center = center)
}
