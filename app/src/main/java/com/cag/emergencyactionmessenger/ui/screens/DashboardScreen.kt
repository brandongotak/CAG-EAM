package com.cag.emergencyactionmessenger.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cag.emergencyactionmessenger.data.CategorySummary
import com.cag.emergencyactionmessenger.data.EamContributor
import com.cag.emergencyactionmessenger.ui.AppViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// Aggregate label → color
private fun labelColor(label: String): Color = when (label) {
    "GREEN+"  -> Color(0xFF1B5E20)
    "GREEN"   -> Color(0xFF388E3C)
    "YELLOW"  -> Color(0xFFF9A825)
    "ORANGE"  -> Color(0xFFE65100)
    else      -> Color(0xFFD32F2F) // RED
}

private val timeFmt = SimpleDateFormat("HH:mm", Locale.US)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(viewModel: AppViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.dashboardState.collectAsState()
    var detailCategory by remember { mutableStateOf<CategorySummary?>(null) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Header row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "EAM Dashboard",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    "${state.totalEams} EAM${if (state.totalEams != 1) "s" else ""}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                state.lastUpdateMillis?.let { ts ->
                    Text(
                        "Updated ${timeFmt.format(Date(ts))}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        Text(
            "Team Status",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary
        )

        if (state.isEmpty) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 48.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "No received EAMs counted yet.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        } else {
            // 2-column grid of 6 cards
            state.categories.chunked(2).forEach { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    pair.forEach { cat ->
                        StatusGaugeCard(
                            summary = cat,
                            modifier = Modifier.weight(1f),
                            onClick = { detailCategory = cat }
                        )
                    }
                    // If odd number of categories, fill remaining space
                    if (pair.size < 2) Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }

    // Detail bottom sheet
    detailCategory?.let { cat ->
        ModalBottomSheet(
            onDismissRequest = { detailCategory = null },
            sheetState = sheetState
        ) {
            StatusDetailSheet(category = cat)
        }
    }
}

@Composable
private fun StatusGaugeCard(
    summary: CategorySummary,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val gaugeColor = labelColor(summary.aggregateLabel)
    Card(
        modifier = modifier.clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = androidx.compose.foundation.BorderStroke(
            1.dp, MaterialTheme.colorScheme.outlineVariant
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            // Circular gauge
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.75f)
                    .aspectRatio(1f),
                contentAlignment = Alignment.Center
            ) {
                CircularGauge(
                    percentage = summary.percentage,
                    color = gaugeColor,
                    modifier = Modifier.fillMaxSize()
                )
                // Percentage in center
                Text(
                    text = "${summary.percentage.toInt()}%",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = gaugeColor,
                    textAlign = TextAlign.Center
                )
            }

            // Category label
            Text(
                text = summary.label,
                style = MaterialTheme.typography.labelMedium,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurface
            )

            // Aggregate status label
            Text(
                text = summary.aggregateLabel,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = gaugeColor,
                textAlign = TextAlign.Center
            )

            // Count summary
            val total = summary.redCount + summary.yellowCount + summary.greenCount + summary.greenPlusCount
            if (total > 0) {
                Text(
                    buildString {
                        if (summary.redCount > 0)      append("${summary.redCount}R ")
                        if (summary.yellowCount > 0)   append("${summary.yellowCount}Y ")
                        if (summary.greenCount > 0)    append("${summary.greenCount}G ")
                        if (summary.greenPlusCount > 0) append("${summary.greenPlusCount}G+")
                    }.trim(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun CircularGauge(
    percentage: Float,
    color: Color,
    modifier: Modifier = Modifier
) {
    val trackColor = Color(0xFFE0E0E0)
    Canvas(modifier = modifier) {
        val stroke = size.minDimension * 0.13f
        val inset = stroke / 2f
        val arcSize = Size(size.minDimension - stroke, size.minDimension - stroke)
        val topLeft = Offset(
            (size.width - arcSize.width) / 2f,
            (size.height - arcSize.height) / 2f
        )
        // Background track
        drawArc(
            color = trackColor,
            startAngle = -90f,
            sweepAngle = 360f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = stroke, cap = StrokeCap.Round)
        )
        // Progress arc
        val sweep = (percentage / 100f * 360f).coerceIn(0f, 360f)
        if (sweep > 0f) {
            drawArc(
                color = color,
                startAngle = -90f,
                sweepAngle = sweep,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
        }
    }
}

@Composable
private fun StatusDetailSheet(category: CategorySummary) {
    val groups = listOf("Green+", "Green", "Yellow", "Red")
    val byStatus = category.contributors.groupBy { it.statusValue }
    val dateFmt = remember { SimpleDateFormat("MM/dd HH:mm", Locale.US) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(bottom = 32.dp)
    ) {
        Text(
            category.label,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 4.dp)
        )
        Text(
            "${category.percentage.toInt()}% — ${category.aggregateLabel}",
            style = MaterialTheme.typography.titleMedium,
            color = labelColor(category.aggregateLabel),
            modifier = Modifier.padding(bottom = 12.dp)
        )
        HorizontalDivider()
        Spacer(Modifier.height(8.dp))

        if (category.contributors.isEmpty()) {
            Text(
                "No contributors.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 16.dp)
            )
        } else {
            groups.forEach { status ->
                val entries = byStatus[status] ?: return@forEach
                val statusColor = when (status) {
                    "Green+" -> Color(0xFF1B5E20)
                    "Green"  -> Color(0xFF388E3C)
                    "Yellow" -> Color(0xFFF9A825)
                    else     -> Color(0xFFD32F2F)
                }
                Text(
                    status,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = statusColor,
                    modifier = Modifier.padding(top = 8.dp, bottom = 4.dp)
                )
                entries.forEach { contributor ->
                    ContributorRow(contributor = contributor, dateFmt = dateFmt)
                }
            }
        }
    }
}

@Composable
private fun ContributorRow(
    contributor: EamContributor,
    dateFmt: SimpleDateFormat
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                contributor.callsign,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold
            )
            if (contributor.eamNumber != null) {
                Text(
                    "EAM #${contributor.eamNumber}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Text(
            dateFmt.format(Date(contributor.timestampMillis)),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
}
