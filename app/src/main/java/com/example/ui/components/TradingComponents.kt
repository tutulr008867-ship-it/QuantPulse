package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingDown
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.CurrencyBitcoin
import androidx.compose.material.icons.rounded.CurrencyExchange
import androidx.compose.material.icons.rounded.Diamond
import androidx.compose.material.icons.rounded.LocalGasStation
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.domain.model.AssetClass
import com.example.domain.model.Candle
import com.example.domain.model.FeedStatus
import com.example.domain.model.SignalDirection
import com.example.domain.model.TradeSignal
import com.example.domain.model.ZoneType
import com.example.ui.theme.MonoNumberStyle
import com.example.ui.theme.QuantTheme
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun AuroraBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val tradingColors = QuantTheme.tradingColors
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        tradingColors.auroraTopRight,
                        tradingColors.auroraMidRight,
                        tradingColors.auroraBottom
                    )
                )
            )
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(tradingColors.auroraTopLeft.copy(alpha = 0.85f), Color.Transparent),
                    center = Offset(size.width * 0.12f, size.height * 0.08f),
                    radius = size.maxDimension * 0.55f
                ),
                radius = size.maxDimension * 0.55f,
                center = Offset(size.width * 0.12f, size.height * 0.08f)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(tradingColors.activeBlue.copy(alpha = 0.14f), Color.Transparent),
                    center = Offset(size.width * 0.88f, size.height * 0.44f),
                    radius = size.maxDimension * 0.48f
                ),
                radius = size.maxDimension * 0.48f,
                center = Offset(size.width * 0.88f, size.height * 0.44f)
            )
        }
        content()
    }
}

@Composable
fun GlassPanel(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 18.dp,
    borderColor: Color = QuantTheme.tradingColors.glassBorder,
    content: @Composable BoxScope.() -> Unit
) {
    val tradingColors = QuantTheme.tradingColors
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(cornerRadius))
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        tradingColors.glassSurface,
                        MaterialTheme.colorScheme.surface.copy(alpha = 0.78f)
                    )
                )
            )
            .border(1.dp, borderColor, RoundedCornerShape(cornerRadius)),
        content = content
    )
}

@Composable
fun AssetSymbolAvatar(
    symbol: String,
    assetClass: AssetClass,
    size: Dp = 32.dp,
    modifier: Modifier = Modifier
) {
    val tradingColors = QuantTheme.tradingColors
    val (bg, iconTint, icon) = when (assetClass) {
        AssetClass.FOREX -> Triple(tradingColors.activeBlue.copy(alpha = 0.22f), tradingColors.activeBlue, Icons.Rounded.CurrencyExchange)
        AssetClass.METAL -> Triple(tradingColors.brandGold.copy(alpha = 0.24f), tradingColors.brandGold, Icons.Rounded.Diamond)
        AssetClass.ENERGY -> Triple(tradingColors.fvgBearish.copy(alpha = 0.22f), tradingColors.fvgBearish, Icons.Rounded.LocalGasStation)
        AssetClass.CRYPTO -> Triple(tradingColors.rsiLine.copy(alpha = 0.22f), tradingColors.rsiLine, Icons.Rounded.CurrencyBitcoin)
    }
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(bg)
            .border(1.dp, iconTint.copy(alpha = 0.55f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        if (symbol.startsWith("XAG")) {
            Text(
                text = "Ag",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold
            )
        } else {
            Icon(
                imageVector = icon,
                contentDescription = assetClass.label,
                tint = iconTint,
                modifier = Modifier.size(size * 0.56f)
            )
        }
    }
}

@Composable
fun AssetClassBadge(assetClass: AssetClass, modifier: Modifier = Modifier) {
    val tradingColors = QuantTheme.tradingColors
    val tint = when (assetClass) {
        AssetClass.FOREX -> tradingColors.activeBlue
        AssetClass.METAL -> tradingColors.brandGold
        AssetClass.ENERGY -> tradingColors.fvgBearish
        AssetClass.CRYPTO -> tradingColors.rsiLine
    }
    Surface(
        color = tint.copy(alpha = 0.16f),
        shape = RoundedCornerShape(6.dp),
        modifier = modifier
    ) {
        Text(
            text = assetClass.shortCode,
            style = MaterialTheme.typography.labelSmall,
            color = tint,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
        )
    }
}

@Composable
fun MarketStatusPill(feedStatus: FeedStatus, modifier: Modifier = Modifier) {
    val tradingColors = QuantTheme.tradingColors
    val tint = when (feedStatus) {
        FeedStatus.LIVE -> tradingColors.bullish
        FeedStatus.SYNCED -> tradingColors.activeBlue
        FeedStatus.CLOSED -> tradingColors.brandGold
        FeedStatus.CACHED -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(
        color = tint.copy(alpha = 0.16f),
        shape = RoundedCornerShape(50),
        modifier = modifier.border(0.8.dp, tint.copy(alpha = 0.55f), RoundedCornerShape(50))
    ) {
        Text(
            text = feedStatus.label,
            style = MaterialTheme.typography.labelSmall,
            color = tint,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
        )
    }
}

@Composable
fun SignalDirectionBadge(direction: SignalDirection, modifier: Modifier = Modifier) {
    val tradingColors = QuantTheme.tradingColors
    val (bg, fg) = when (direction) {
        SignalDirection.STRONG_BUY -> tradingColors.bullish to Color(0xFF002114)
        SignalDirection.BUY -> tradingColors.bullish.copy(alpha = 0.22f) to tradingColors.bullish
        SignalDirection.NEUTRAL -> tradingColors.neutralBadge to MaterialTheme.colorScheme.onSurfaceVariant
        SignalDirection.SELL -> tradingColors.bearish.copy(alpha = 0.22f) to tradingColors.bearish
        SignalDirection.STRONG_SELL -> tradingColors.bearish to Color.White
    }
    Surface(
        color = bg,
        shape = RoundedCornerShape(8.dp),
        modifier = modifier
    ) {
        Text(
            text = direction.label,
            style = MaterialTheme.typography.labelSmall,
            color = fg,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun SignalConfidencePill(
    signal: TradeSignal,
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    val tradingColors = QuantTheme.tradingColors
    val isBuy = signal.direction == SignalDirection.BUY || signal.direction == SignalDirection.STRONG_BUY
    val isSell = signal.direction == SignalDirection.SELL || signal.direction == SignalDirection.STRONG_SELL
    val accent = when {
        isBuy -> tradingColors.bullish
        isSell -> tradingColors.bearish
        else -> tradingColors.activeBlue
    }
    Surface(
        color = accent.copy(alpha = 0.20f),
        shape = RoundedCornerShape(50),
        modifier = modifier.border(1.dp, accent.copy(alpha = 0.65f), RoundedCornerShape(50))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = if (compact) 8.dp else 11.dp, vertical = if (compact) 3.dp else 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (!compact) {
                Icon(
                    imageVector = if (isSell) Icons.AutoMirrored.Rounded.TrendingDown else Icons.AutoMirrored.Rounded.TrendingUp,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(14.dp)
                )
            }
            Text(
                text = if (compact) "${signal.confidence}% CONFIDENCE" else "${signal.direction.label} • ${signal.confidence}% CONFIDENCE",
                style = MaterialTheme.typography.labelSmall.merge(MonoNumberStyle),
                color = accent,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun ZonePill(zone: ZoneType, pct: Float, modifier: Modifier = Modifier) {
    val tradingColors = QuantTheme.tradingColors
    val color = when (zone) {
        ZoneType.DISCOUNT -> tradingColors.bullish
        ZoneType.EQUILIBRIUM -> tradingColors.equilibriumLine
        ZoneType.PREMIUM -> tradingColors.bearish
    }
    Surface(
        color = color.copy(alpha = 0.16f),
        shape = RoundedCornerShape(6.dp),
        modifier = modifier.border(0.8.dp, color.copy(alpha = 0.45f), RoundedCornerShape(6.dp))
    ) {
        Text(
            text = "${zone.label} ${pct.roundToInt()}%",
            style = MaterialTheme.typography.labelSmall,
            color = color,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
        )
    }
}

@Composable
fun PremiumDiscountMeter(
    pct: Float,
    zone: ZoneType,
    modifier: Modifier = Modifier
) {
    val tradingColors = QuantTheme.tradingColors
    val clamped = pct.coerceIn(0f, 100f)
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("DISCOUNT (BUY)", style = MaterialTheme.typography.labelSmall, color = tradingColors.bullish)
            Text("EQ 50%", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("PREMIUM (SELL)", style = MaterialTheme.typography.labelSmall, color = tradingColors.bearish)
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.5f)
                    .fillMaxHeight()
                    .background(tradingColors.bullish.copy(alpha = 0.28f))
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.5f)
                    .fillMaxHeight()
                    .align(Alignment.CenterEnd)
                    .background(tradingColors.bearish.copy(alpha = 0.28f))
            )
            val markerFraction = (clamped / 100f).coerceIn(0.03f, 0.97f)
            Row(modifier = Modifier.fillMaxWidth().fillMaxHeight(), verticalAlignment = Alignment.CenterVertically) {
                if (markerFraction > 0f) Spacer(Modifier.weight(markerFraction))
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(
                            when (zone) {
                                ZoneType.DISCOUNT -> tradingColors.bullish
                                ZoneType.EQUILIBRIUM -> MaterialTheme.colorScheme.onSurface
                                ZoneType.PREMIUM -> tradingColors.bearish
                            }
                        )
                        .border(1.5.dp, MaterialTheme.colorScheme.surface, CircleShape)
                )
                if (1f - markerFraction > 0f) Spacer(Modifier.weight((1f - markerFraction).coerceAtLeast(0.01f)))
            }
        }
    }
}

@Composable
fun MiniSparkline(
    candles: List<Candle>,
    positive: Boolean,
    showAreaFill: Boolean = false,
    modifier: Modifier = Modifier
) {
    val tradingColors = QuantTheme.tradingColors
    val lineColor by animateColorAsState(
        targetValue = if (positive) tradingColors.bullish else tradingColors.bearish,
        label = "sparkColor"
    )
    Canvas(modifier = modifier) {
        if (candles.size < 2) return@Canvas
        val closes = candles.takeLast(24).map { it.close }
        val minVal = closes.minOrNull() ?: return@Canvas
        val maxVal = closes.maxOrNull() ?: return@Canvas
        val range = (maxVal - minVal).coerceAtLeast(1e-9)
        val path = Path()
        val fillPath = Path()
        closes.forEachIndexed { idx, value ->
            val x = (idx.toFloat() / (closes.size - 1).coerceAtLeast(1)) * size.width
            val y = size.height - (((value - minVal) / range).toFloat() * size.height)
            if (idx == 0) {
                path.moveTo(x, y)
                fillPath.moveTo(x, size.height)
                fillPath.lineTo(x, y)
            } else {
                path.lineTo(x, y)
                fillPath.lineTo(x, y)
            }
        }
        if (showAreaFill) {
            fillPath.lineTo(size.width, size.height)
            fillPath.close()
            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(lineColor.copy(alpha = 0.28f), lineColor.copy(alpha = 0.0f))
                )
            )
        }
        drawPath(path = path, color = lineColor, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round))
    }
}

fun formatUsd(value: Double): String {
    val absVal = kotlin.math.abs(value)
    val sign = if (value < 0) "-" else ""
    return when {
        absVal >= 1_000_000 -> String.format(Locale.US, "%s$%.2fM", sign, absVal / 1_000_000.0)
        absVal >= 1_000 -> String.format(Locale.US, "%s$%,.2f", sign, absVal)
        else -> String.format(Locale.US, "%s$%.2f", sign, absVal)
    }
}

fun formatCompactNumber(value: Double): String {
    val absVal = kotlin.math.abs(value)
    val sign = if (value < 0) "-" else ""
    return when {
        absVal >= 1_000_000_000 -> String.format(Locale.US, "%s%.2fB", sign, absVal / 1_000_000_000.0)
        absVal >= 1_000_000 -> String.format(Locale.US, "%s%.2fM", sign, absVal / 1_000_000.0)
        absVal >= 1_000 -> String.format(Locale.US, "%s%.1fK", sign, absVal / 1_000.0)
        else -> String.format(Locale.US, "%s%.0f", sign, absVal)
    }
}

fun formatRelativeTime(timestampMs: Long): String {
    val diffSec = ((System.currentTimeMillis() - timestampMs) / 1000L).coerceAtLeast(0L)
    return when {
        diffSec < 60 -> "${diffSec}s ago"
        diffSec < 3600 -> "${diffSec / 60}m ago"
        diffSec < 86400 -> "${diffSec / 3600}h ago"
        else -> "${diffSec / 86400}d ago"
    }
}
