package com.example.ui.bank

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.CurriculumCatalog
import com.example.model.Major
import com.example.model.QuestionItem
import com.example.util.PdfExporter

private enum class BankFilter(val label: String) {
    SEMUA("Semua"),
    PDF_SAYA("PDF Saya"),
    FAVORIT("Favorit"),
    BAWAAN("Soal Jurusan")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QuestionBankScreen(
    major: Major,
    userName: String,
    savedQuestions: List<QuestionItem>,
    onUploadPdfClick: () -> Unit,
    onPracticeQuestions: (String, List<QuestionItem>) -> Unit,
    onToggleFavorite: (QuestionItem) -> Unit,
    onDeleteQuestion: (String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    var selectedFilter by remember { mutableStateOf(BankFilter.SEMUA) }
    var searchQuery by remember { mutableStateOf("") }

    val favoriteTexts = remember(savedQuestions) {
        savedQuestions.filter { it.favorite }.map { it.questionText }.toSet()
    }

    val builtInForMajor = remember(major, savedQuestions) {
        val savedTexts = savedQuestions.map { it.questionText }.toSet()
        CurriculumCatalog.builtInQuestions
            .filter { it.major == major.name && it.questionText !in savedTexts }
    }

    val displayedQuestions = remember(selectedFilter, searchQuery, savedQuestions, builtInForMajor) {
        val base = when (selectedFilter) {
            BankFilter.SEMUA -> savedQuestions + builtInForMajor
            BankFilter.PDF_SAYA -> savedQuestions.filter { it.sourceType == "PDF" }
            BankFilter.FAVORIT -> savedQuestions.filter { it.favorite }
            BankFilter.BAWAAN -> builtInForMajor + savedQuestions.filter { it.sourceType == "BAWAAN" }
        }
        val q = searchQuery.trim()
        if (q.isBlank()) base
        else base.filter {
            it.questionText.contains(q, ignoreCase = true) ||
                it.topic.contains(q, ignoreCase = true) ||
                it.sourcePdfName.contains(q, ignoreCase = true)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Bank Soal Pribadi",
                    style = MaterialTheme.typography.headlineMedium
                )
                Text(
                    text = "Koleksi soal hasil generate PDF, soal favorit, dan soal kontekstual ${major.shortLabel} tersinkronisasi cloud.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onUploadPdfClick,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("bank_add_pdf_button"),
                    contentPadding = PaddingValues(horizontal = 12.dp)
                ) {
                    Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Tambah dari PDF", style = MaterialTheme.typography.labelLarge)
                }
                OutlinedButton(
                    onClick = {
                        if (displayedQuestions.isEmpty()) {
                            onShowMessage("Tidak ada soal pada filter ini untuk diekspor.")
                        } else {
                            val res = PdfExporter.exportQuestionBankToPdf(context, displayedQuestions, userName)
                            if (res.isSuccess) {
                                runCatching { context.startActivity(res.getOrThrow()) }
                                    .onFailure { onShowMessage("Tidak ada aplikasi pembuka/berbagi PDF di perangkat.") }
                            } else {
                                onShowMessage(res.exceptionOrNull()?.localizedMessage ?: "Gagal mengekspor PDF.")
                            }
                        }
                    },
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("bank_export_pdf_button"),
                    contentPadding = PaddingValues(horizontal = 14.dp)
                ) {
                    Icon(Icons.Rounded.PictureAsPdf, contentDescription = "Ekspor ke PDF", modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Ekspor PDF", style = MaterialTheme.typography.labelLarge)
                }
            }
        }

        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                placeholder = { Text("Cari topik, nama PDF, atau kata kunci soal...") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("bank_search_input")
            )
        }

        item {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                BankFilter.entries.forEach { filter ->
                    FilterChip(
                        selected = selectedFilter == filter,
                        onClick = { selectedFilter = filter },
                        label = { Text(filter.label) },
                        modifier = Modifier.testTag("bank_filter_${filter.name.lowercase()}")
                    )
                }
            }
        }

        if (displayedQuestions.isNotEmpty()) {
            item {
                OutlinedButton(
                    onClick = {
                        onPracticeQuestions(
                            "Latihan ${selectedFilter.label}",
                            displayedQuestions.take(15)
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("bank_practice_filtered_button")
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Latih ${displayedQuestions.size.coerceAtMost(15)} Soal Terfilter")
                }
            }
        }

        if (displayedQuestions.isEmpty()) {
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
                            imageVector = Icons.Rounded.Description,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(32.dp)
                        )
                        Text("Belum Ada Soal di Kategori Ini", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "Unggah modul PDF guru atau tandai soal favorit agar muncul di Bank Soal Pribadi.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(displayedQuestions, key = { it.id.ifBlank { it.questionText.hashCode().toString() } }) { question ->
                val isFav = question.favorite || (question.questionText in favoriteTexts)
                val canDelete = !question.id.startsWith("bawaan_") && question.id.isNotBlank()

                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(
                                            if (question.sourceType == "PDF") MaterialTheme.colorScheme.primaryContainer
                                            else MaterialTheme.colorScheme.surfaceVariant
                                        )
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    Text(
                                        text = if (question.sourcePdfName.isNotBlank()) {
                                            "PDF: ${question.sourcePdfName} (hal. ${question.sourcePage})"
                                        } else {
                                            "Konteks ${Major.fromRaw(question.major).shortLabel}"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (question.sourceType == "PDF") {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        maxLines = 1
                                    )
                                }
                            }
                            Row {
                                IconButton(
                                    onClick = { onToggleFavorite(question) },
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isFav) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                                        contentDescription = "Favorit soal",
                                        tint = if (isFav) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (canDelete) {
                                    IconButton(
                                        onClick = { onDeleteQuestion(question.id) },
                                        modifier = Modifier.size(40.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Delete,
                                            contentDescription = "Hapus soal",
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }
                        }

                        Text(
                            text = question.questionText,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${question.topic} • ${question.difficulty}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedButton(
                                onClick = { onPracticeQuestions(question.topic, listOf(question)) },
                                modifier = Modifier.height(36.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp)
                            ) {
                                Text("Kerjakan", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(72.dp)) }
    }
}
