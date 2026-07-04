package com.example.game

import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.*

enum class GameScreenState {
    MENU, RACING, RESULTS
}

enum class RaceOutcome {
    FINISHED, DESTRUCTED
}

class GameViewModel : ViewModel() {

    private val engine = GameEngine()

    // Screen navigation state
    private val _screenState = MutableStateFlow(GameScreenState.MENU)
    val screenState: StateFlow<GameScreenState> = _screenState.asStateFlow()

    // Racing results state
    private val _raceOutcome = MutableStateFlow(RaceOutcome.FINISHED)
    val raceOutcome: StateFlow<RaceOutcome> = _raceOutcome.asStateFlow()

    // Ship selection
    private val _selectedShip = MutableStateFlow(GameEngine.SHIP_SPECS[0])
    val selectedShip: StateFlow<ShipSpec> = _selectedShip.asStateFlow()

    // Active race states
    private val _playerState = MutableStateFlow<ShipState?>(null)
    val playerState: StateFlow<ShipState?> = _playerState.asStateFlow()

    private val _aiShips = MutableStateFlow<List<ShipState>>(emptyList())
    val aiShips: StateFlow<List<ShipState>> = _aiShips.asStateFlow()

    // Sparks and starfield particles
    val sparks = mutableStateListOf<Spark>()
    val stars = ArrayList<Star>()

    // Game stats
    private val _raceTime = MutableStateFlow(0f)
    val raceTime: StateFlow<Float> = _raceTime.asStateFlow()

    private val _bestTime = MutableStateFlow<Float?>(null)
    val bestTime: StateFlow<Float?> = _bestTime.asStateFlow()

    // Transient controller state
    private var currentSteer = 0f
    private var currentThrottle = false
    private var currentDrifting = false
    private var currentBoosting = false

    init {
        // Initialize star background with static randomized 3D coordinate stars
        for (i in 0 until 180) {
            val theta = Math.random().toFloat() * 2f * Math.PI.toFloat()
            val phi = acos(Math.random().toFloat() * 2f - 1f)
            val dist = 2500f + Math.random().toFloat() * 1000f // Far away dome
            
            val x = dist * sin(phi) * cos(theta)
            val y = dist * sin(phi) * sin(theta) + 400f // Tilt sky upwards slightly
            val z = dist * cos(phi)
            
            stars.add(Star(x, y, z, 0.4f + Math.random().toFloat() * 0.6f))
        }
    }

    fun selectShip(spec: ShipSpec) {
        _selectedShip.value = spec
    }

    fun startRace() {
        val selected = _selectedShip.value
        
        // Reset player state
        val player = ShipState(
            id = "player",
            name = selected.name,
            isPlayer = true,
            color = selected.color,
            spec = selected,
            trackPosition = 0f,
            lateralOffset = 0f,
            speed = 0f,
            shield = selected.maxShield
        )
        _playerState.value = player

        // Generate 5 AI Competitors
        val specs = GameEngine.SHIP_SPECS
        val list = ArrayList<ShipState>()
        val aiNames = listOf("VALKYRIE", "NEON SHADOW", "STARDUST", "ZENITH-7", "COSMIC FALCON")
        val aiColors = listOf(
            Color(0xFFE040FB), // Fuchsia
            Color(0xFF00E676), // Bright Green
            Color(0xFFFF9100), // Amber orange
            Color(0xFF7C4DFF), // Purple
            Color(0xFFFF5252)  // Bright red
        )
        
        for (i in 0 until GameEngine.NUM_AI_SHIPS) {
            val randomSpecIndex = i % specs.size
            val offsetSpacing = (i + 1) * -35f // Position behind player on start line grid
            val startLane = if (i % 2 == 0) -25f else 25f
            
            list.add(
                ShipState(
                    id = "ai_$i",
                    name = aiNames[i],
                    isPlayer = false,
                    color = aiColors[i],
                    spec = specs[randomSpecIndex],
                    trackPosition = engine.trackLength + offsetSpacing, // Support wrap start coordinates
                    lateralOffset = startLane,
                    speed = 0f,
                    shield = specs[randomSpecIndex].maxShield
                )
            )
        }
        _aiShips.value = list
        
        // Reset game clocks and controls
        _raceTime.value = 0f
        sparks.clear()
        currentSteer = 0f
        currentThrottle = false
        currentDrifting = false
        currentBoosting = false
        
        _screenState.value = GameScreenState.RACING
    }

    fun exitToMenu() {
        _screenState.value = GameScreenState.MENU
    }

    fun updateControls(steer: Float, throttle: Boolean, drift: Boolean, boost: Boolean) {
        currentSteer = steer
        currentThrottle = throttle
        currentDrifting = drift
        currentBoosting = boost
    }

    /**
     * Ticks the physics and game engines. Triggered from visual Compose VSYNC frame callbacks.
     */
    fun tick(dt: Float) {
        if (_screenState.value != GameScreenState.RACING) return
        val player = _playerState.value ?: return

        // Tick updates across engine
        engine.updateRaceState(
            dt = dt,
            playerState = player,
            aiShips = _aiShips.value,
            sparks = sparks,
            playerSteer = currentSteer,
            playerThrottle = currentThrottle,
            playerDrifting = currentDrifting,
            playerBoosting = currentBoosting
        )

        _raceTime.value += dt

        // Out of energy / explosion crash
        if (player.shield <= 0f) {
            _raceOutcome.value = RaceOutcome.DESTRUCTED
            _screenState.value = GameScreenState.RESULTS
        } 
        // Victory lap complete
        else if (player.currentLap > GameEngine.LAP_LIMIT) {
            _raceOutcome.value = RaceOutcome.FINISHED
            val finalTime = _raceTime.value
            val currentBest = _bestTime.value
            if (currentBest == null || finalTime < currentBest) {
                _bestTime.value = finalTime
            }
            _screenState.value = GameScreenState.RESULTS
        }
    }

    fun getTrackEngine(): GameEngine = engine
}
