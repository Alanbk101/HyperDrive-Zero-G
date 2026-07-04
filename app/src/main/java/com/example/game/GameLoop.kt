package com.example.game

import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * A highly precise, deterministic game loop engine that implements the classic 
 * "Fix Your Timestep" accumulator pattern.
 *
 * It decouples the physics ticks (always executed at a constant internal delta, e.g., 60Hz)
 * from the rendering/refresh rate of the Android viewport, preventing tunneling issues
 * during extreme spacecraft speeds.
 */
class GameLoop(
    private val scope: CoroutineScope,
    private val physicsFrequencyHz: Int = 60,
    private val onPhysicsUpdate: (Float) -> Unit,
    private val onRenderTrigger: () -> Unit
) {
    private var job: Job? = null
    
    // Fixed delta-time step (e.g., ~0.01667 seconds for 60Hz physics)
    val fixedDeltaTime: Float = 1.0f / physicsFrequencyHz
    
    private val _isRunning = MutableStateFlow(false)
    val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

    /**
     * Commences execution of the background game loop thread.
     */
    fun start() {
        if (_isRunning.value) return
        _isRunning.value = true

        job = scope.launch(Dispatchers.Default) {
            var lastTimeNanos = System.nanoTime()
            var accumulator = 0f

            while (isActive && _isRunning.value) {
                val currentTimeNanos = System.nanoTime()
                val elapsedSeconds = ((currentTimeNanos - lastTimeNanos) / 1_000_000_000f).coerceIn(0f, 0.1f)
                lastTimeNanos = currentTimeNanos

                accumulator += elapsedSeconds

                // 1. DETERMINISTIC PHYSICS CYCLE
                // Run as many updates as needed to consume the accumulated real-world delta time
                while (accumulator >= fixedDeltaTime) {
                    onPhysicsUpdate(fixedDeltaTime)
                    accumulator -= fixedDeltaTime
                }

                // 2. DISPATCH UI REFRESH EVENT
                // Signals Composable viewports to redraw ship states
                withContext(Dispatchers.Main) {
                    onRenderTrigger()
                }

                // Yield to allow other coroutines to execute smoothly
                delay(1)
            }
        }
    }

    /**
     * Suspends the game loop loop sequence.
     */
    fun stop() {
        _isRunning.value = false
        job?.cancel()
        job = null
    }
}
