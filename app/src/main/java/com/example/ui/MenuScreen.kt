package com.example.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.GameEngine
import com.example.game.GameViewModel
import com.example.game.ShipSpec
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun MenuScreen(
    viewModel: GameViewModel,
    modifier: Modifier = Modifier
) {
    val selectedShip by viewModel.selectedShip.collectAsState()
    val bestTime by viewModel.bestTime.collectAsState()
    
    // Aesthetic backgound star simulation state
    val infiniteTransition = rememberInfiniteTransition(label = "menu_background")
    val bgScrollOffset by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1000f,
        animationSpec = infiniteRepeatable(
            animation = tween(40000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "bg_scroll"
    )

    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    val ships = GameEngine.SHIP_SPECS

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF03010C)) // Deep space twilight
            .drawBehind {
                // Render custom retro wireframe floor grids
                val gridY = size.height * 0.7f
                val spacing = 45f
                val gridOffset = bgScrollOffset % spacing
                
                // Draw horizontal receding lines
                var curY = gridY
                var factor = 1.0f
                while (curY < size.height) {
                    val alpha = ((curY - gridY) / (size.height - gridY)).coerceIn(0f, 1f)
                    drawLine(
                        color = Color(0xFFE040FB).copy(alpha = 0.35f * alpha),
                        start = Offset(0f, curY),
                        end = Offset(size.width, curY),
                        strokeWidth = 2f
                    )
                    curY += spacing * factor
                    factor *= 1.15f // Receding perspective spacing
                }
                
                // Draw perspective vertical grid lines merging to horizon
                val horizonX = size.width / 2f
                val numLines = 14
                for (i in -numLines..numLines) {
                    val startX = horizonX + i * 40f
                    val endX = horizonX + i * 180f
                    drawLine(
                        color = Color(0xFFE040FB).copy(alpha = 0.3f),
                        start = Offset(startX, gridY),
                        end = Offset(endX, size.height),
                        strokeWidth = 2.5f
                    )
                }

                // Draw starry space parallax dust
                for (i in 0..60) {
                    val starAngle = (i.toFloat() / 60f) * 2f * Math.PI.toFloat()
                    val starR = 400f + (i * 12345 % 1200)
                    val starX = horizonX + cos(starAngle).toFloat() * starR + (bgScrollOffset * 0.1f)
                    val starY = (size.height * 0.3f) + sin(starAngle).toFloat() * starR * 0.4f
                    if (starX >= 0 && starX <= size.width && starY >= 0 && starY < gridY) {
                        drawCircle(
                            color = Color.White.copy(alpha = 0.15f + (i % 5) * 0.15f),
                            radius = 2f + (i % 3),
                            center = Offset(starX % size.width, starY)
                        )
                    }
                }
            }
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(16.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            
            // --- TOP LOGO BLOCK ---
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(top = 24.dp)
            ) {
                // Tech badge
                Box(
                    modifier = Modifier
                        .background(Color(0xFFE040FB).copy(alpha = 0.15f), RoundedCornerShape(4.dp))
                        .border(1.dp, Color(0xFFE040FB), RoundedCornerShape(4.dp))
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "ZERO-GRAVITY ARCADE RENDERER",
                        color = Color(0xFFE040FB),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 2.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
                
                Spacer(modifier = Modifier.height(8.dp))
                
                // HyperDrive Main Title
                Box(contentAlignment = Alignment.Center) {
                    // Shadow glow
                    Text(
                        text = "HYPERDRIVE",
                        fontSize = 46.sp,
                        fontStyle = FontStyle.Italic,
                        fontWeight = FontWeight.Black,
                        color = Color(0xFF00E5FF).copy(alpha = 0.3f),
                        letterSpacing = 4.sp,
                        style = LocalTextStyle.current.copy(
                            shadow = Shadow(color = Color(0xFF00E5FF), blurRadius = 16f)
                        )
                    )
                    Text(
                        text = "HYPERDRIVE",
                        fontSize = 44.sp,
                        fontStyle = FontStyle.Italic,
                        fontWeight = FontWeight.Black,
                        color = Color.White,
                        letterSpacing = 4.sp
                    )
                }
                
                // Sub-label Title
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.offset(y = (-6).dp)
                ) {
                    Box(
                        modifier = Modifier
                            .width(40.dp)
                            .height(2.dp)
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(Color.Transparent, Color(0xFFFF1744))
                                )
                            )
                    )
                    
                    Text(
                        text = "  ZERO-G  ",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFFF1744),
                        letterSpacing = 6.sp,
                        style = LocalTextStyle.current.copy(
                            shadow = Shadow(color = Color(0xFFFF1744), blurRadius = 8f)
                        )
                    )
                    
                    Box(
                        modifier = Modifier
                            .width(40.dp)
                            .height(2.dp)
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(Color(0xFFFF1744), Color.Transparent)
                                )
                            )
                    )
                }
                
                bestTime?.let { time ->
                    Text(
                        text = String.format("FASTEST CIRCUIT: %.2fs", time),
                        color = Color(0xFFFFEA00),
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 1.sp,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }

            // --- CAROUSEL DISPLAY BOARD ---
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(vertical = 16.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Carousel Selector Header with arrows
                Row(
                    modifier = Modifier.fillMaxWidth(0.9f),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            coroutineScope.launch {
                                val currIndex = ships.indexOfFirst { it.id == selectedShip.id }
                                val prevIndex = if (currIndex <= 0) ships.size - 1 else currIndex - 1
                                listState.animateScrollToItem(prevIndex)
                                viewModel.selectShip(ships[prevIndex])
                            }
                        },
                        modifier = Modifier
                            .clip(RoundedCornerShape(30))
                            .background(Color.White.copy(alpha = 0.08f))
                            .border(1.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(30))
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Previous Ship",
                            tint = Color.White
                        )
                    }

                    Text(
                        text = "CHOOSE YOUR SHIP",
                        color = Color.White.copy(alpha = 0.7f),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.5.sp
                    )

                    IconButton(
                        onClick = {
                            coroutineScope.launch {
                                val currIndex = ships.indexOfFirst { it.id == selectedShip.id }
                                val nextIndex = if (currIndex >= ships.size - 1) 0 else currIndex + 1
                                listState.animateScrollToItem(nextIndex)
                                viewModel.selectShip(ships[nextIndex])
                            }
                        },
                        modifier = Modifier
                            .clip(RoundedCornerShape(30))
                            .background(Color.White.copy(alpha = 0.08f))
                            .border(1.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(30))
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = "Next Ship",
                            tint = Color.White
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // The Carousel List
                LazyRow(
                    state = listState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    contentPadding = PaddingValues(horizontal = 40.dp),
                    userScrollEnabled = false // Guided by arrow buttons to keep focused on selected
                ) {
                    itemsIndexed(ships) { index, ship ->
                        val isCurrent = ship.id == selectedShip.id
                        val targetBorderColor: Color = if (isCurrent) ship.color else Color.White.copy(alpha = 0.15f)
                        val animatedBorderColor by animateColorAsState(
                            targetValue = targetBorderColor,
                            animationSpec = tween(300), label = "border"
                        )
                        val cardBgScale by animateFloatAsState(
                            targetValue = if (isCurrent) 1.0f else 0.88f,
                            animationSpec = tween(300), label = "scale"
                        )

                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .width(310.dp)
                                .clip(CutCornerShape(topStart = 16.dp, bottomEnd = 16.dp))
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            Color(0xFF0C091A),
                                            if (isCurrent) ship.color.copy(alpha = 0.1f) else Color(0xFF03010C)
                                        )
                                    )
                                )
                                .border(
                                    width = if (isCurrent) 2.dp else 1.dp,
                                    color = animatedBorderColor,
                                    shape = CutCornerShape(topStart = 16.dp, bottomEnd = 16.dp)
                                )
                                .clickable {
                                    viewModel.selectShip(ship)
                                    coroutineScope.launch { listState.animateScrollToItem(index) }
                                }
                                .padding(16.dp)
                        ) {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                // Header
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = ship.name,
                                        color = ship.color,
                                        fontSize = 20.sp,
                                        fontWeight = FontWeight.Black,
                                        letterSpacing = 1.sp,
                                        style = LocalTextStyle.current.copy(
                                            shadow = Shadow(color = ship.color, blurRadius = 8f)
                                        )
                                    )
                                    
                                    Box(
                                        modifier = Modifier
                                            .background(ship.color.copy(alpha = 0.2f), RoundedCornerShape(10.dp))
                                            .border(1.dp, ship.color, RoundedCornerShape(10.dp))
                                            .padding(horizontal = 8.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = "SERIES ${index + 1}",
                                            color = Color.White,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            fontFamily = FontFamily.Monospace
                                        )
                                    }
                                }

                                Text(
                                    text = ship.description,
                                    color = Color.White.copy(alpha = 0.8f),
                                    fontSize = 11.sp,
                                    lineHeight = 15.sp,
                                    modifier = Modifier.padding(vertical = 4.dp)
                                )

                                // Tech Specs Bars
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    StatBar(
                                        label = "MAX VELOCITY",
                                        value = ship.maxSpeed / 180f, // Scale stats
                                        color = ship.color,
                                        icon = Icons.Default.Speed
                                    )
                                    StatBar(
                                        label = "THRUST ACCEL",
                                        value = ship.acceleration / 50f,
                                        color = ship.secondaryColor,
                                        icon = Icons.Default.FlashOn
                                    )
                                    StatBar(
                                        label = "HULL DEFENSE",
                                        value = ship.maxShield / 200f,
                                        color = Color(0xFF00E676),
                                        icon = Icons.Default.Shield
                                    )
                                    StatBar(
                                        label = "ZERO-G TRACTION",
                                        value = ship.handling / 1.5f,
                                        color = Color(0xFFFFEA00),
                                        icon = Icons.Default.Info
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // --- DECK LAUNCH PAD (LAUNCH BUTTON) ---
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 32.dp),
                contentAlignment = Alignment.Center
            ) {
                Button(
                    onClick = { viewModel.startRace() },
                    modifier = Modifier
                        .fillMaxWidth(0.85f)
                        .height(58.dp)
                        .border(
                            width = 2.dp,
                            brush = Brush.horizontalGradient(
                                colors = listOf(selectedShip.color, selectedShip.secondaryColor)
                            ),
                            shape = CutCornerShape(12.dp)
                        )
                        .testTag("start_race_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF0F0728).copy(alpha = 0.9f)
                    ),
                    shape = CutCornerShape(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = null,
                            tint = selectedShip.color,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "ENGAGE THRUSTERS",
                            color = Color.White,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 4.sp,
                            style = LocalTextStyle.current.copy(
                                shadow = Shadow(color = selectedShip.color, blurRadius = 12f)
                            )
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun StatBar(
    label: String,
    value: Float, // 0.0 to 1.0
    color: Color,
    icon: ImageVector
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = color.copy(alpha = 0.8f),
                    modifier = Modifier.size(12.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = label,
                    color = Color.White.copy(alpha = 0.6f),
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 0.5.sp
                )
            }
            Text(
                text = "${(value * 100).toInt()}%",
                color = color,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace
            )
        }
        Spacer(modifier = Modifier.height(2.dp))
        
        // Custom neon segmented progress bar
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(5.dp)
                .background(Color.White.copy(alpha = 0.08f), RoundedCornerShape(2.dp))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(value)
                    .background(color, RoundedCornerShape(2.dp))
                    .drawBehind {
                        // Drawing shiny reflex line on top
                        drawLine(
                            color = Color.White.copy(alpha = 0.4f),
                            start = Offset(0f, 0f),
                            end = Offset(size.width, 0f),
                            strokeWidth = 1f
                        )
                    }
            )
        }
    }
}
