package com.example.game

import androidx.compose.ui.graphics.Color
import kotlin.math.*

class GameEngine {

    companion object {
        const val TRACK_SCALE = 1.0f
        const val NUM_WAYPOINTS = 100
        const val LAP_LIMIT = 3
        const val NUM_AI_SHIPS = 5
        
        // Selected available ships specs
        val SHIP_SPECS = listOf(
            ShipSpec(
                id = "phantom",
                name = "PHANTASM-9",
                maxSpeed = 160f,       // 576 km/h
                acceleration = 32f,    // m/s^2
                handling = 1.2f,       // Very responsive
                maxShield = 100f,
                color = Color(0xFF00E5FF), // Cyan neon
                secondaryColor = Color(0xFF2979FF), // Deep Blue
                description = "Lightweight hovercraft with superb cornering and agile drifts. Fragile frame."
            ),
            ShipSpec(
                id = "viper",
                name = "VIPER-X",
                maxSpeed = 180f,       // 648 km/h
                acceleration = 45f,    // Extreme acceleration
                handling = 0.9f,       // Heavy slide
                maxShield = 120f,
                color = Color(0xFFFF1744), // Crimson neon
                secondaryColor = Color(0xFFFF9100), // Vibrant Orange
                description = "High-powered turbine prototype. Devastating straight-line speed, but wider drift arc."
            ),
            ShipSpec(
                id = "goliath",
                name = "GOLIATH-V",
                maxSpeed = 150f,       // 540 km/h
                acceleration = 25f,    // Slow spin up
                handling = 1.5f,       // Superb traction
                maxShield = 180f,      // Tank-like shielding
                color = Color(0xFFFFEA00), // Gold neon
                secondaryColor = Color(0xFF00E676), // Bright Green
                description = "Armored cruiser with extreme traction and reinforced shields. Unshakeable in collisions."
            )
        )
    }

    // Generated track points forming a rollercoaster loop
    val trackWaypoints: List<Waypoint>
    val trackLength: Float

    // Static placement of Speed Boost pads
    val boostPadSegments = setOf(8, 22, 38, 55, 72, 88)

    init {
        // Generate a rollercoaster 3D racing circuit
        val list = ArrayList<Waypoint>()
        for (i in 0 until NUM_WAYPOINTS) {
            val progress = i.toFloat() / NUM_WAYPOINTS
            val angle = progress * 2f * PI.toFloat()
            
            // Build a cloverleaf/oval complex 3D shape
            val r = 1200f + 400f * sin(angle * 3f) + 150f * cos(angle * 5f)
            val x = cos(angle) * r
            val z = sin(angle) * r
            
            // Add rollercoaster hills and valleys
            val y = sin(angle * 4f) * 120f + cos(angle * 2f) * 60f
            
            // Make tracks wider in corners, narrower in straightaways
            val width = 160f + 40f * sin(angle * 6f)
            
            list.add(Waypoint(x, y, z, width))
        }
        
        // Pre-calculate cumulative distances
        var totalDist = 0f
        for (i in 0 until NUM_WAYPOINTS) {
            val current = list[i]
            val next = list[(i + 1) % NUM_WAYPOINTS]
            val dx = next.x - current.x
            val dy = next.y - current.y
            val dz = next.z - current.z
            val dist = sqrt(dx * dx + dy * dy + dz * dz)
            current.cumulativeDistance = totalDist
            totalDist += dist
        }
        trackWaypoints = list
        trackLength = totalDist
    }

    /**
     * Interpolates position, width, and forward orientation at any arbitrary track distance.
     */
    fun getTrackDataAt(distance: Float): TrackPointInfo {
        val wrappedDist = (distance % trackLength + trackLength) % trackLength
        
        // Binary search or sequential scan to find current segment
        var index = 0
        for (i in 0 until NUM_WAYPOINTS) {
            val nextIdx = (i + 1) % NUM_WAYPOINTS
            val currentDist = trackWaypoints[i].cumulativeDistance
            var nextDist = trackWaypoints[nextIdx].cumulativeDistance
            if (nextDist < currentDist) {
                nextDist += trackLength // Handle wrap around
            }
            
            if (wrappedDist >= currentDist && (wrappedDist < nextDist || i == NUM_WAYPOINTS - 1)) {
                index = i
                break
            }
        }
        
        val nextIndex = (index + 1) % NUM_WAYPOINTS
        val current = trackWaypoints[index]
        val next = trackWaypoints[nextIndex]
        
        var currentDist = current.cumulativeDistance
        var nextDist = next.cumulativeDistance
        var t = 0f
        if (nextDist < currentDist) {
            nextDist += trackLength
        }
        val segmentLen = nextDist - currentDist
        if (segmentLen > 0f) {
            val delta = wrappedDist - currentDist
            val excess = if (delta < 0f) delta + trackLength else delta
            t = (excess / segmentLen).coerceIn(0f, 1f)
        }
        
        // Linearly interpolate 3D coordinates
        val x = current.x + (next.x - current.x) * t
        val y = current.y + (next.y - current.y) * t
        val z = current.z + (next.z - current.z) * t
        val width = current.width + (next.width - current.width) * t
        
        // Calculate forward unit vector
        val rawFx = next.x - current.x
        val rawFy = next.y - current.y
        val rawFz = next.z - current.z
        val fLen = sqrt(rawFx * rawFx + rawFy * rawFy + rawFz * rawFz)
        val fx = if (fLen > 0f) rawFx / fLen else 0f
        val fy = if (fLen > 0f) rawFy / fLen else 0f
        val fz = if (fLen > 0f) rawFz / fLen else 1f
        
        // Calculate lateral unit vector perpendicular to forward direction and global UP (0,1,0)
        // V_right = V_forward cross (0, 1, 0) => (fz, 0, -fx)
        val rLen = sqrt(fz * fz + fx * fx)
        val rx = if (rLen > 0f) fz / rLen else 1f
        val ry = 0f
        val rz = if (rLen > 0f) -fx / rLen else 0f
        
        // Vertical unit vector perpendicular to forward and right
        // V_up = V_right cross V_forward
        val ux = ry * fz - rz * fy
        val uy = rz * fx - rx * fz
        val uz = rx * fy - ry * fx
        
        return TrackPointInfo(
            x = x, y = y, z = z,
            width = width,
            segmentIndex = index,
            forwardX = fx, forwardY = fy, forwardZ = fz,
            rightX = rx, rightY = ry, rightZ = rz,
            upX = ux, upY = uy, upZ = uz
        )
    }

    /**
     * Runs physics ticks for all racing units, checks collisions, updates particles, and ranks.
     */
    fun updateRaceState(
        dt: Float,
        playerState: ShipState,
        aiShips: List<ShipState>,
        sparks: MutableList<Spark>,
        playerSteer: Float,       // -1f to +1f
        playerThrottle: Boolean,  // Accelerating or drifting
        playerDrifting: Boolean,  // Triggering sideways slide
        playerBoosting: Boolean   // Activating manual engine turbo
    ) {
        // --- 1. PLAYER PHYSICS TICK ---
        val player = playerState
        val track = getTrackDataAt(player.trackPosition)
        
        // Check if on turbo pad
        val isOnBoostPad = boostPadSegments.contains(track.segmentIndex) && abs(player.lateralOffset) < 30f
        
        // Handle booster states
        if (isOnBoostPad) {
            player.boostActive = true
            player.boostTimer = 0.5f // Half-second speed boost from pad
        }
        
        if (playerBoosting && player.boostTimer <= 0f && player.shield > 20f) {
            player.boostActive = true
            player.boostTimer = 1.5f // Long manual boost
            player.shield -= 15f     // Consumes shield energy to boost!
            
            // Spawn mega-glow sparks
            repeat(15) {
                sparks.add(
                    Spark(
                        x = track.x + track.rightX * player.lateralOffset,
                        y = track.y + track.upX * player.lateralOffset + 5f,
                        z = track.z + track.rightZ * player.lateralOffset,
                        vx = -track.forwardX * 50f + (random() - 0.5f) * 20f,
                        vy = (random() - 0.5f) * 10f,
                        vz = -track.forwardZ * 50f + (random() - 0.5f) * 20f,
                        color = Color(0xFFFF5722),
                        size = 5f + random() * 4f,
                        life = 1f,
                        decay = 2f + random() * 2f
                    )
                )
            }
        }
        
        // Acceleration / Deceleration
        val maxSpeed = if (player.boostActive) player.spec.maxSpeed * 1.35f else player.spec.maxSpeed
        val targetSpeed = if (playerThrottle) maxSpeed else 0f
        val accelRate = if (playerThrottle) player.spec.acceleration else player.spec.acceleration * 1.5f
        
        if (player.speed < targetSpeed) {
            player.speed = (player.speed + accelRate * dt).coerceAtMost(targetSpeed)
        } else if (player.speed > targetSpeed) {
            // Gradually decay boost speed or decelerate
            val deceleration = if (player.boostActive) 10f else 35f
            player.speed = (player.speed - deceleration * dt).coerceAtLeast(targetSpeed)
        }
        
        if (player.boostTimer > 0f) {
            player.boostTimer -= dt
            if (player.boostTimer <= 0f) {
                player.boostActive = false
            }
        }
        
        // Turning & Drifting Mechanics
        val baseHandling = player.spec.handling
        val isDrifting = playerDrifting && playerThrottle && abs(playerSteer) > 0.1f
        
        // Set ship orientation (visual roll/pitch/yaw)
        val targetRoll = -playerSteer * (if (isDrifting) 0.6f else 0.35f)
        player.roll = player.roll + (targetRoll - player.roll) * 10f * dt
        
        // Yaw rates
        val turnSpeed = if (isDrifting) baseHandling * 2.2f else baseHandling * 1.3f
        player.yaw = player.yaw + playerSteer * turnSpeed * dt
        
        // Side sliding / Drift slip inertia
        val gripCoefficient = if (isDrifting) 0.05f else 0.35f // Drifting causes low-friction slides
        val centripetalTarget = -playerSteer * player.speed * 0.15f
        player.slideVelocity = player.slideVelocity + (centripetalTarget - player.slideVelocity) * gripCoefficient * 8f * dt
        
        // Update lateral position across track width
        player.lateralOffset += player.slideVelocity * dt
        
        // Hovercraft floating bobbing animation
        player.height = 3.5f + sin(player.trackPosition * 0.08f) * 0.8f
        
        // Move ship forward along track
        player.trackPosition += player.speed * dt
        
        // Check for lap completion
        if (player.trackPosition >= trackLength) {
            player.trackPosition -= trackLength
            player.currentLap++
        }
        
        // Track wall boundaries collision handling
        val halfWidth = track.width / 2.0f
        if (abs(player.lateralOffset) > halfWidth - 8f) {
            // Crash/scraping sound trigger or rebound force
            val overlapSide = sign(player.lateralOffset)
            player.lateralOffset = overlapSide * (halfWidth - 9f) // Keep inside track
            player.slideVelocity = -overlapSide * player.speed * 0.4f // Bounce away
            
            // Speed penalty & shield reduction
            player.speed *= 0.5f
            player.shield = (player.shield - 180f * dt).coerceAtLeast(0f)
            
            // Spawn scraping spark particles
            val wallX = track.x + track.rightX * (overlapSide * halfWidth)
            val wallY = track.y + track.upX * (overlapSide * halfWidth) + player.height
            val wallZ = track.z + track.rightZ * (overlapSide * halfWidth)
            
            repeat(4) {
                sparks.add(
                    Spark(
                        x = wallX,
                        y = wallY,
                        z = wallZ,
                        vx = (random() - 0.5f) * 30f - track.forwardX * 20f,
                        vy = random() * 20f,
                        vz = (random() - 0.5f) * 30f - track.forwardZ * 20f,
                        color = Color(0xFFFFEB3B), // Yellow spark
                        size = 3f + random() * 3f,
                        life = 1f,
                        decay = 3f + random() * 4f
                    )
                )
            }
        }
        
        // Spawn engine thrust particles
        if (playerThrottle && random() < 0.6f) {
            val rearX = track.x + track.rightX * player.lateralOffset - track.forwardX * 8f
            val rearY = track.y + track.upX * player.lateralOffset + player.height
            val rearZ = track.z + track.rightZ * player.lateralOffset - track.forwardZ * 8f
            
            sparks.add(
                Spark(
                    x = rearX,
                    y = rearY,
                    z = rearZ,
                    vx = -track.forwardX * (player.speed * 0.3f) + (random() - 0.5f) * 10f,
                    vy = (random() - 0.5f) * 5f,
                    vz = -track.forwardZ * (player.speed * 0.3f) + (random() - 0.5f) * 10f,
                    color = if (player.boostActive) Color(0xFF00E5FF) else player.color,
                    size = 4f + random() * 3f,
                    life = 0.8f,
                    decay = 4f
                )
            )
        }
        
        // --- 2. AI COMPETITOR PHYSICS & PATHFINDING TICK ---
        for (ai in aiShips) {
            val aiTrack = getTrackDataAt(ai.trackPosition)
            
            // AI is constantly racing with randomized minor speeds and lanes
            val targetAiSpeed = if (ai.boostActive) ai.spec.maxSpeed * 1.25f else ai.spec.maxSpeed * 0.85f
            ai.speed += (targetAiSpeed - ai.speed) * 3f * dt
            
            if (ai.boostTimer > 0f) {
                ai.boostTimer -= dt
                if (ai.boostTimer <= 0f) ai.boostActive = false
            } else if (random() < 0.005f) {
                // Randomly trigger AI boost to keep challenge alive
                ai.boostActive = true
                ai.boostTimer = 1.0f
            }
            
            // AI steer target following racing waypoints
            // Every few ticks, let AI weave randomly to overtake or block
            if (random() < 0.01f) {
                ai.targetSteer = (random() - 0.5f) * (aiTrack.width * 0.5f)
            }
            
            // Gradually steer towards lane target
            val lateralDiff = ai.targetSteer - ai.lateralOffset
            ai.lateralOffset += sign(lateralDiff) * min(abs(lateralDiff), 60f * dt)
            
            // Maintain on track boundaries
            val aiHalfW = aiTrack.width / 2.0f
            if (abs(ai.lateralOffset) > aiHalfW - 8f) {
                ai.lateralOffset = sign(ai.lateralOffset) * (aiHalfW - 9f)
                ai.speed *= 0.8f // Speed loss from rubbing walls
            }
            
            // Hover animation
            ai.height = 3.5f + sin(ai.trackPosition * 0.12f) * 0.5f
            
            // Move forward
            ai.trackPosition += ai.speed * dt
            if (ai.trackPosition >= trackLength) {
                ai.trackPosition -= trackLength
                ai.currentLap++
            }
            
            // Spawn AI thruster trail
            if (random() < 0.4f) {
                val rX = aiTrack.x + aiTrack.rightX * ai.lateralOffset - aiTrack.forwardX * 8f
                val rY = aiTrack.y + aiTrack.upX * ai.lateralOffset + ai.height
                val rZ = aiTrack.z + aiTrack.rightZ * ai.lateralOffset - aiTrack.forwardZ * 8f
                sparks.add(
                    Spark(
                        x = rX, y = rY, z = rZ,
                        vx = -aiTrack.forwardX * (ai.speed * 0.2f),
                        vy = 0f,
                        vz = -aiTrack.forwardZ * (ai.speed * 0.2f),
                        color = ai.color,
                        size = 3f,
                        life = 0.5f,
                        decay = 5f
                    )
                )
            }
        }
        
        // --- 3. COLLISIONS: PLAYER VS AI & AI VS AI ---
        val allShips = listOf(player) + aiShips
        for (i in allShips.indices) {
            for (j in (i + 1) until allShips.size) {
                val s1 = allShips[i]
                val s2 = allShips[j]
                
                // Track positions distance
                val distDiff = abs(s1.trackPosition - s2.trackPosition)
                // Handle lap looping distance comparison
                val trackDist = if (distDiff > trackLength / 2f) trackLength - distDiff else distDiff
                
                if (trackDist < 12f) { // If overlapping along road
                    val lateralDist = abs(s1.lateralOffset - s2.lateralOffset)
                    if (lateralDist < 14f) { // Overlapping sideways
                        // COLLISION DETECTED!
                        val collisionForce = 45f
                        val dir = sign(s1.lateralOffset - s2.lateralOffset)
                        
                        // Push away sideways
                        s1.lateralOffset += dir * collisionForce * dt
                        s2.lateralOffset -= dir * collisionForce * dt
                        
                        // Trade speed
                        val tempS = s1.speed
                        s1.speed = (s1.speed * 0.7f).coerceAtLeast(10f)
                        s2.speed = (tempS * 0.7f).coerceAtLeast(10f)
                        
                        // Direct damage
                        if (s1.isPlayer) s1.shield = (s1.shield - 8f).coerceAtLeast(0f)
                        if (s2.isPlayer) s2.shield = (s2.shield - 8f).coerceAtLeast(0f)
                        
                        // Spawn impact sparks
                        val avgTrack = getTrackDataAt((s1.trackPosition + s2.trackPosition) / 2f)
                        val avgLat = (s1.lateralOffset + s2.lateralOffset) / 2f
                        val sparkX = avgTrack.x + avgTrack.rightX * avgLat
                        val sparkY = avgTrack.y + avgTrack.upX * avgLat + 4f
                        val sparkZ = avgTrack.z + avgTrack.rightZ * avgLat
                        
                        repeat(8) {
                            sparks.add(
                                Spark(
                                    x = sparkX, y = sparkY, z = sparkZ,
                                    vx = (random() - 0.5f) * 40f,
                                    vy = random() * 15f + 5f,
                                    vz = (random() - 0.5f) * 40f,
                                    color = Color(0xFFFFFFFF), // White flash sparks
                                    size = 4f,
                                    life = 1f,
                                    decay = 4f + random() * 4f
                                )
                            )
                        }
                    }
                }
            }
        }
        
        // --- 4. CALCULATE RANKING ---
        // Sort all ships by Lap (descending), then track position (descending)
        val sortedByRank = allShips.sortedWith(
            compareByDescending<ShipState> { it.currentLap }
                .thenByDescending { it.trackPosition }
        )
        
        for (rank in sortedByRank.indices) {
            sortedByRank[rank].raceRank = rank + 1
        }
        
        // --- 5. PARTICLE DISPERSION TICK ---
        val iterator = sparks.iterator()
        while (iterator.hasNext()) {
            val spark = iterator.next()
            spark.x += spark.vx * dt
            spark.y += spark.vy * dt
            spark.z += spark.vz * dt
            spark.life -= spark.decay * dt
            if (spark.life <= 0f) {
                iterator.remove()
            }
        }
    }

    private fun random(): Float = Math.random().toFloat()
}

/**
 * Packed helper data detailing track 3D geometric position and orientation planes.
 */
data class TrackPointInfo(
    val x: Float,
    val y: Float,
    val z: Float,
    val width: Float,
    val segmentIndex: Int,
    val forwardX: Float, val forwardY: Float, val forwardZ: Float,
    val rightX: Float, val rightY: Float, val rightZ: Float,
    val upX: Float, val upY: Float, val upZ: Float
)
