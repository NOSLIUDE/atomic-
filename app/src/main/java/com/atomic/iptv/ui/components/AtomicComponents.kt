package com.atomic.iptv.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.foundation.focusable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.onFocusChanged
import kotlin.math.cos
import kotlin.math.sin
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import androidx.compose.foundation.Image
import androidx.compose.ui.res.painterResource
import com.atomic.iptv.R
import com.atomic.iptv.theme.AtomicColors

@Composable
fun AtomicBackdrop(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF0E1B36), AtomicColors.ObsidianBg),
                    radius = 1200f
                )
            ),
        content = content
    )
}

@Composable
fun AtomicEmblem(modifier: Modifier = Modifier, size: Dp = 64.dp) {
    val infiniteTransition = rememberInfiniteTransition(label = "atom")
    val angle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(14000, easing = LinearEasing)),
        label = "orbit"
    )

    Canvas(modifier = modifier.size(size)) {
        val cx = this.size.width / 2f
        val cy = this.size.height / 2f
        val r = this.size.minDimension * 0.42f

        listOf(25f, -35f, 85f).forEachIndexed { i, baseRot ->
            val orbitColor = when (i) {
                0 -> AtomicColors.PlasmaCyan
                1 -> AtomicColors.QuantumIndigo
                else -> AtomicColors.NebulaPurple
            }
            rotate(degrees = baseRot + angle, pivot = Offset(cx, cy)) {
                drawOval(
                    color = orbitColor.copy(alpha = 0.85f),
                    topLeft = Offset(cx - r, cy - r * 0.36f),
                    size = androidx.compose.ui.geometry.Size(r * 2f, r * 0.72f),
                    style = Stroke(width = this.size.minDimension * 0.032f)
                )
            }
        }
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color.White, AtomicColors.PlasmaCyan, AtomicColors.QuantumIndigo),
                center = Offset(cx - r * 0.1f, cy - r * 0.1f),
                radius = r * 0.4f
            ),
            radius = r * 0.24f,
            center = Offset(cx, cy)
        )
    }
}


private data class QuantumParticle(
    val baseAngle: Float,
    val radiusFactor: Float,
    val driftCycles: Int,
    val sizeFactor: Float,
    val phaseOffset: Float,
    val colorIndex: Int
)

@Composable
fun AtomicBufferLoader(
    modifier: Modifier = Modifier,
    size: Dp = 96.dp,
    label: String = "CARREGANDO..."
) {
    // Fase mestra única t em [0, 1): garante transição matematicamente contínua no loop
    val infiniteTransition = rememberInfiniteTransition(label = "atomicBufferSeamless")
    val t by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "masterPhase"
    )

    val particles = remember {
        List(24) { i ->
            QuantumParticle(
                baseAngle = (i * (2.0 * Math.PI / 24.0)).toFloat(),
                radiusFactor = 0.62f + ((i * 19) % 100) / 100f * 0.36f,
                driftCycles = if (i % 2 == 0) 1 else -1,
                sizeFactor = 0.011f + ((i * 7) % 10) * 0.0012f,
                phaseOffset = (i * 0.7f),
                colorIndex = i % 3
            )
        }
    }

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val cx = this.size.width / 2f
            val cy = this.size.height / 2f
            val minDim = this.size.minDimension
            val r = minDim * 0.42f
            val ry = r * 0.37f
            val twoPi = (2.0 * Math.PI).toFloat()

            // Pulso harmônico exato (2 ciclos completos por loop)
            val pulseWave = sin(twoPi * 2f * t)
            val pulse = 1.0f + 0.14f * pulseWave

            val colors = listOf(
                AtomicColors.PlasmaCyan,
                AtomicColors.QuantumIndigo,
                AtomicColors.NebulaPurple
            )

            // Halo externo atmosférico em múltiplas camadas
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        AtomicColors.PlasmaCyan.copy(alpha = 0.28f),
                        AtomicColors.QuantumIndigo.copy(alpha = 0.14f),
                        AtomicColors.NebulaPurple.copy(alpha = 0.06f),
                        Color.Transparent
                    ),
                    center = Offset(cx, cy),
                    radius = r * 1.08f * pulse
                ),
                radius = r * 1.08f * pulse,
                center = Offset(cx, cy)
            )

            // Partículas quânticas ambientes (drift com múltiplos inteiros de 2π)
            particles.forEach { p ->
                val pAngle = p.baseAngle + twoPi * p.driftCycles * t
                val pRad = r * p.radiusFactor * (1f + 0.04f * sin(twoPi * t + p.phaseOffset))
                val px = cx + pRad * cos(pAngle)
                val py = cy + pRad * sin(pAngle)
                val shimmer = 0.25f + 0.65f * ((sin(twoPi * 2f * t + p.phaseOffset) + 1f) * 0.5f)
                val pColor = colors[p.colorIndex]
                drawCircle(
                    color = pColor.copy(alpha = shimmer * 0.55f),
                    radius = minDim * p.sizeFactor * 1.9f,
                    center = Offset(px, py)
                )
                drawCircle(
                    color = Color.White.copy(alpha = shimmer * 0.85f),
                    radius = minDim * p.sizeFactor,
                    center = Offset(px, py)
                )
            }

            // 3 órbitas inclinadas com elétrons luminosos e caudas suaves (harmônicos exatos)
            val baseAngles = listOf(0f, 60f, -60f)
            val electronHarmonics = listOf(2f, -2f, 2f)
            val phaseOffsets = listOf(0f, 2.094395f, 4.18879f)

            baseAngles.forEachIndexed { idx, baseRot ->
                val orbitColor = colors[idx]
                // Rotação de precessão simétrica: 180° por loop fecha perfeitamente uma elipse
                val totalRot = baseRot + if (idx % 2 == 0) 180f * t else -180f * t

                rotate(degrees = totalRot, pivot = Offset(cx, cy)) {
                    // Glow externo difuso da órbita
                    drawOval(
                        color = orbitColor.copy(alpha = 0.14f),
                        topLeft = Offset(cx - r, cy - ry),
                        size = androidx.compose.ui.geometry.Size(r * 2f, ry * 2f),
                        style = Stroke(width = minDim * 0.072f)
                    )
                    // Glow intermediário
                    drawOval(
                        color = orbitColor.copy(alpha = 0.34f),
                        topLeft = Offset(cx - r, cy - ry),
                        size = androidx.compose.ui.geometry.Size(r * 2f, ry * 2f),
                        style = Stroke(width = minDim * 0.038f)
                    )
                    // Núcleo fino nítido da órbita
                    drawOval(
                        color = orbitColor.copy(alpha = 0.94f),
                        topLeft = Offset(cx - r, cy - ry),
                        size = androidx.compose.ui.geometry.Size(r * 2f, ry * 2f),
                        style = Stroke(width = minDim * 0.015f)
                    )

                    val dir = if (electronHarmonics[idx] >= 0f) 1f else -1f
                    val thetaHead = phaseOffsets[idx] + twoPi * electronHarmonics[idx] * t

                    // Rastro luminoso suave atrás do elétron (16 pontos)
                    val trailSteps = 16
                    for (s in trailSteps downTo 1) {
                        val frac = s.toFloat() / trailSteps.toFloat()
                        val alpha = (1f - frac) * (1f - frac) * 0.58f
                        val theta = thetaHead - dir * frac * 1.15f
                        val tx = cx + r * cos(theta)
                        val ty = cy + ry * sin(theta)
                        drawCircle(
                            color = orbitColor.copy(alpha = alpha),
                            radius = minDim * (0.044f * (1f - frac * 0.55f)),
                            center = Offset(tx, ty)
                        )
                    }

                    // Cabeça do elétron em 3 camadas (aura + brilho + núcleo branco)
                    val ex = cx + r * cos(thetaHead)
                    val ey = cy + ry * sin(thetaHead)
                    drawCircle(
                        color = orbitColor.copy(alpha = 0.35f),
                        radius = minDim * 0.088f,
                        center = Offset(ex, ey)
                    )
                    drawCircle(
                        color = orbitColor.copy(alpha = 0.85f),
                        radius = minDim * 0.052f,
                        center = Offset(ex, ey)
                    )
                    drawCircle(
                        color = Color.White,
                        radius = minDim * 0.028f,
                        center = Offset(ex, ey)
                    )
                }
            }

            // Núcleo energético central em múltiplas camadas
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White,
                        AtomicColors.PlasmaCyan.copy(alpha = 0.85f),
                        AtomicColors.QuantumIndigo.copy(alpha = 0.35f),
                        Color.Transparent
                    ),
                    center = Offset(cx, cy),
                    radius = r * 0.42f * pulse
                ),
                radius = r * 0.42f * pulse,
                center = Offset(cx, cy)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color.White, AtomicColors.PlasmaCyan, AtomicColors.QuantumIndigo),
                    center = Offset(cx - r * 0.05f, cy - r * 0.05f),
                    radius = r * 0.22f * pulse
                ),
                radius = r * 0.19f * pulse,
                center = Offset(cx, cy)
            )
        }

        if (label.isNotBlank()) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = Color(0xAA040711),
                border = BorderStroke(1.dp, AtomicColors.PlasmaCyan.copy(alpha = 0.45f))
            ) {
                Text(
                    text = label,
                    color = AtomicColors.PlasmaCyan,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.2.sp,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                )
            }
        }
    }
}

@Composable
fun AtomicPanel3D(
    modifier: Modifier = Modifier,
    borderColor: Color = AtomicColors.BorderGlow,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier.shadow(14.dp, RoundedCornerShape(16.dp), ambientColor = AtomicColors.PlasmaCyan),
        shape = RoundedCornerShape(16.dp),
        color = AtomicColors.SurfaceDark,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Column(
            modifier = Modifier
                .background(Brush.verticalGradient(listOf(Color(0xFF17223B), Color(0xFF0A101E))))
                .padding(14.dp),
            content = content
        )
    }
}

@Composable
fun AtomicButton3D(
    text: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .shadow(10.dp, RoundedCornerShape(12.dp), ambientColor = AtomicColors.PlasmaCyan)
            .clip(RoundedCornerShape(12.dp))
            .background(
                if (enabled) Brush.verticalGradient(listOf(Color(0xFF67E8F9), AtomicColors.PlasmaCyan, AtomicColors.DeepCyan))
                else Brush.verticalGradient(listOf(Color(0xFF334155), Color(0xFF1E293B)))
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 11.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = if (enabled) Color(0xFF020617) else Color(0xFF94A3B8),
            fontWeight = FontWeight.ExtraBold,
            fontSize = 13.sp,
            letterSpacing = 0.5.sp
        )
    }
}

@Composable
fun BluRayCase3D(
    title: String,
    subtitle: String,
    topTagLeft: String,
    topTagRight: String,
    rating: String,
    posterUrl: String,
    isSeriesBox: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isFocused by remember { mutableStateOf(false) }
    val focusScale by animateFloatAsState(
        targetValue = if (isFocused) 1.07f else 1.0f,
        animationSpec = tween(220),
        label = "caseFocusScale"
    )
    val lateralAngle by animateFloatAsState(
        targetValue = if (isFocused) -16f else -24f,
        animationSpec = tween(220),
        label = "caseAngle"
    )

    val orbitTransition = rememberInfiniteTransition(label = "focusAtoms")
    val atomAngle by orbitTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(4200, easing = LinearEasing)),
        label = "atomOrbit"
    )

    val atomColor = if (isSeriesBox) AtomicColors.NebulaPurple else AtomicColors.PlasmaCyan
    val caseShape = RoundedCornerShape(12.dp)

    Box(
        modifier = modifier
            .onFocusChanged { isFocused = it.isFocused }
            .focusable()
            .graphicsLayer {
                scaleX = focusScale
                scaleY = focusScale
            }
    ) {
        // Átomos orbitando ao redor da case em foco
        if (isFocused) {
            Canvas(modifier = Modifier.matchParentSize()) {
                val cx = size.width / 2f
                val cy = size.height / 2f
                val rx = size.width * 0.58f
                val ry = size.height * 0.24f

                listOf(-28f, 28f, 82f).forEachIndexed { i, baseDeg ->
                    val col = when (i) {
                        0 -> AtomicColors.PlasmaCyan
                        1 -> atomColor
                        else -> Color(0xFFA5F3FC)
                    }
                    val rot = baseDeg + atomAngle * (if (i % 2 == 0) 1f else -1f)
                    rotate(degrees = rot, pivot = Offset(cx, cy)) {
                        drawOval(
                            color = col.copy(alpha = 0.88f),
                            topLeft = Offset(cx - rx, cy - ry),
                            size = androidx.compose.ui.geometry.Size(rx * 2f, ry * 2f),
                            style = Stroke(width = 2.4.dp.toPx())
                        )
                    }
                    val rad = Math.toRadians((atomAngle * 2f + i * 120f).toDouble())
                    val rotRad = Math.toRadians(rot.toDouble())
                    val exLocal = (rx * cos(rad)).toFloat()
                    val eyLocal = (ry * sin(rad)).toFloat()
                    val ex = cx + (exLocal * cos(rotRad) - eyLocal * sin(rotRad)).toFloat()
                    val ey = cy + (exLocal * sin(rotRad) + eyLocal * cos(rotRad)).toFloat()
                    drawCircle(color = Color.White, radius = 4.5.dp.toPx(), center = Offset(ex, ey))
                    drawCircle(color = col.copy(alpha = 0.55f), radius = 8.5.dp.toPx(), center = Offset(ex, ey))
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    rotationY = lateralAngle
                    cameraDistance = 8.5f * density
                }
                .shadow(
                    elevation = if (isFocused) 26.dp else 18.dp,
                    shape = caseShape,
                    ambientColor = atomColor,
                    spotColor = atomColor
                )
                .clickable(onClick = onClick)
        ) {
            // 1. Pôster encaixado na janela central da moldura PNG transparente
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(
                        start = 5.dp,
                        end = 11.dp,
                        top = 23.dp,
                        bottom = 7.dp
                    )
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color(0xFF090D16))
            ) {
                if (posterUrl.isNotBlank()) {
                    AsyncImage(
                        model = posterUrl,
                        contentDescription = title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xD9040711))))
                )

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(8.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color.Black.copy(alpha = 0.78f))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text("★ $rating", color = AtomicColors.AmberStar, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    Column {
                        Text(
                            text = title,
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = subtitle,
                            color = Color(0xFFCBD5E1),
                            fontSize = 9.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // 2. Moldura PNG 3D realista com centro transparente sobreposta ao pôster
            Image(
                painter = painterResource(
                    id = if (isSeriesBox) R.drawable.case_series_frame else R.drawable.case_movie_frame
                ),
                contentDescription = null,
                contentScale = ContentScale.FillBounds,
                modifier = Modifier.fillMaxSize()
            )

            // Tag direita no cabeçalho da moldura (MKV / TEMP.)
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 6.dp, end = if (isSeriesBox) 14.dp else 9.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color.Black.copy(alpha = 0.45f))
                    .padding(horizontal = 5.dp, vertical = 1.dp)
            ) {
                Text(
                    text = topTagRight,
                    color = Color.White,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
fun BrandSidebarColumn(
    subtitle: String,
    onBack: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxHeight()
            .padding(end = 16.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column {
            if (onBack != null) {
                Surface(
                    onClick = onBack,
                    shape = RoundedCornerShape(8.dp),
                    color = AtomicColors.SurfaceElevated,
                    border = BorderStroke(1.dp, Color(0xFF334155))
                ) {
                    Text("← Voltar", color = AtomicColors.TextSecondary, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                }
                Spacer(Modifier.height(16.dp))
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AtomicEmblem(size = 48.dp)
                Column {
                    Text("ATOMIC", color = AtomicColors.PlasmaCyan, fontSize = 24.sp, fontWeight = FontWeight.Black)
                    Text("PLAYER IPTV", color = AtomicColors.TextSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                }
            }
        }

        AtomicPanel3D {
            Text(subtitle, color = AtomicColors.PlasmaCyan, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Text("Conexão real Xtream Codes, M3U8 e Media3 Player.", color = AtomicColors.TextSecondary, fontSize = 11.sp)
        }
    }
}
