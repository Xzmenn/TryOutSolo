package com.example.ui.analytics

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Leaderboard
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.CurriculumCatalog
import com.example.model.CpElement
import com.example.model.LeaderboardEntry
import com.example.model.Major
import com.example.model.PracticeAttempt
import com.example.model.UserProfile
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.majorAccentColor
import com.example.util.PdfExporter
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun AnalyticsAndLeaderboardScreen(
    profile: UserProfile?,
    attempts: List<PracticeAttempt>,
    leaderboard: List<LeaderboardEntry>,
    currentUserId: String,
    onShowMessage: (String) -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = selectedTab) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text("Analitik & Lencana") },
                modifier = Modifier.testTag("tab_analytics")
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("Papan Peringkat") },
                modifier = Modifier.testTag("tab_leaderboard")
            )
        }

        if (selectedTab == 0) {
            AnalyticsTabContent(
                profile = profile,
                attempts = attempts,
                onShowMessage = onShowMessage
            )
        } else {
            LeaderboardTabContent(
                leaderboard = leaderboard,
                currentUserId = currentUserId
            )
        }
    }
}

@Composable
private fun AnalyticsTabContent(
    profile: UserProfile?,
    attempts: List<PracticeAttempt>,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val masteryByElement = remember(attempts) {
        CpElement.entries.associate { el ->
            val relevant = attempts.filter { it.cpElement.equals(el.label, ignoreCase = true) }
            val total = relevant.sumOf { it.totalQuestions }
            val correct = relevant.sumOf { it.correctCount }
            el.label to if (total > 0) ((correct * 100) / total).toInt() else 0
        }
    }

    val totalQuestions = attempts.sumOf { it.totalQuestions }
    val totalCorrect = attempts.sumOf { it.correctCount }
    val overallAcc = if (totalQuestions > 0) ((totalCorrect * 100) / totalQuestions).toInt() else 0
    val avgDurationPerQ = if (totalQuestions > 0) {
        (attempts.sumOf { it.durationSeconds } / totalQuestions).toInt()
    } else 0

    val pdfAttempts = attempts.filter { it.sourceType == "PDF" || it.sourceType == "CAMPURAN" }
    val pdfTotal = pdfAttempts.sumOf { it.totalQuestions }
    val pdfAcc = if (pdfTotal > 0) ((pdfAttempts.sumOf { it.correctCount } * 100) / pdfTotal).toInt() else 0

    val builtInAttempts = attempts.filter { it.sourceType == "BAWAAN" }
    val builtInTotal = builtInAttempts.sumOf { it.totalQuestions }
    val builtInAcc = if (builtInTotal > 0) ((builtInAttempts.sumOf { it.correctCount } * 100) / builtInTotal).toInt() else 0

    val unlockedIds = profile?.badges?.toSet() ?: emptySet()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Dasbor Analitik", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        text = "Penguasaan 4 Elemen CP Numerasi & performa latihan",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                OutlinedButton(
                    onClick = {
                        if (profile == null) {
                            onShowMessage("Profil belum siap untuk ekspor laporan.")
                        } else {
                            val res = PdfExporter.exportWeeklyReportToPdf(
                                context = context,
                                profile = profile,
                                attempts = attempts,
                                masteryByElement = masteryByElement
                            )
                            if (res.isSuccess) {
                                runCatching { context.startActivity(res.getOrThrow()) }
                                    .onFailure { onShowMessage("Tidak ada aplikasi pembuka/berbagi PDF di perangkat.") }
                            } else {
                                onShowMessage(res.exceptionOrNull()?.localizedMessage ?: "Gagal membuat laporan PDF.")
                            }
                        }
                    },
                    modifier = Modifier
                        .height(44.dp)
                        .testTag("export_weekly_report_button"),
                    contentPadding = PaddingValues(horizontal = 12.dp)
                ) {
                    Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Laporan PDF", style = MaterialTheme.typography.labelMedium)
                }
            }
        }

        // Top KPI Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetricBox(
                    label = "Akurasi Total",
                    value = "$overallAcc%",
                    modifier = Modifier.weight(1f)
                )
                MetricBox(
                    label = "Soal Selesai",
                    value = "$totalQuestions",
                    modifier = Modifier.weight(1f)
                )
                MetricBox(
                    label = "Rata²/Soal",
                    value = "${avgDurationPerQ}d",
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Radar Chart Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Grafik Radar Penguasaan Elemen CP",
                        style = MaterialTheme.typography.titleMedium
                    )
                    RadarChart(
                        values = CpElement.entries.map { (masteryByElement[it.label] ?: 0) / 100f },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(210.dp)
                    )
                    CpElement.entries.forEach { el ->
                        val pct = masteryByElement[el.label] ?: 0
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(el.label, style = MaterialTheme.typography.bodySmall)
                                Text(
                                    "$pct%",
                                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily)
                                )
                            }
                            LinearProgressIndicator(
                                progress = { pct / 100f },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        }

        // PDF vs Built-in Performance Comparison
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Perbandingan Sumber Soal", style = MaterialTheme.typography.titleMedium)
                    SourceAccuracyRow("Soal Dari PDF Pribadi", pdfAcc, pdfTotal)
                    SourceAccuracyRow("Soal Bawaan Jurusan", builtInAcc, builtInTotal)
                }
            }
        }

        // Gamification Badges Showcase
        item {
            Text("Lencana Pencapaian (${unlockedIds.size}/${CurriculumCatalog.allBadges.size})", style = MaterialTheme.typography.titleMedium)
        }

        itemsIndexed(CurriculumCatalog.allBadges) { _, badge ->
            val unlocked = badge.id in unlockedIds
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (unlocked) MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.surface
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(
                                if (unlocked) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.surfaceVariant
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (unlocked) Icons.Rounded.Verified else Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = if (unlocked) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = badge.title,
                            style = MaterialTheme.typography.titleSmall,
                            color = if (unlocked) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = badge.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (unlocked) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(72.dp)) }
    }
}

@Composable
private fun RadarChart(
    values: List<Float>,
    modifier: Modifier = Modifier
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val fillAlphaColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.20f)
    val gridColor = MaterialTheme.colorScheme.outlineVariant

    Canvas(modifier = modifier) {
        val count = values.size.coerceAtLeast(4)
        val center = Offset(size.width / 2f, size.height / 2f)
        val radius = (size.minDimension / 2f) * 0.78f

        // Concentric polygons (25%, 50%, 75%, 100%)
        listOf(0.25f, 0.5f, 0.75f, 1.0f).forEach { factor ->
            val ringPath = Path()
            for (i in 0 until count) {
                val angle = -Math.PI / 2 + (2 * Math.PI * i / count)
                val x = center.x + (radius * factor * cos(angle)).toFloat()
                val y = center.y + (radius * factor * sin(angle)).toFloat()
                if (i == 0) ringPath.moveTo(x, y) else ringPath.lineTo(x, y)
            }
            ringPath.close()
            drawPath(ringPath, color = gridColor, style = Stroke(width = 1.5f))
        }

        // Axis spokes
        for (i in 0 until count) {
            val angle = -Math.PI / 2 + (2 * Math.PI * i / count)
            val endX = center.x + (radius * cos(angle)).toFloat()
            val endY = center.y + (radius * sin(angle)).toFloat()
            drawLine(gridColor, center, Offset(endX, endY), strokeWidth = 1.5f)
        }

        // Data polygon (minimum 15% visual stub so empty state remains structured)
        val dataPath = Path()
        for (i in 0 until count) {
            val v = values.getOrElse(i) { 0f }.coerceIn(0.12f, 1f)
            val angle = -Math.PI / 2 + (2 * Math.PI * i / count)
            val x = center.x + (radius * v * cos(angle)).toFloat()
            val y = center.y + (radius * v * sin(angle)).toFloat()
            if (i == 0) dataPath.moveTo(x, y) else dataPath.lineTo(x, y)
            drawCircle(primaryColor, radius = 6f, center = Offset(x, y))
        }
        dataPath.close()
        drawPath(dataPath, color = fillAlphaColor)
        drawPath(dataPath, color = primaryColor, style = Stroke(width = 3f))
    }
}

@Composable
private fun MetricBox(label: String, value: String, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMonoFamily),
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SourceAccuracyRow(label: String, acc: Int, totalCount: Long) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("$label ($totalCount soal)", style = MaterialTheme.typography.bodySmall)
            Text(
                "$acc%",
                style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily),
                color = SuccessGreen
            )
        }
        LinearProgressIndicator(
            progress = { acc / 100f },
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun LeaderboardTabContent(
    leaderboard: List<LeaderboardEntry>,
    currentUserId: String
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Papan Peringkat Nasional", style = MaterialTheme.typography.headlineMedium)
                Text(
                    text = "Peringkat berdasarkan XP latihan mandiri, akurasi, dan konsistensi harian.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (leaderboard.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Leaderboard,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(32.dp)
                        )
                        Text("Papan Peringkat Siap Dimulai", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "Selesaikan 1 sesi latihan untuk mencatat skor pertamamu di Leaderboard.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            itemsIndexed(leaderboard, key = { idx, item -> item.userId.ifBlank { idx.toString() } }) { index, entry ->
                val isMe = entry.userId == currentUserId
                val entryMajor = Major.fromRaw(entry.major)
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = if (isMe) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surface
                    ),
                    border = BorderStroke(
                        width = if (isMe) 1.5.dp else 1.dp,
                        color = if (isMe) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(
                                    if (index < 3) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.surfaceVariant
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (index == 0) {
                                Icon(
                                    imageVector = Icons.Rounded.EmojiEvents,
                                    contentDescription = "Peringkat 1",
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                            } else {
                                Text(
                                    text = "#${index + 1}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (index < 3) MaterialTheme.colorScheme.onPrimary
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = entry.displayName.ifBlank { "Pelajar" } + if (isMe) " (Kamu)" else "",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(majorAccentColor(entryMajor))
                                )
                                Text(
                                    text = "${entryMajor.shortLabel} • ${entry.streakDays} hari streak • ${entry.questionsSolved} soal",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Text(
                            text = "${entry.points} XP",
                            style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFamily),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(72.dp)) }
    }
}
