package com.simpleopen.finance.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.simpleopen.finance.R
import com.simpleopen.finance.domain.model.MoneyFormatter
import com.simpleopen.finance.domain.model.TransactionDetail
import com.simpleopen.finance.domain.model.TransactionType
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private const val DEFAULT_CATEGORY_COLOR = 0xFF3F51B5L
private const val TRANSFER_ICON_COLOR = 0xFF7D4E7DL

/** Shared transaction row used by both OverviewScreen and TransactionsScreen. */
@Composable
fun TransactionListItem(
    tx: TransactionDetail,
    currencyCode: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val dateLabel = Instant.ofEpochMilli(tx.timestampEpochMillis)
        .atZone(ZoneId.systemDefault())
        .toLocalDate()
        .format(DateTimeFormatter.ofPattern("d MMM", Locale.getDefault()))

    val iconKey = if (tx.type == TransactionType.TRANSFER) "transfer" else tx.categoryIconKey
    val iconColor = when (tx.type) {
        TransactionType.TRANSFER -> TRANSFER_ICON_COLOR
        else -> tx.categoryColorArgb ?: DEFAULT_CATEGORY_COLOR
    }

    val amountColor = when (tx.type) {
        TransactionType.INCOME -> MaterialTheme.colorScheme.secondary
        TransactionType.EXPENSE -> MaterialTheme.colorScheme.onSurface
        TransactionType.TRANSFER -> MaterialTheme.colorScheme.tertiary
    }
    val signedAmount = when (tx.type) {
        TransactionType.INCOME -> MoneyFormatter.formatMinor(tx.amountMinor, currencyCode, showPlusSign = true)
        TransactionType.EXPENSE -> "-${MoneyFormatter.formatMinor(tx.amountMinor, currencyCode)}"
        TransactionType.TRANSFER -> MoneyFormatter.formatMinor(tx.amountMinor, currencyCode)
    }

    val subtitle = when (tx.type) {
        TransactionType.TRANSFER -> "${tx.accountName} → ${tx.destinationAccountName.orEmpty()} · $dateLabel"
        else -> "${tx.accountName} · $dateLabel"
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        CategoryIconCircle(iconKey = iconKey, colorArgb = iconColor)
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = tx.title.ifBlank { tx.categoryName ?: stringResource(R.string.transactions_type_transfer) },
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                SpacePillBadge(space = tx.space)
            }
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!tx.originalCurrencyCode.isNullOrBlank() && tx.originalAmountMinor != null) {
                Text(
                    text = stringResource(
                        R.string.transactions_original_currency_badge,
                        MoneyFormatter.formatMinor(tx.originalAmountMinor, tx.originalCurrencyCode),
                        tx.originalCurrencyCode,
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
        TabularAmountText(
            text = signedAmount,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            color = amountColor,
        )
    }
}
