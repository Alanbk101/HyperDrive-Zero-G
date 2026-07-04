package com.example.game

import kotlin.math.*

/**
 * Handles the high-speed floating/drifting physics for Zero-G spacecraft.
 * Encapsulates thrust, linear and angular drag, drift slip ratio, suspension heights,
 * and wall deflection/rebound calculations.
 */
class VehiclePhysicsController(
    private val spec: ShipSpec
) {
    // Current physical attributes
    var speed = 0f          // Forward velocity (m/s)
    var slideVelocity = 0f  // Sideways sliding/drifting velocity (m/s)
    var yaw = 0f            // Heading angle (radians)
    var pitch = 0f          // Visual pitch (radians)
    var roll = 0f           // Visual banking roll (radians)
    var height = 3.5f       // Float altitude above track bed

    // Friction & Drag Coefficients
    companion object {
        const val BASE_DRAG = 0.15f        // Atmospheric friction coefficient
        const val SQUARED_DRAG = 0.0002f   // Drag coefficient proportional to speed squared (high-speed resistance)
        const val SUSPENSION_BOB_FREQ = 0.08f
        const val SUSPENSION_BOB_AMP = 0.8f
    }

    /**
     * Ticks the spacecraft physical movement.
     *
     * @param dt Elapsed delta time in seconds.
     * @param steeringInput Steering command from -1.0 (Left) to +1.0 (Right).
     * @param throttleActive Whether thruster propulsion is active.
     * @param driftActive Whether drift slide overrides traction grip.
     * @param boostActive Whether manual/turbo booster system is firing.
     * @param trackDistance Current distance progress along track to animate hover.
     */
    fun updatePhysics(
        dt: Float,
        steeringInput: Float,
        throttleActive: Boolean,
        driftActive: Boolean,
        boostActive: Boolean,
        trackDistance: Float
    ) {
        // 1. FORWARD PROPULSION & VELOCITY-BASED DRAG
        val maxPotentialSpeed = if (boostActive) spec.maxSpeed * 1.35f else spec.maxSpeed
        val targetForwardSpeed = if (throttleActive) maxPotentialSpeed else 0f
        val currentAcceleration = if (throttleActive) spec.acceleration else spec.acceleration * 1.5f

        if (speed < targetForwardSpeed) {
            speed = (speed + currentAcceleration * dt).coerceAtMost(targetForwardSpeed)
        } else if (speed > targetForwardSpeed) {
            // Apply drag decay or braking
            val naturalDecay = (BASE_DRAG * speed + SQUARED_DRAG * speed * speed) * dt
            val standardBraking = if (boostActive) 10f else 35f
            speed = (speed - (standardBraking + naturalDecay)).coerceAtLeast(targetForwardSpeed)
        }

        // 2. STEERING & YAW DYNAMICS
        // Drifting loosens steering grip, allowing sharper pivoting but wider slide angles
        val baseHandling = spec.handling
        val isDrifting = driftActive && throttleActive && abs(steeringInput) > 0.1f
        val turnRate = if (isDrifting) baseHandling * 2.2f else baseHandling * 1.3f
        
        yaw += steeringInput * turnRate * dt

        // Visual roll/banking depending on turn intensity and drift condition
        val targetRoll = -steeringInput * (if (isDrifting) 0.6f else 0.35f)
        roll += (targetRoll - roll) * 10f * dt

        // 3. DRIFT PHYSICS & SLIDE INERTIA
        // When sliding (drifting), lateral traction coefficient drops significantly,
        // letting centripetal inertia drag the vehicle sideways.
        val lateralGrip = if (isDrifting) 0.05f else 0.35f
        val centripetalSlideTarget = -steeringInput * speed * 0.15f
        
        slideVelocity += (centripetalSlideTarget - slideVelocity) * lateralGrip * 8f * dt

        // 4. SUSPENSION & HOVER ALTITUDE
        // Floating animation using sinusoidal wave over the track progress distance
        height = 3.5f + sin(trackDistance * SUSPENSION_BOB_FREQ) * SUSPENSION_BOB_AMP
    }

    /**
     * Resolves collisions against track boundaries by deflecting velocities and applying damage.
     *
     * @param overlapSide Direction of the wall hit (-1f for left wall, 1f for right wall).
     * @param speedRetention Efficiency of bounce energy transfer (typically 0.4f to 0.7f).
     */
    fun handleWallCollision(overlapSide: Float, speedRetention: Float = 0.4f) {
        // Deflect lateral velocity away from wall
        slideVelocity = -overlapSide * speed * speedRetention
        // Speed penalty from rubbing barriers
        speed *= 0.5f
    }
}
