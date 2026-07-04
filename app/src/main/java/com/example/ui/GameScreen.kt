package com.example.ui

import android.os.SystemClock
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Leaderboard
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
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.GameEngine
import com.example.game.GameScreenState
import com.example.game.GameViewModel
import com.example.game.ShipState
import com.example.game.TrackPointInfo
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

@Composable
fun GameScreen(
    viewModel: GameViewModel,
    modifier: Modifier = Modifier
) {
    val playerState by viewModel.playerState.collectAsState()
    val aiShips by viewModel.aiShips.collectAsState()
    val raceTime by viewModel.raceTime.collectAsState()

    // Control inputs
    var isSteeringLeft by remember { mutableStateOf(false) }
    var isSteeringRight by remember { mutableStateOf(false) }
    var isThrottling by remember { mutableStateOf(true) } // Default auto-accelerate for mobile ergonomics
    var isDrifting by remember { mutableStateOf(false) }
    var isBoosting by remember { mutableStateOf(false) }

    // Sync input actions to viewModel on change
    LaunchedEffect(isSteeringLeft, isSteeringRight, isThrottling, isDrifting, isBoosting) {
        val steer = if (isSteeringLeft) -1f else if (isSteeringRight) 1f else 0f
        viewModel.updateControls(steer, isThrottling, isDrifting, isBoosting)
        // Reset manual boost once registered
        if (isBoosting) {
            isBoosting = false
        }
    }

    // Core Choreographer Loop driving updates at local device refresh rate
    var lastFrameTimeNanos by remember { mutableStateOf(0L) }
    LaunchedEffect(Unit) {
        lastFrameTimeNanos = System.nanoTime()
        while (true) {
            withFrameNanos { frameTimeNanos ->
                val elapsedSeconds = ((frameTimeNanos - lastFrameTimeNanos) / 1_000_000_000f).coerceIn(0f, 0.1f)
                lastFrameTimeNanos = frameTimeNanos
                
                // Tick physics updates
                viewModel.tick(elapsedSeconds)
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF02010A))
    ) {
        val player = playerState
        if (player != null) {
            // --- 3D CANVAS RENDER AREA ---
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("game_canvas")
            ) {
                val canvasW = size.width
                val canvasH = size.height
                val centerX = canvasW / 2f
                val centerY = canvasH * 0.55f // Horizon vertical position
                
                // FOV Focal multiplier
                val focalLength = canvasW * 0.9f

                val engine = viewModel.getTrackEngine()

                // 1. CALCULATE 3D LOOK-AT CAMERA VECTORS
                // Camera trails 45 meters behind the player
                val camTrackDist = player.trackPosition - 40f
                val camTrack = engine.getTrackDataAt(camTrackDist)
                
                val camHeight = 16f
                val camLateral = player.lateralOffset * 0.72f // Smooth visual lag behind drift
                
                // Camera position in global 3D space
                val camX = camTrack.x + camTrack.rightX * camLateral + camTrack.upX * camHeight
                val camY = camTrack.y + camTrack.upY * camHeight
                val camZ = camTrack.z + camTrack.rightZ * camLateral + camTrack.upZ * camHeight

                // Camera target looks ahead of player
                val lookTrackDist = player.trackPosition + 25f
                val lookTrack = engine.getTrackDataAt(lookTrackDist)
                val lookX = lookTrack.x + lookTrack.rightX * (player.lateralOffset * 0.5f)
                val lookY = lookTrack.y + 2f
                val lookZ = lookTrack.z + lookTrack.rightZ * (player.lateralOffset * 0.5f)

                // Standard LookAt Basis (Z_cam, X_cam, Y_cam)
                val fdx = lookX - camX
                val fdy = lookY - camY
                val fdz = lookZ - camZ
                val flen = sqrt(fdx*fdx + fdy*fdy + fdz*fdz)
                val czx = if (flen > 0f) fdx/flen else 0f
                val czy = if (flen > 0f) fdy/flen else 0f
                val czz = if (flen > 0f) fdz/flen else 1f

                // X_cam = Z_cam cross (0, 1, 0) => (czz, 0, -czx)
                val rxLen = sqrt(czz*czz + czx*czx)
                val cxx = if (rxLen > 0f) czz/rxLen else 1f
                val cxy = 0f
                val cxz = if (rxLen > 0f) -czx/rxLen else 0f

                // Y_cam = X_cam cross Z_cam
                val cyx = cxy * czz - cxz * czy
                val cyy = cxz * czx - cxx * czz
                val cyz = cxx * czy - cxy * czx

                // Camera Projector lambda
                fun project3D(px: Float, py: Float, pz: Float): Offset? {
                    // Translate relative to camera
                    val tx = px - camX
                    val ty = py - camY
                    val tz = pz - camZ
                    
                    // Rotate to camera alignment plane
                    val rx = tx * cxx + ty * cxy + tz * cxz
                    val ry = tx * cyx + ty * cyy + tz * cyz
                    val rz = tx * czx + ty * czy + tz * czz
                    
                    if (rz < 0.8f) return null // Clipped behind viewplane
                    
                    val sx = centerX + (rx * focalLength) / rz
                    val sy = centerY - (ry * focalLength) / rz
                    return Offset(sx, sy)
                }

                // 2. DRAW 3D STARS PARALLAX BACKGROUND
                for (star in viewModel.stars) {
                    val proj = project3D(star.x, star.y, star.z)
                    if (proj != null && proj.x >= 0f && proj.x <= canvasW && proj.y >= 0f && proj.y <= centerY + 40f) {
                        drawCircle(
                            color = Color.White.copy(alpha = star.brightness),
                            radius = 1.2f + star.brightness * 1.5f,
                            center = proj
                        )
                    }
                }

                // 3. DRAW 3D TRACK SEGMENTS (Back-to-front painter's sorting)
                // Draw up to 32 road segments ahead of player
                val visibleSegments = 30
                val segmentDistanceSpacing = 16f
                val startDist = player.trackPosition - 16f // Slightly behind to cover overlap
                
                val projectedPointsLeft = ArrayList<Offset?>()
                val projectedPointsRight = ArrayList<Offset?>()
                val segmentBoosterState = ArrayList<Boolean>()
                val segmentParity = ArrayList<Int>()

                for (k in 0..visibleSegments) {
                    val currDist = startDist + k * segmentDistanceSpacing
                    val trackPt = engine.getTrackDataAt(currDist)
                    val halfW = trackPt.width / 2.0f
                    
                    // Left and right boundary coordinates
                    val lx = trackPt.x - trackPt.rightX * halfW
                    val ly = trackPt.y - trackPt.rightY * halfW
                    val lz = trackPt.z - trackPt.rightZ * halfW

                    val rx = trackPt.x + trackPt.rightX * halfW
                    val ry = trackPt.y + trackPt.rightY * halfW
                    val rz = trackPt.z + trackPt.rightZ * halfW

                    projectedPointsLeft.add(project3D(lx, ly, rx)) // Left boundary (lz maps depth)
                    projectedPointsLeft[projectedPointsLeft.size - 1] = project3D(lx, ly, lz)
                    projectedPointsRight.add(project3D(rx, ry, rz))
                    segmentBoosterState.add(engine.boostPadSegments.contains(trackPt.segmentIndex))
                    segmentParity.add(trackPt.segmentIndex)
                }

                // Draw solid road polygons (from furthest to nearest for correct layering)
                for (k in visibleSegments - 1 downTo 0) {
                    val pl0 = projectedPointsLeft[k]
                    val pr0 = projectedPointsRight[k]
                    val pl1 = projectedPointsLeft[k + 1]
                    val pr1 = projectedPointsRight[k + 1]

                    if (pl0 != null && pr0 != null && pl1 != null && pr1 != null) {
                        // Check if segment has booster pad
                        val isBooster = segmentBoosterState[k]
                        val parity = segmentParity[k]
                        
                        // Cyber Road surface coloring
                        val roadColor = if (isBooster) {
                            Color(0x30FFEA00) // Translucent Yellow Booster road
                        } else if (parity % 2 == 0) {
                            Color(0xFF0D0621) // Alternate dark space-violet
                        } else {
                            Color(0xFF05010B) // Alternate near black
                        }

                        // Draw road surface quad
                        val roadPath = Path().apply {
                            moveTo(pl0.x, pl0.y)
                            lineTo(pr0.x, pr0.y)
                            lineTo(pr1.x, pr1.y)
                            lineTo(pl1.x, pl1.y)
                            close()
                        }
                        drawPath(path = roadPath, color = roadColor, style = Fill)

                        // Draw track outer neon curb borders
                        val borderLeftColor = if (isBooster) Color(0xFFFFEA00) else Color(0xFFFF1744) // Glowing neon red
                        val borderRightColor = if (isBooster) Color(0xFFFFEA00) else Color(0xFF00E5FF) // Glowing neon cyan

                        drawLine(
                            color = borderLeftColor,
                            start = pl0, end = pl1,
                            strokeWidth = 3f + (visibleSegments - k) * 0.15f
                        )
                        drawLine(
                            color = borderRightColor,
                            start = pr0, end = pr1,
                            strokeWidth = 3f + (visibleSegments - k) * 0.15f
                        )
                        
                        // Chevron arrows on Booster Pads
                        if (isBooster && k % 2 == 0) {
                            // Compute mid-segment point
                            val mx0 = (pl0.x + pr0.x) / 2f
                            val my0 = (pl0.y + pr0.y) / 2f
                            val mx1 = (pl1.x + pr1.x) / 2f
                            val my1 = (pl1.y + pr1.y) / 2f
                            
                            val boosterPath = Path().apply {
                                moveTo(mx0 - 20f, my0)
                                lineTo(mx1, my1)
                                lineTo(mx0 + 20f, my0)
                            }
                            drawPath(
                                path = boosterPath,
                                color = Color(0xFFFFEA00),
                                style = Stroke(width = 3f)
                            )
                        }
                    }
                }

                // 4. DRAW 3D AI SHIPS
                for (ai in aiShips) {
                    val aiTrack = engine.getTrackDataAt(ai.trackPosition)
                    val worldX = aiTrack.x + aiTrack.rightX * ai.lateralOffset
                    val worldY = aiTrack.y + aiTrack.upY * ai.height + ai.height
                    val worldZ = aiTrack.z + aiTrack.rightZ * ai.lateralOffset
                    
                    val pCenter = project3D(worldX, worldY, worldZ)
                    if (pCenter != null) {
                        // Dynamically render AI craft wireframe scaled by depth perspective
                        val distToCam = sqrt((worldX - camX)*(worldX - camX) + (worldY - camY)*(worldY - camY) + (worldZ - camZ)*(worldZ - camZ))
                        val scale = (focalLength / distToCam).coerceIn(1f, 80f)
                        
                        drawAICraft(
                            center = pCenter,
                            scale = scale,
                            color = ai.color,
                            roll = ai.roll
                        )
                    }
                }

                // 5. DRAW 3D SPARKS / PARTICLE CLOUD
                for (spark in viewModel.sparks) {
                    val proj = project3D(spark.x, spark.y, spark.z)
                    if (proj != null) {
                        drawCircle(
                            color = spark.color.copy(alpha = spark.life),
                            radius = spark.size * spark.life,
                            center = proj
                        )
                    }
                }

                // 6. DRAW PLAYER VEHICLE (At static trailing projection point, usually centered foreground)
                val pWorldX = player.trackPosition
                val playerTrack = engine.getTrackDataAt(pWorldX)
                
                // Get player global position
                val plX = playerTrack.x + playerTrack.rightX * player.lateralOffset
                val plY = playerTrack.y + playerTrack.upY * player.height + player.height
                val plZ = playerTrack.z + playerTrack.rightZ * player.lateralOffset
                
                val pPlayer = project3D(plX, plY, plZ)
                if (pPlayer != null) {
                    drawPlayerCraft(
                        center = pPlayer,
                        scale = 45f,
                        color = player.color,
                        secColor = player.spec.secondaryColor,
                        roll = player.roll,
                        boostActive = player.boostActive
                    )
                }

                // 7. BOOST WARP SPEED ZOOM LINES EFFECT
                if (player.boostActive) {
                    repeat(12) {
                        val startX = (Math.random().toFloat() - 0.5f) * canvasW + centerX
                        val startY = (Math.random().toFloat() - 0.5f) * canvasH + centerY
                        val dx = startX - centerX
                        val dy = startY - centerY
                        val len = sqrt(dx*dx + dy*dy)
                        
                        drawLine(
                            color = Color(0xFF00E5FF).copy(alpha = 0.5f),
                            start = Offset(startX, startY),
                            end = Offset(startX + (dx / len) * 200f, startY + (dy / len) * 200f),
                            strokeWidth = 3f
                        )
                    }
                }
            }

            // --- HUD STATS OVERLAY ---
            HUDOverlay(
                player = player,
                raceTime = raceTime
            )

            // --- BOTTOM CONTROLS BOARD ---
            GameControls(
                isLeft = isSteeringLeft,
                onLeftChange = { isSteeringLeft = it },
                isRight = isSteeringRight,
                onRightChange = { isSteeringRight = it },
                isDrift = isDrifting,
                onDriftChange = { isDrifting = it },
                onBoostTrigger = {
                    if (player.boostTimer <= 0f && player.shield > 20f) {
                        isBoosting = true
                    }
                },
                boostReady = player.boostTimer <= 0f && player.shield > 20f
            )
        }
    }
}

/**
 * Draws player wireframe 3D spacecraft polygon outlines.
 */
fun DrawScope.drawPlayerCraft(
    center: Offset,
    scale: Float,
    color: Color,
    secColor: Color,
    roll: Float, // Banking roll in radians
    boostActive: Boolean
) {
    val cosR = cos(roll)
    val sinR = sin(roll)

    // Sleek fighter wing vertex offsets
    fun rotateAndScale(lx: Float, ly: Float): Offset {
        val rx = lx * cosR - ly * sinR
        val ry = lx * sinR + ly * cosR
        return Offset(center.x + rx * scale, center.y - ry * scale)
    }

    // Define 2D Projected Vertices
    val nose = rotateAndScale(0f, 0.4f)
    val bodyLeft = rotateAndScale(-0.3f, -0.1f)
    val bodyRight = rotateAndScale(0.3f, -0.1f)
    val wingLeft = rotateAndScale(-1.1f, -0.4f)
    val wingRight = rotateAndScale(1.1f, -0.4f)
    val cabinTop = rotateAndScale(0f, 0.8f)
    val tail = rotateAndScale(0f, -0.6f)

    // Tail Fin engine burner points
    val engineLeft = rotateAndScale(-0.2f, -0.4f)
    val engineRight = rotateAndScale(0.2f, -0.4f)

    // 1. Draw solid wings fill
    val wingsPath = Path().apply {
        moveTo(nose.x, nose.y)
        lineTo(wingLeft.x, wingLeft.y)
        lineTo(bodyLeft.x, bodyLeft.y)
        lineTo(tail.x, tail.y)
        lineTo(bodyRight.x, bodyRight.y)
        lineTo(wingRight.x, wingRight.y)
        close()
    }
    drawPath(path = wingsPath, color = Color(0xFF0F0825), style = Fill)
    drawPath(path = wingsPath, color = color, style = Stroke(width = 4f))

    // 2. Draw Cockpit glass cabin dome
    val cabinPath = Path().apply {
        moveTo(nose.x, nose.y)
        lineTo(bodyLeft.x, bodyLeft.y)
        lineTo(cabinTop.x, cabinTop.y)
        lineTo(bodyRight.x, bodyRight.y)
        close()
    }
    drawPath(path = cabinPath, color = secColor.copy(alpha = 0.4f), style = Fill)
    drawPath(path = cabinPath, color = secColor, style = Stroke(width = 3.5f))

    // 3. Render animated engine glow thruster
    val engineColor = if (boostActive) Color(0xFF00E5FF) else color
    val glowLen = if (boostActive) 1.5f else 0.7f
    val engineGlow = rotateAndScale(0f, -0.4f - (Math.random().toFloat() * 0.8f * glowLen))
    
    val flamePath = Path().apply {
        moveTo(engineLeft.x, engineLeft.y)
        lineTo(engineGlow.x, engineGlow.y)
        lineTo(engineRight.x, engineRight.y)
        close()
    }
    drawPath(path = flamePath, color = engineColor, style = Fill)
}

/**
 * Draws opponent wireframe 3D spacecraft.
 */
fun DrawScope.drawAICraft(
    center: Offset,
    scale: Float,
    color: Color,
    roll: Float
) {
    val cosR = cos(roll)
    val sinR = sin(roll)
    val sc = scale * 0.35f // Scale factor down for opponents

    fun rot(lx: Float, ly: Float): Offset {
        val rx = lx * cosR - ly * sinR
        val ry = lx * sinR + ly * cosR
        return Offset(center.x + rx * sc, center.y - ry * sc)
    }

    val nose = rot(0f, 0.5f)
    val wingL = rot(-0.9f, -0.4f)
    val wingR = rot(0.9f, -0.4f)
    val tail = rot(0f, -0.5f)

    val craftPath = Path().apply {
        moveTo(nose.x, nose.y)
        lineTo(wingL.x, wingL.y)
        lineTo(tail.x, tail.y)
        lineTo(wingR.x, wingR.y)
        close()
    }
    
    drawPath(path = craftPath, color = Color(0xFF03010B), style = Fill)
    drawPath(path = craftPath, color = color, style = Stroke(width = 2.5f))
    
    // Tiny cockpit outline
    val cock = rot(0f, 0.1f)
    drawLine(color = Color.White, start = nose, end = cock, strokeWidth = 2f)
}

@Composable
fun HUDOverlay(
    player: ShipState,
    raceTime: Float
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(16.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        
        // --- TOP ROW DISPLAY METRICS ---
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            
            // 1. POSITION / RANK BADGE
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(CutCornerShape(topStart = 8.dp, bottomEnd = 8.dp))
                    .background(Color(0xE005010B))
                    .border(1.5.dp, player.color, CutCornerShape(topStart = 8.dp, bottomEnd = 8.dp))
                    .padding(horizontal = 14.dp, vertical = 6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Leaderboard,
                    contentDescription = null,
                    tint = player.color,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "POS: ",
                    color = Color.White.copy(alpha = 0.6f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
                Text(
                    text = "${player.raceRank}/6",
                    color = player.color,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Black,
                    fontFamily = FontFamily.Monospace,
                    style = LocalTextStyle.current.copy(
                        shadow = Shadow(color = player.color, blurRadius = 8f)
                    )
                )
            }

            // 2. TIMERS & LAP COUNT
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                // LAP INDICATOR
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color(0xE005010B))
                        .border(1.dp, Color(0xFFE040FB), RoundedCornerShape(4.dp))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Flag,
                            contentDescription = null,
                            tint = Color(0xFFE040FB),
                            modifier = Modifier.size(12.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "LAP ${player.currentLap.coerceAtMost(3)}/3",
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
                
                // CRUISE TIMER
                Box(
                    modifier = Modifier
                        .background(Color.Black.copy(alpha = 0.5f), RoundedCornerShape(4.dp))
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = String.format("TIME: %02d:%05.2f", (raceTime / 60).toInt(), raceTime % 60),
                        color = Color.White.copy(alpha = 0.8f),
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 1.sp
                    )
                }
            }
        }

        Spacer(modifier = Modifier.weight(1f))

        // --- MIDDLE OVERLAYS FOR SPEED & HEALTH BAR ---
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            
            // SPEEDOMETER (Left bottom)
            Column(
                modifier = Modifier
                    .clip(CutCornerShape(topStart = 8.dp))
                    .background(Color(0xE005010B))
                    .border(1.dp, Color.White.copy(alpha = 0.15f), CutCornerShape(topStart = 8.dp))
                    .padding(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Speed,
                        contentDescription = null,
                        tint = Color(0xFF00E5FF),
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "SPEED",
                        color = Color.White.copy(alpha = 0.5f),
                        fontSize = 9.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
                Text(
                    text = "${(player.speed * 3.6f).toInt()}", // m/s to km/h conversion
                    color = Color(0xFF00E5FF),
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Black,
                    fontFamily = FontFamily.Monospace,
                    style = LocalTextStyle.current.copy(
                        shadow = Shadow(color = Color(0xFF00E5FF), blurRadius = 10f)
                    )
                )
                Text(
                    text = "KM/H",
                    color = Color.White.copy(alpha = 0.6f),
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 1.sp
                )
            }

            // SHIELD ENERGY HEALTH (Right bottom)
            Column(
                modifier = Modifier
                    .width(180.dp)
                    .clip(CutCornerShape(topEnd = 8.dp))
                    .background(Color(0xE005010B))
                    .border(1.dp, Color.White.copy(alpha = 0.15f), CutCornerShape(topEnd = 8.dp))
                    .padding(12.dp),
                horizontalAlignment = Alignment.End
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "SHIELD FORCE",
                        color = Color.White.copy(alpha = 0.5f),
                        fontSize = 9.sp,
                        fontFamily = FontFamily.Monospace
                    )
                    Text(
                        text = "${player.shield.toInt()}%",
                        color = if (player.shield < 30f) Color(0xFFFF1744) else Color(0xFF00E676),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                
                // Energy Bar
                val shieldProgress = (player.shield / player.spec.maxShield).coerceIn(0f, 1f)
                val barColor = if (player.shield < 30f) Color(0xFFFF1744) else Color(0xFF00E676)
                
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .background(Color.White.copy(alpha = 0.08f), RoundedCornerShape(2.dp))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(shieldProgress)
                            .background(barColor, RoundedCornerShape(2.dp))
                    )
                }
            }
        }
    }
}

@Composable
fun GameControls(
    isLeft: Boolean,
    onLeftChange: (Boolean) -> Unit,
    isRight: Boolean,
    onRightChange: (Boolean) -> Unit,
    isDrift: Boolean,
    onDriftChange: (Boolean) -> Unit,
    onBoostTrigger: () -> Unit,
    boostReady: Boolean
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(bottom = 16.dp, start = 16.dp, end = 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        
        // --- LEFT SIDE: STEERING ZONE (D-PAD) ---
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            // Left Button
            Button(
                onClick = {},
                modifier = Modifier
                    .size(64.dp)
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onPress = {
                                onLeftChange(true)
                                tryAwaitRelease()
                                onLeftChange(false)
                            }
                        )
                    }
                    .testTag("steer_left_button"),
                shape = CutCornerShape(topStart = 16.dp, bottomEnd = 8.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isLeft) Color(0xFF00E5FF).copy(alpha = 0.5f) else Color(0x9005010B)
                ),
                contentPadding = PaddingValues(0.dp),
                border = BorderStroke(1.5.dp, if (isLeft) Color(0xFF00E5FF) else Color.White.copy(alpha = 0.3f))
            ) {
                Text("◀", color = Color.White, fontSize = 20.sp)
            }

            // Right Button
            Button(
                onClick = {},
                modifier = Modifier
                    .size(64.dp)
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onPress = {
                                onRightChange(true)
                                tryAwaitRelease()
                                onRightChange(false)
                            }
                        )
                    }
                    .testTag("steer_right_button"),
                shape = CutCornerShape(topEnd = 16.dp, bottomStart = 8.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isRight) Color(0xFF00E5FF).copy(alpha = 0.5f) else Color(0x9005010B)
                ),
                contentPadding = PaddingValues(0.dp),
                border = BorderStroke(1.5.dp, if (isRight) Color(0xFF00E5FF) else Color.White.copy(alpha = 0.3f))
            ) {
                Text("▶", color = Color.White, fontSize = 20.sp)
            }
        }

        // --- RIGHT SIDE: ACTIONS ZONE (BOOST & DRIFT SLIDE) ---
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            // Drift Slideway
            Button(
                onClick = {},
                modifier = Modifier
                    .size(64.dp)
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onPress = {
                                onDriftChange(true)
                                tryAwaitRelease()
                                onDriftChange(false)
                            }
                        )
                    }
                    .testTag("drift_button"),
                shape = CutCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isDrift) Color(0xFFE040FB).copy(alpha = 0.5f) else Color(0x9005010B)
                ),
                contentPadding = PaddingValues(0.dp),
                border = BorderStroke(1.5.dp, if (isDrift) Color(0xFFE040FB) else Color.White.copy(alpha = 0.3f))
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("SLIDE", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Text("DRIFT", color = Color(0xFFE040FB), fontSize = 11.sp, fontWeight = FontWeight.Black)
                }
            }

            // Boost turbo thruster trigger
            Button(
                onClick = { onBoostTrigger() },
                enabled = boostReady,
                modifier = Modifier
                    .size(68.dp)
                    .testTag("boost_button"),
                shape = CutCornerShape(topStart = 8.dp, bottomEnd = 16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (boostReady) Color(0xFFFF5722) else Color(0x30404040),
                    disabledContainerColor = Color(0x20303030)
                ),
                contentPadding = PaddingValues(0.dp),
                border = BorderStroke(1.5.dp, if (boostReady) Color(0xFFFF5722) else Color.White.copy(alpha = 0.1f))
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Default.Bolt,
                        contentDescription = null,
                        tint = if (boostReady) Color.White else Color.Gray,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "BOOST",
                        color = if (boostReady) Color.White else Color.Gray,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Black,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
        }
    }
}
