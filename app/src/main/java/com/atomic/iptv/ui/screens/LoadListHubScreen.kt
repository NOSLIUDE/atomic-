package com.atomic.iptv.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.atomic.iptv.theme.AtomicColors
import com.atomic.iptv.ui.components.AtomicBackdrop
import com.atomic.iptv.ui.components.AtomicBufferLoader
import com.atomic.iptv.viewmodel.AtomicViewModel

@Composable
fun LoadListHubScreen(vm: AtomicViewModel) {
    val pLive by animateFloatAsState(
        targetValue = vm.loadProgressLive.coerceIn(0f, 1f),
        animationSpec = tween(260),
        label = "pLive"
    )
    val pVod by animateFloatAsState(
        targetValue = vm.loadProgressVod.coerceIn(0f, 1f),
        animationSpec = tween(260),
        label = "pVod"
    )
    val pSeries by animateFloatAsState(
        targetValue = vm.loadProgressSeries.coerceIn(0f, 1f),
        animationSpec = tween(260),
        label = "pSeries"
    )
    val pEpg by animateFloatAsState(
        targetValue = vm.loadProgressEpg.coerceIn(0f, 1f),
        animationSpec = tween(260),
        label = "pEpg"
    )

    AtomicBackdrop {
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 32.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Nome do aplicativo acima do loader animado
            Text(
                text = buildAnnotatedString {
                    withStyle(SpanStyle(color = Color.White)) { append("ATOMIC ") }
                    withStyle(SpanStyle(color = AtomicColors.PlasmaCyan)) { append("PLAYER") }
                },
                fontSize = 28.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 3.sp
            )

            // Loader atômico animado no centro
            AtomicBufferLoader(
                size = 122.dp,
                label = ""
            )

            // Nomes LIVE, VOD, SERIES, EPG formando letra a letra conforme o progresso
            Row(
                modifier = Modifier.fillMaxWidth(0.92f),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                ProgressiveStageBlock(
                    word = "LIVE",
                    progress = pLive,
                    accent = AtomicColors.PlasmaCyan
                )
                ProgressiveStageBlock(
                    word = "VOD",
                    progress = pVod,
                    accent = AtomicColors.QuantumIndigo
                )
                ProgressiveStageBlock(
                    word = "SERIES",
                    progress = pSeries,
                    accent = AtomicColors.NebulaPurple
                )
                ProgressiveStageBlock(
                    word = "EPG",
                    progress = pEpg,
                    accent = AtomicColors.EmeraldOk
                )
            }

            // Barra de status geral
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = Color(0xCC0C1222),
                border = BorderStroke(1.dp, AtomicColors.PlasmaCyan.copy(alpha = 0.55f))
            ) {
                Text(
                    text = "SINCRONIZANDO CATÁLOGO • ${vm.loadOverallPercent}% — ${vm.loadStatusText}",
                    color = AtomicColors.PlasmaCyan,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp)
                )
            }
        }
    }
}

@Composable
private fun ProgressiveStageBlock(
    word: String,
    progress: Float,
    accent: Color
) {
    val litFloat = progress * word.length
    val pct = (progress * 100).toInt().coerceIn(0, 100)
    val statusLabel = when {
        pct >= 100 -> "100% ✓"
        pct > 0 -> "$pct%..."
        else -> "Aguardando"
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            word.forEachIndexed { idx, ch ->
                val charColor = when {
                    litFloat >= idx + 1f -> Color.White
                    litFloat > idx -> accent
                    else -> Color(0xFF334155)
                }
                Text(
                    text = ch.toString(),
                    color = charColor,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.sp
                )
            }
        }

        Box(
            modifier = Modifier
                .width(96.dp)
                .height(4.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(Color(0xFF1E293B))
        ) {
            if (progress > 0f) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(progress)
                        .background(accent)
                )
            }
        }

        Text(
            text = statusLabel,
            color = if (pct > 0) accent else Color(0xFF64748B),
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}
