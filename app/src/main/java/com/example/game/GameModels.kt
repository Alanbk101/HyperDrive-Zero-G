package com.example.game

import androidx.compose.ui.graphics.Color

/**
 * Technical specification for a selectable racing spacecraft.
 */
data class ShipSpec(
    val id: String,
    val name: String,
    val maxSpeed: Float,       // m/s (e.g. 150m/s = 540km/h)
    val acceleration: Float,   // m/s^2
    val handling: Float,       // Steering turn coefficient (0.5 to 1.5)
    val maxShield: Float,      // Max health points
    val color: Color,          // Core visual neon color
    val secondaryColor: Color,  // Highlight color
    val description: String
)

/**
 * A 3D Node representing a slice of the racetrack circuit.
 */
data class Waypoint(
    val x: Float,
    val y: Float,
    val z: Float,
    val width: Float,
    var cumulativeDistance: Float = 0f
)

/**
 * State representing a single ship (either player or AI competitor).
 */
data class ShipState(
    val id: String,
    val name: String,
    val isPlayer: Boolean,
    val color: Color,
    val spec: ShipSpec,
    
    // Position metrics along track
    var trackPosition: Float = 0f, // Distance along spline in meters
    var lateralOffset: Float = 0f, // Meters left (-) or right (+) of track center
    var height: Float = 0f,        // Floating altitude above track bed
    
    // Physical state
    var speed: Float = 0f,         // m/s
    var yaw: Float = 0f,           // Visual yaw rotation in radians
    var pitch: Float = 0f,         // Visual pitch (hills/jumps)
    var roll: Float = 0f,          // Visual bank/roll in radians
    var slideVelocity: Float = 0f, // Sideways sliding inertia (drift)
    var boostActive: Boolean = false,
    var boostTimer: Float = 0f,
    
    // Status metrics
    var shield: Float = 100f,
    var currentLap: Int = 1,
    var raceRank: Int = 1,
    
    // Controls (mainly for AI pathfinding and player inputs)
    var targetSteer: Float = 0f,   // -1 (Left) to +1 (Right)
    var targetThrottle: Float = 0f // 0 to 1
)

/**
 * Visual neon spark particles spawned during wall drifts, engine thrusts, or impacts.
 */
data class Spark(
    var x: Float,
    var y: Float,
    var z: Float,
    val vx: Float,
    val vy: Float,
    val vz: Float,
    val color: Color,
    var size: Float,
    var life: Float,       // 1.0 down to 0.0
    val decay: Float       // Speed of disappearance
)

/**
 * Parallax background star for immersive speed sensation.
 */
data class Star(
    val x: Float,
    val y: Float,
    val z: Float,
    val brightness: Float
)
