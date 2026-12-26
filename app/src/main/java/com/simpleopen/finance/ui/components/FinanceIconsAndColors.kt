package com.simpleopen.finance.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.BusinessCenter
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Fastfood
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocalGroceryStore
import androidx.compose.material.icons.rounded.MedicalServices
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.simpleopen.finance.R
import com.simpleopen.finance.domain.model.AccountType
import com.simpleopen.finance.domain.model.CategorySpending
import com.simpleopen.finance.domain.model.LedgerSpace
import com.simpleopen.finance.domain.model.PlantStage
import com.simpleopen.finance.domain.model.SpaceFilter
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

object FinanceIconCatalog {
    val categoryIcons: List<Pair<String, ImageVector>> = listOf(
        "food" to Icons.Rounded.Fastfood,
        "groceries" to Icons.Rounded.LocalGroceryStore,
        "transport" to Icons.Rounded.DirectionsCar,
        "housing" to Icons.Rounded.Home,
        "health" to Icons.Rounded.MedicalServices,
        "leisure" to Icons.Rounded.Movie,
        "shopping" to Icons.Rounded.ShoppingBag,
        "office" to Icons.Rounded.Work,
        "taxes" to Icons.AutoMirrored.Rounded.ReceiptLong,
        "salary" to Icons.Rounded.Payments,
        "freelance" to Icons.Rounded.BusinessCenter,
        "other_income" to Icons.AutoMirrored.Rounded.TrendingUp,
        "savings" to Icons.Rounded.Savings,
        "wallet" to Icons.Rounded.AccountBalanceWallet,
        "category" to Icons.Rounded.Category,
    )

    val paletteColors: List<Long> = listOf(
        0xFF3F51B5L, // Indigo
        0xFF006A6AL, // Teal
        0xFF7D4E7DL, // Plum
        0xFFE65100L, // Deep Orange
        0xFF2E7D32L, // Forest Green
        0xFF0277BDL, // Ocean Blue
        0xFFC62828L, // Crimson
        0xFFAD1457L, // Berry
        0xFF5D4037L, // Warm Brown
        0xFF455A64L, // Slate
    )

    fun resolveIcon(key: String?): ImageVector = when (key) {
        "food" -> Icons.Rounded.Fastfood
        "groceries" -> Icons.Rounded.LocalGroceryStore
        "transport" -> Icons.Rounded.DirectionsCar
        "housing" -> Icons.Rounded.Home
        "health" -> Icons.Rounded.MedicalServices
        "leisure" -> Icons.Rounded.Movie
        "shopping" -> Icons.Rounded.ShoppingBag
        "office", "work" -> Icons.Rounded.Work
        "taxes" -> Icons.AutoMirrored.Rounded.ReceiptLong
        "salary", "cash" -> Icons.Rounded.Payments
        "freelance" -> Icons.Rounded.BusinessCenter
        "other_income", "investment" -> Icons.AutoMirrored.Rounded.TrendingUp
        "savings" -> Icons.Rounded.Savings
        "bank", "checking" -> Icons.Rounded.AccountBalance
        "credit" -> Icons.Rounded.CreditCard
        "transfer" -> Icons.Rounded.SwapHoriz
        "wallet" -> Icons.Rounded.AccountBalanceWallet
        else -> Icons.Rounded.Category
    }

    fun iconForAccountType(type: AccountType): ImageVector = when (type) {
        AccountType.CASH -> Icons.Rounded.Payments
        AccountType.CHECKING -> Icons.Rounded.AccountBalance
        AccountType.SAVINGS -> Icons.Rounded.Savings
        AccountType.CREDIT -> Icons.Rounded.CreditCard
        AccountType.INVESTMENT -> Icons.AutoMirrored.Rounded.TrendingUp
        AccountType.OTHER -> Icons.Rounded.AccountBalanceWallet
    }
}

@Composable
fun TabularAmountText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.titleMedium,
    color: Color = MaterialTheme.colorScheme.onSurface,
    maxLines: Int = 1,
) {
    Text(
        text = text,
        modifier = modifier,
        style = style.copy(fontFeatureSettings = "tnum"),
        color = color,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
fun SpaceSegmentedFilter(
    selected: SpaceFilter,
    onSelected: (SpaceFilter) -> Unit,
    modifier: Modifier = Modifier,
) {
    val options = listOf(
        SpaceFilter.ALL to stringResource(R.string.space_all),
        SpaceFilter.PERSONAL to stringResource(R.string.space_personal),
        SpaceFilter.PROFESSIONAL to stringResource(R.string.space_professional),
    )
    SingleChoiceSegmentedButtonRow(
        modifier = modifier
            .fillMaxWidth()
            .testTag("space_filter_row"),
    ) {
        options.forEachIndexed { index, (filter, label) ->
            SegmentedButton(
                selected = selected == filter,
                onClick = { onSelected(filter) },
                shape = SegmentedButtonDefaults.itemShape(index = index, count = options.size),
                modifier = Modifier.testTag("space_filter_${filter.name.lowercase()}"),
            ) {
                Text(
                    text = label,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
fun SpacePillBadge(
    space: LedgerSpace,
    modifier: Modifier = Modifier,
) {
    val container = if (space == LedgerSpace.PROFESSIONAL) {
        MaterialTheme.colorScheme.tertiaryContainer
    } else {
        MaterialTheme.colorScheme.primaryContainer
    }
    val content = if (space == LedgerSpace.PROFESSIONAL) {
        MaterialTheme.colorScheme.onTertiaryContainer
    } else {
        MaterialTheme.colorScheme.onPrimaryContainer
    }
    val label = if (space == LedgerSpace.PROFESSIONAL) {
        stringResource(R.string.space_professional)
    } else {
        stringResource(R.string.space_personal)
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(container)
            .padding(horizontal = 6.dp, vertical = 2.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = content,
            maxLines = 1,
        )
    }
}

@Composable
fun MonthSelectorRow(
    selectedMonth: YearMonth,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val locale = Locale.getDefault()
    val monthLabel = selectedMonth
        .format(DateTimeFormatter.ofPattern("MMMM yyyy", locale))
        .replaceFirstChar { if (it.isLowerCase()) it.titlecase(locale) else it.toString() }

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        IconButton(
            onClick = onPrevious,
            modifier = Modifier.testTag("prev_month_button"),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                contentDescription = stringResource(R.string.action_prev_month),
            )
        }
        Text(
            text = monthLabel,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        IconButton(
            onClick = onNext,
            modifier = Modifier.testTag("next_month_button"),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = stringResource(R.string.action_next_month),
            )
        }
    }
}

@Composable
fun CategoryIconCircle(
    iconKey: String?,
    colorArgb: Long,
    size: Dp = 40.dp,
    modifier: Modifier = Modifier,
) {
    val tintColor = Color(colorArgb)
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(tintColor.copy(alpha = 0.16f)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = FinanceIconCatalog.resolveIcon(iconKey),
            contentDescription = null,
            tint = tintColor,
            modifier = Modifier.size(size * 0.55f),
        )
    }
}

@Composable
fun DonutSpendingChart(
    items: List<CategorySpending>,
    totalFormatted: String,
    modifier: Modifier = Modifier,
) {
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
    val progress by animateFloatAsState(
        targetValue = 1f,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = 260f),
        label = "donut_progress",
    )

    Box(
        modifier = modifier.size(168.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(168.dp)) {
            val strokeWidth = 22.dp.toPx()
            val diameter = size.minDimension - strokeWidth
            val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
            val arcSize = Size(diameter, diameter)

            drawArc(
                color = trackColor,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Butt),
            )

            var startAngle = -90f
            items.forEach { item ->
                val sweep = (item.share * 360f * progress).coerceAtLeast(2f)
                drawArc(
                    color = Color(item.colorArgb),
                    startAngle = startAngle,
                    sweepAngle = (sweep - 2f).coerceAtLeast(1f),
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Butt),
                )
                startAngle += sweep
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = stringResource(R.string.overview_expense),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            TabularAmountText(
                text = totalFormatted,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
fun IncomeExpenseBarChart(
    incomeMinor: Long,
    expenseMinor: Long,
    incomeLabel: String,
    expenseLabel: String,
    modifier: Modifier = Modifier,
) {
    val maxVal = maxOf(incomeMinor, expenseMinor, 1L).toFloat()
    val incomeFraction by animateFloatAsState(
        targetValue = (incomeMinor / maxVal).coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = 0.85f, stiffness = 300f),
        label = "income_bar",
    )
    val expenseFraction by animateFloatAsState(
        targetValue = (expenseMinor / maxVal).coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = 0.85f, stiffness = 300f),
        label = "expense_bar",
    )

    val incomeColor = MaterialTheme.colorScheme.secondary
    val expenseColor = MaterialTheme.colorScheme.error
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        BarRow(
            title = stringResource(R.string.overview_income),
            valueText = incomeLabel,
            fraction = incomeFraction,
            fillColor = incomeColor,
            trackColor = trackColor,
        )
        BarRow(
            title = stringResource(R.string.overview_expense),
            valueText = expenseLabel,
            fraction = expenseFraction,
            fillColor = expenseColor,
            trackColor = trackColor,
        )
    }
}

@Composable
private fun BarRow(
    title: String,
    valueText: String,
    fraction: Float,
    fillColor: Color,
    trackColor: Color,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            TabularAmountText(
                text = valueText,
                style = MaterialTheme.typography.titleSmall,
                color = fillColor,
            )
        }
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp),
        ) {
            val radius = CornerRadius(size.height / 2f, size.height / 2f)
            drawRoundRect(
                color = trackColor,
                size = size,
                cornerRadius = radius,
            )
            if (fraction > 0f) {
                drawRoundRect(
                    color = fillColor,
                    size = Size(width = (size.width * fraction).coerceAtLeast(size.height), height = size.height),
                    cornerRadius = radius,
                )
            }
        }
    }
}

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
    val plantCd = stringResource(R.string.goals_plant_cd, percent)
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
            .semantics { contentDescription = plantCd },
    ) {
        val w = size.width
        val h = size.height
        val cx = w * 0.5f

        // Minimalist geometric pot at bottom
        val potTopY = h * 0.68f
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
        // Soil dome
        drawOval(
            color = soilColor,
            topLeft = Offset(w * 0.30f, potTopY - h * 0.09f),
            size = Size(w * 0.40f, h * 0.06f),
        )

        val baseY = potTopY - h * 0.06f

        if (stage == PlantStage.SEED) {
            // Seed nestled in soil
            drawOval(
                color = stemColor,
                topLeft = Offset(cx - w * 0.06f, baseY - h * 0.08f),
                size = Size(w * 0.12f, h * 0.09f),
            )
            return@Canvas
        }

        // Stem grows upward with growthAnim
        val stemTopY = baseY - (h * 0.44f * growthAnim)
        drawLine(
            color = stemColor,
            start = Offset(cx, baseY),
            end = Offset(cx, stemTopY),
            strokeWidth = 3.2.dp.toPx(),
            cap = StrokeCap.Round,
        )

        // Lower pair of leaves (Sprout and beyond)
        val lowerLeafY = baseY - (baseY - stemTopY) * 0.45f
        val leftLeaf = Path().apply {
            moveTo(cx, lowerLeafY)
            quadraticTo(cx - w * 0.22f, lowerLeafY - h * 0.12f, cx - w * 0.24f, lowerLeafY - h * 0.02f)
            quadraticTo(cx - w * 0.14f, lowerLeafY + h * 0.06f, cx, lowerLeafY)
            close()
        }
        val rightLeaf = Path().apply {
            moveTo(cx, lowerLeafY)
            quadraticTo(cx + w * 0.22f, lowerLeafY - h * 0.12f, cx + w * 0.24f, lowerLeafY - h * 0.02f)
            quadraticTo(cx + w * 0.14f, lowerLeafY + h * 0.06f, cx, lowerLeafY)
            close()
        }
        drawPath(leftLeaf, color = stemColor)
        drawPath(rightLeaf, color = leafHighlight)

        // Upper pair of leaves (Stem, Bud, Bloom)
        if (stage == PlantStage.STEM || stage == PlantStage.BUD || stage == PlantStage.BLOOM) {
            val upperLeafY = stemTopY + (baseY - stemTopY) * 0.28f
            val upperLeft = Path().apply {
                moveTo(cx, upperLeafY)
                quadraticTo(cx - w * 0.20f, upperLeafY - h * 0.14f, cx - w * 0.18f, upperLeafY - h * 0.03f)
                quadraticTo(cx - w * 0.10f, upperLeafY + h * 0.04f, cx, upperLeafY)
                close()
            }
            val upperRight = Path().apply {
                moveTo(cx, upperLeafY)
                quadraticTo(cx + w * 0.20f, upperLeafY - h * 0.14f, cx + w * 0.18f, upperLeafY - h * 0.03f)
                quadraticTo(cx + w * 0.10f, upperLeafY + h * 0.04f, cx, upperLeafY)
                close()
            }
            drawPath(upperLeft, color = leafHighlight)
            drawPath(upperRight, color = stemColor)
        }

        // Bud (Bud stage)
        if (stage == PlantStage.BUD) {
            drawOval(
                color = bloomColor,
                topLeft = Offset(cx - w * 0.07f, stemTopY - h * 0.11f),
                size = Size(w * 0.14f, h * 0.13f),
            )
        }

        // Full geometric flower (Bloom stage — 100%+)
        if (stage == PlantStage.BLOOM) {
            val flowerCenter = Offset(cx, stemTopY - h * 0.04f)
            val petalRadius = w * 0.085f
            val offsetDist = w * 0.095f
            val angles = listOf(0.0, 60.0, 120.0, 180.0, 240.0, 300.0)
            for (deg in angles) {
                val rad = Math.toRadians(deg)
                val px = flowerCenter.x + (kotlin.math.cos(rad) * offsetDist).toFloat()
                val py = flowerCenter.y + (kotlin.math.sin(rad) * offsetDist).toFloat()
                drawCircle(color = bloomColor, radius = petalRadius, center = Offset(px, py))
            }
            drawCircle(color = bloomCenter, radius = w * 0.065f, center = flowerCenter)
        }
    }
}
