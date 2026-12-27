package com.chiyin.carmusic.playback

import android.view.KeyEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class SteeringWheelKeyAdapterTest {
    @Before
    fun reset() {
        SteeringWheelKeyAdapter.cancelLearning()
        SteeringWheelKeyAdapter.consumeCapture()
        SteeringWheelKeyAdapter.clearNotice()
        SteeringWheelKeyAdapter.updateMappings(SteeringWheelKeyAdapter.UNBOUND, SteeringWheelKeyAdapter.UNBOUND)
    }

    @Test
    fun resolvesMappedPreviousAndNextKeys() {
        SteeringWheelKeyAdapter.updateMappings(KeyEvent.KEYCODE_F5, KeyEvent.KEYCODE_F6)
        assertEquals(SteeringKeyAction.PREVIOUS, SteeringWheelKeyAdapter.resolve(KeyEvent.KEYCODE_F5))
        assertEquals(SteeringKeyAction.NEXT, SteeringWheelKeyAdapter.resolve(KeyEvent.KEYCODE_F6))
        assertNull(SteeringWheelKeyAdapter.resolve(KeyEvent.KEYCODE_F7))
    }

    @Test
    fun learnsPressedKeyAndStopsLearning() {
        SteeringWheelKeyAdapter.startLearning(SteeringKeyAction.NEXT)
        assertEquals(SteeringKeyAction.NEXT, SteeringWheelKeyAdapter.learning.value)
        assertTrue(SteeringWheelKeyAdapter.captureKey(KeyEvent.KEYCODE_F7))
        assertNull(SteeringWheelKeyAdapter.learning.value)
        val captured = SteeringWheelKeyAdapter.capture.value
        assertEquals(SteeringKeyAction.NEXT, captured?.action)
        assertEquals(KeyEvent.KEYCODE_F7, captured?.keyCode)
        assertFalse(SteeringWheelKeyAdapter.captureKey(KeyEvent.KEYCODE_F8))
    }

    @Test
    fun rejectsSystemNavigationAndVolumeKeys() {
        assertFalse(SteeringWheelKeyAdapter.isBindableKey(KeyEvent.KEYCODE_BACK))
        assertFalse(SteeringWheelKeyAdapter.isBindableKey(KeyEvent.KEYCODE_HOME))
        assertFalse(SteeringWheelKeyAdapter.isBindableKey(KeyEvent.KEYCODE_VOLUME_UP))
        assertTrue(SteeringWheelKeyAdapter.isBindableKey(KeyEvent.KEYCODE_MEDIA_NEXT))
        assertTrue(SteeringWheelKeyAdapter.isBindableKey(KeyEvent.KEYCODE_F5))
        SteeringWheelKeyAdapter.startLearning(SteeringKeyAction.PREVIOUS)
        assertTrue(SteeringWheelKeyAdapter.captureKey(KeyEvent.KEYCODE_VOLUME_DOWN))
        assertEquals(SteeringKeyAction.PREVIOUS, SteeringWheelKeyAdapter.learning.value)
        assertNull(SteeringWheelKeyAdapter.capture.value)
    }

    @Test
    fun duplicateAssignmentCanBeClearedByCaller() {
        SteeringWheelKeyAdapter.updateMappings(KeyEvent.KEYCODE_F5, KeyEvent.KEYCODE_F6)
        SteeringWheelKeyAdapter.updateMappings(KeyEvent.KEYCODE_F6, SteeringWheelKeyAdapter.UNBOUND)
        assertNull(SteeringWheelKeyAdapter.resolve(KeyEvent.KEYCODE_F5))
        assertEquals(SteeringKeyAction.PREVIOUS, SteeringWheelKeyAdapter.resolve(KeyEvent.KEYCODE_F6))
    }
}
