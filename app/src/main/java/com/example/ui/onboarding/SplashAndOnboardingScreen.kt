package com.example.ui.onboarding

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.config.AppConfig
import com.example.model.Major
import com.example.ui.theme.majorAccentColor
import com.example.ui.theme.majorAccentContainerColor
import com.example.util.rememberReduceMotionEnabled
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun SplashOverlay(
    onFinished: () -> Unit
) {
    val reduceMotion = rememberReduceMotionEnabled()
    var triggerAnim by remember { mutableStateOf(reduceMotion) }
    val scale by animateFloatAsState(
        targetValue = if (triggerAnim) 1f else 0.82f,
        animationSpec = if (reduceMotion) {
            snap()
        } else {
            spring(
                dampingRatio = 0.68f,
                stiffness = Spring.StiffnessMediumLow
            )
        },
        label = "splash_logo_scale"
    )
    val logoAlpha by animateFloatAsState(
        targetValue = if (triggerAnim) 1f else 0.6f,
        animationSpec = if (reduceMotion) {
            snap()
        } else {
            tween(durationMillis = AppConfig.DURATION_MICRO_INTERACTION_MS, easing = FastOutSlowInEasing)
        },
        label = "splash_logo_alpha"
    )

    LaunchedEffect(Unit) {
        triggerAnim = true
        delay(if (reduceMotion) 450L else 950L)
        onFinished()
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding(),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.app_icon_play_1796218927120),
                    contentDescription = "Logo SoloTryOut",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(96.dp)
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            alpha = logoAlpha
                        }
                        .clip(CircleShape)
                )
                Text(
                    text = "SoloTryOut",
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "\"Latihan Mandiri, Hasil Maksimal.\"",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

private data class OnboardingSlide(
    val imageRes: Int,
    val badge: String,
    val title: String,
    val description: String
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingAndSetupScreen(
    initialMajor: Major,
    initialGrade: Int,
    onCompleteSetup: (Major, Int) -> Unit
) {
    val slides = remember {
        listOf(
            OnboardingSlide(
                imageRes = R.drawable.img_onboarding_context_1796218927518,
                badge = "Numerasi di Mana Saja",
                title = "Konteks Nyata SMA & Kejuruan SMK",
                description = "Latihan numerasi & penalaran kuantitatif TKA/SNBT yang selaras dengan CP Kemendikdasmen serta dunia RPL, TKJ, DKV, dan Produksi Film."
            ),
            OnboardingSlide(
                imageRes = R.drawable.img_onboarding_pdf_1796218928616,
                badge = "Materi Saya, Soal Saya",
                title = "Upload PDF Guru Jadi Soal Otomatis",
                description = "Unggah modul atau catatan PDF (hingga 1000 halaman, maks. 50 MB), review hasilnya, lalu simpan ke Bank Soal Pribadi lengkap dengan pembahasan 2 metode."
            ),
            OnboardingSlide(
                imageRes = R.drawable.img_onboarding_analytics_1796218929042,
                badge = "Analitik & Adaptif",
                title = "Pantau Penguasaan & Papan Sketsa",
                description = "Hitung langsung di papan sketsa digital, buka petunjuk bertingkat saat buntu, dan lacak progresmu lewat grafik radar."
            )
        )
    }

    val pagerState = rememberPagerState(pageCount = { slides.size + 1 })
    val scope = rememberCoroutineScope()
    var selectedMajor by remember { mutableStateOf(initialMajor) }
    var selectedGrade by remember { mutableIntStateOf(initialGrade.coerceIn(10, 12)) }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "SoloTryOut",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                if (pagerState.currentPage < slides.size) {
                    TextButton(
                        onClick = {
                            scope.launch { pagerState.animateScrollToPage(slides.size) }
                        },
                        modifier = Modifier.testTag("onboarding_skip_button")
                    ) {
                        Text("Lewati")
                    }
                }
            }

            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .weight(1f)
                    .widthIn(max = 600.dp)
            ) { page ->
                if (page < slides.size) {
                    val slide = slides[page]
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f, fill = false)
                                .height(320.dp),
                            shape = MaterialTheme.shapes.large,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Image(
                                painter = painterResource(id = slide.imageRes),
                                contentDescription = slide.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        Spacer(modifier = Modifier.height(24.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(MaterialTheme.colorScheme.primaryContainer)
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = slide.badge,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = slide.title,
                            style = MaterialTheme.typography.headlineSmall,
                            textAlign = TextAlign.Center,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = slide.description,
                            style = MaterialTheme.typography.bodyMedium,
                            textAlign = TextAlign.Center,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text(
                            text = "Pilih Jalur & Jurusanmu",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "Aksen tema aplikasi serta konteks soal numerasi akan menyesuaikan bidang pilihanmu.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Major.entries.forEach { major ->
                            val isSelected = selectedMajor == major
                            val accent = majorAccentColor(major)
                            val accentBg = majorAccentContainerColor(major)
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { selectedMajor = major }
                                    .testTag("select_major_${major.name.lowercase()}"),
                                shape = MaterialTheme.shapes.medium,
                                colors = CardDefaults.cardColors(
                                    containerColor = if (isSelected) accentBg else MaterialTheme.colorScheme.surface
                                ),
                                border = BorderStroke(
                                    width = if (isSelected) 1.5.dp else 1.dp,
                                    color = if (isSelected) accent else MaterialTheme.colorScheme.outlineVariant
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
                                            .size(12.dp)
                                            .clip(CircleShape)
                                            .background(accent)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = major.displayName,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = major.subtitle,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (isSelected) {
                                        Icon(
                                            imageVector = Icons.Rounded.CheckCircle,
                                            contentDescription = "Terpilih",
                                            tint = accent
                                        )
                                    }
                                }
                            }
                        }

                        Text(
                            text = "Tingkat Kelas (Kurikulum Merdeka)",
                            style = MaterialTheme.typography.titleSmall
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(
                                10 to "Kelas 10 (Fase E)",
                                11 to "Kelas 11 (Fase F)",
                                12 to "Kelas 12 (Fase F / SNBT)"
                            ).forEach { (grade, label) ->
                                FilterChip(
                                    selected = selectedGrade == grade,
                                    onClick = { selectedGrade = grade },
                                    label = { Text(label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = majorAccentContainerColor(selectedMajor),
                                        selectedLabelColor = majorAccentColor(selectedMajor)
                                    ),
                                    modifier = Modifier.testTag("select_grade_$grade")
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Page indicators (────●○○)
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(slides.size + 1) { idx ->
                    val active = pagerState.currentPage == idx
                    Box(
                        modifier = Modifier
                            .height(6.dp)
                            .width(if (active) 24.dp else 6.dp)
                            .clip(CircleShape)
                            .background(
                                if (active) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.outline
                            )
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Button(
                onClick = {
                    if (pagerState.currentPage < slides.size) {
                        scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                    } else {
                        onCompleteSetup(selectedMajor, selectedGrade)
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp)
                    .height(52.dp)
                    .testTag("onboarding_next_button"),
                shape = MaterialTheme.shapes.medium
            ) {
                Text(
                    text = if (pagerState.currentPage < slides.size) "Lanjut" else "Mulai Latihan Sekarang"
                )
                Spacer(modifier = Modifier.width(8.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
