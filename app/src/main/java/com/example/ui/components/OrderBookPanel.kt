package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.OrderBookLevel
import com.example.data.model.OrderBookSnapshot
import com.example.ui.theme.BearishRed
import com.example.ui.theme.BearishRedBg
import com.example.ui.theme.BullishGreen
import com.example.ui.theme.BullishGreenBg
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.MonoPriceMedium
import com.example.ui.theme.MonoPriceSmall
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSecondary

@Composable
fun OrderBookPanel(
    orderBook: OrderBookSnapshot?,
    lastPrice: Double,
    isPositive: Boolean,
    rowsPerSide: Int = 7,
    onPriceClick: (Double) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Price(USDT)", style = MaterialTheme.typography.labelSmall, color = TextMuted)
            Text("Amount", style = MaterialTheme.typography.labelSmall, color = TextMuted)
        }

        val asks = orderBook?.asks?.takeLast(rowsPerSide) ?: emptyList()
        asks.forEach { level ->
            OrderBookRow(
                level = level,
                isAsk = true,
                onClick = { onPriceClick(level.price) }
            )
        }

        HorizontalDivider(color = HairlineBorder, modifier = Modifier.padding(vertical = 4.dp))
        Text(
            text = formatPrice(lastPrice),
            style = MonoPriceMedium,
            color = if (isPositive) BullishGreen else BearishRed,
            fontWeight = FontWeight.Bold,
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onPriceClick(lastPrice) }
                .padding(vertical = 3.dp)
        )
        HorizontalDivider(color = HairlineBorder, modifier = Modifier.padding(vertical = 4.dp))

        val bids = orderBook?.bids?.take(rowsPerSide) ?: emptyList()
        bids.forEach { level ->
            OrderBookRow(
                level = level,
                isAsk = false,
                onClick = { onPriceClick(level.price) }
            )
        }
    }
}

@Composable
private fun OrderBookRow(
    level: OrderBookLevel,
    isAsk: Boolean,
    onClick: () -> Unit
) {
    val textColor = if (isAsk) BearishRed else BullishGreen
    val barColor = if (isAsk) BearishRedBg else BullishGreenBg
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(22.dp)
            .clip(RoundedCornerShape(3.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .fillMaxWidth(level.depthRatio)
                .fillMaxHeight()
                .background(barColor)
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = formatPrice(level.price),
                style = MonoPriceSmall,
                fontSize = 11.sp,
                color = textColor
            )
            Text(
                text = formatQuantity(level.quantity),
                style = MonoPriceSmall,
                fontSize = 11.sp,
                color = TextSecondary,
                textAlign = TextAlign.End
            )
        }
    }
}
