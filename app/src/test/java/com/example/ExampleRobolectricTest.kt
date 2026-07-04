package com.example

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.test.core.app.ApplicationProvider
import com.example.game.GameLoop
import com.example.game.ShipSpec
import com.example.game.VehiclePhysicsController
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("HyperDrive: Zero-G", appName)
  }

  @OptIn(ExperimentalCoroutinesApi::class)
  @Test
  fun `game loop starts and stops correctly`() = runTest {
    var physicsTicksCount = 0
    var renderTicksCount = 0

    val loop = GameLoop(
      scope = this,
      physicsFrequencyHz = 60,
      onPhysicsUpdate = { dt ->
        assertEquals(1.0f / 60f, dt, 0.0001f)
        physicsTicksCount++
      },
      onRenderTrigger = {
        renderTicksCount++
      }
    )

    assertFalse(loop.isRunning.value)
    
    loop.start()
    assertTrue(loop.isRunning.value)

    loop.stop()
    assertFalse(loop.isRunning.value)
  }

  @Test
  fun `vehicle physics controller accelerates and obeys drag`() {
    val spec = ShipSpec(
      id = "test_ship",
      name = "Test Interceptor",
      maxSpeed = 100f,
      acceleration = 50f,
      handling = 1.0f,
      maxShield = 100f,
      color = Color.Cyan,
      secondaryColor = Color.Blue,
      description = "Fast prototype ship."
    )
    val controller = VehiclePhysicsController(spec)

    // Initially stationary
    assertEquals(0f, controller.speed, 0.001f)

    // Accelerate for 1 second with throttle active
    controller.updatePhysics(
      dt = 1.0f,
      steeringInput = 0f,
      throttleActive = true,
      driftActive = false,
      boostActive = false,
      trackDistance = 0f
    )

    // 50 m/s^2 * 1s = 50 m/s speed
    assertEquals(50f, controller.speed, 0.001f)

    // Deactivate throttle, apply standard decay over 0.5s
    controller.updatePhysics(
      dt = 0.5f,
      steeringInput = 0f,
      throttleActive = false,
      driftActive = false,
      boostActive = false,
      trackDistance = 0f
    )

    // Speed decays due to natural drag when inactive
    assertTrue(controller.speed < 50f)
  }

  @Test
  fun `vehicle physics controller registers slide dynamics on steering and drift`() {
    val spec = ShipSpec(
      id = "test_ship",
      name = "Test Interceptor",
      maxSpeed = 100f,
      acceleration = 50f,
      handling = 1.0f,
      maxShield = 100f,
      color = Color.Cyan,
      secondaryColor = Color.Blue,
      description = "Fast prototype ship."
    )
    val controller = VehiclePhysicsController(spec)

    // Accelerate to gain speed for slide inertia
    controller.updatePhysics(1.0f, 0f, true, false, false, 0f)

    // Steer hard left with drift active
    controller.updatePhysics(
      dt = 0.1f,
      steeringInput = -1.0f,
      throttleActive = true,
      driftActive = true,
      boostActive = false,
      trackDistance = 10f
    )

    // Yaw heading should change, drift/roll should be non-zero
    assertTrue(controller.yaw != 0f)
    assertTrue(controller.roll > 0f) // rolling to the right when steering left
    assertTrue(controller.slideVelocity != 0f)
  }

  @Test
  fun `vehicle physics controller handles collisions`() {
    val spec = ShipSpec(
      id = "test_ship",
      name = "Test Interceptor",
      maxSpeed = 100f,
      acceleration = 50f,
      handling = 1.0f,
      maxShield = 100f,
      color = Color.Cyan,
      secondaryColor = Color.Blue,
      description = "Fast prototype ship."
    )
    val controller = VehiclePhysicsController(spec)
    controller.speed = 80f

    // Hit left wall (-1.0)
    controller.handleWallCollision(overlapSide = -1f, speedRetention = 0.5f)

    // Forward speed should be penalized
    assertEquals(40f, controller.speed, 0.001f)
    // Slide velocity should bounce away from left wall (+ positive)
    assertEquals(40f, controller.slideVelocity, 0.001f)
  }
}

