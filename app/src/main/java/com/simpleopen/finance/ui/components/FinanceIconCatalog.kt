package com.simpleopen.finance.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.BusinessCenter
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Check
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.simpleopen.finance.R
import com.simpleopen.finance.domain.model.AccountType

/** Maps icon keys and account types to Material Icons Extended vectors and suite-harmonized colors. */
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ColorPickerRow(
    selectedArgb: Long,
    onSelect: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = stringResource(R.string.categories_field_color),
            style = MaterialTheme.typography.labelLarge,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            FinanceIconCatalog.paletteColors.forEach { argb ->
                val isSelected = selectedArgb == argb
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(Color(argb))
                        .then(
                            if (isSelected) {
                                Modifier.border(2.5.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                            } else {
                                Modifier
                            },
                        )
                        .clickable { onSelect(argb) },
                    contentAlignment = Alignment.Center,
                ) {
                    if (isSelected) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}
