package com.example.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.GameViewModel
import com.example.game.RaceOutcome
import kotlin.math.sin

@Composable
fun ResultsScreen(
    viewModel: GameViewModel,
    modifier: Modifier = Modifier
) {
    val outcome by viewModel.raceOutcome.collectAsState()
    val finalTime by viewModel.raceTime.collectAsState()
    val bestTime by viewModel.bestTime.collectAsState()
    val playerState by viewModel.playerState.collectAsState()
    val ship = playerState?.spec

    val infiniteTransition = rememberInfiniteTransition(label = "results")
    val waveOffset by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 2f * Math.PI.toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(4000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wave"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF03010C))
            .drawBehind {
                // Drawing retro background lines
                val pulseAlpha = 0.1f + 0.05f * sin(waveOffset)
                drawCircle(
                    color = Color(0xFFE040FB).copy(alpha = pulseAlpha),
                    radius = size.width * 0.4f,
                    center = Offset(size.width / 2f, size.height * 0.35f)
                )

                // Diagonal speed stripes
                for (i in 0..12) {
                    val x = (i * 120f + waveOffset * 25f) % size.width
                    drawLine(
                        color = Color.White.copy(alpha = 0.03f),
                        start = Offset(x, 0f),
                        end = Offset(x - 200f, size.height),
                        strokeWidth = 10f
                    )
                }
            }
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxHeight()
        ) {
            
            // --- HEADER OUTCOME ---
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(top = 32.dp)
            ) {
                if (outcome == RaceOutcome.FINISHED) {
                    val rank = playerState?.raceRank ?: 1
                    val isFirst = rank == 1
                    
                    Text(
                        text = "CIRCUIT COMPLETE",
                        color = Color(0xFF00E676),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 4.sp,
                        fontFamily = FontFamily.Monospace
                    )
                    
                    Spacer(modifier = Modifier.height(12.dp))
                    
                    // Huge position display
                    Text(
                        text = if (isFirst) "VICTORY!" else "${rank}th PLACE",
                        fontSize = 44.sp,
                        fontStyle = FontStyle.Italic,
                        fontWeight = FontWeight.Black,
                        color = Color.White,
                        style = LocalTextStyle.current.copy(
                            shadow = Shadow(color = if (isFirst) Color(0xFFFFEA00) else Color(0xFF00E5FF), blurRadius = 14f)
                        ),
                        letterSpacing = 2.sp
                    )
                    
                    Spacer(modifier = Modifier.height(8.dp))
                    
                    Text(
                        text = if (isFirst) "CHAMPION OF THE GALAXY" else "RACE COMPLETED SUCCESSFULLY",
                        color = Color.White.copy(alpha = 0.7f),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 1.5.sp
                    )
                    
                } else {
                    // DESTRUCTED CRASH OUT
                    Text(
                        text = "MISSION CRITICAL FAILURE",
                        color = Color(0xFFFF1744),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 4.sp,
                        fontFamily = FontFamily.Monospace
                    )
                    
                    Spacer(modifier = Modifier.height(12.dp))
                    
                    Text(
                        text = "DESTRUCTED",
                        fontSize = 46.sp,
                        fontStyle = FontStyle.Italic,
                        fontWeight = FontWeight.Black,
                        color = Color(0xFFFF1744),
                        style = LocalTextStyle.current.copy(
                            shadow = Shadow(color = Color(0xFFFF1744), blurRadius = 16f)
                        ),
                        letterSpacing = 3.sp
                    )
                    
                    Spacer(modifier = Modifier.height(8.dp))
                    
                    Text(
                        text = "HULL DEFENSES COMPLETELY OBLITERATED",
                        color = Color.White.copy(alpha = 0.6f),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 1.5.sp,
                        textAlign = TextAlign.Center
                    )
                }
            }

            // --- STATS CARD BOARD ---
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.9f)
                    .clip(CutCornerShape(topStart = 16.dp, bottomEnd = 16.dp))
                    .background(Color(0xFF0B071F).copy(alpha = 0.85f))
                    .border(
                        width = 1.5.dp,
                        color = ship?.color ?: Color(0xFFE040FB),
                        shape = CutCornerShape(topStart = 16.dp, bottomEnd = 16.dp)
                    )
                    .padding(20.dp)
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "TELEMETRY DATABASE",
                        color = ship?.color ?: Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 2.sp
                    )
                    
                    Divider(color = Color.White.copy(alpha = 0.1f))

                    // Stats lines
                    ResultStatLine(label = "SPACECRAFT MODEL", value = ship?.name ?: "N/A", color = Color.White)
                    
                    if (outcome == RaceOutcome.FINISHED) {
                        ResultStatLine(
                            label = "FINISH TIME",
                            value = String.format("%.3fs", finalTime),
                            color = Color(0xFF00E676)
                        )
                        bestTime?.let { best ->
                            ResultStatLine(
                                label = "CIRCUIT RECORD",
                                value = String.format("%.3fs", best),
                                color = Color(0xFFFFEA00)
                            )
                        }
                    } else {
                        ResultStatLine(
                            label = "SECTOR FAILURE AT",
                            value = String.format("%.1fm", playerState?.trackPosition ?: 0f),
                            color = Color(0xFFFF1744)
                        )
                    }
                    
                    ResultStatLine(
                        label = "MAX RECORDED SPEED",
                        value = if (outcome == RaceOutcome.FINISHED) "${(ship?.maxSpeed?.times(3.6f))?.toInt() ?: 0} KM/H" else "${((playerState?.speed ?: 0f) * 3.6f).toInt()} KM/H",
                        color = Color(0xFF00E5FF)
                    )
                }
            }

            // --- CONTROLS RESTART ACTIONS ---
            Column(
                modifier = Modifier
                    .fillMaxWidth(0.85f)
                    .padding(bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // RETRY RACE BUTTON
                Button(
                    onClick = { viewModel.startRace() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("retry_button"),
                    shape = CutCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ship?.color ?: Color(0xFFE040FB)
                    )
                ) {
                    Icon(imageVector = Icons.Default.Refresh, contentDescription = null, tint = Color.Black)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "RE-ENGAGE RACER",
                        color = Color.Black,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 2.sp
                    )
                }

                // EXIT TO MENU BUTTON
                OutlinedButton(
                    onClick = { viewModel.exitToMenu() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("menu_button"),
                    shape = CutCornerShape(8.dp),
                    border = BorderStroke(1.5.dp, Color.White.copy(alpha = 0.4f)),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = Color.White
                    )
                ) {
                    Icon(imageVector = Icons.Default.Home, contentDescription = null, tint = Color.White)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "RETURN TO HEADQUARTERS",
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.5.sp
                    )
                }
            }
        }
    }
}

@Composable
fun ResultStatLine(
    label: String,
    value: String,
    color: Color
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            color = Color.White.copy(alpha = 0.5f),
            fontSize = 10.sp,
            fontFamily = FontFamily.Monospace,
            letterSpacing = 1.sp
        )
        Text(
            text = value,
            color = color,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace
        )
    }
}
