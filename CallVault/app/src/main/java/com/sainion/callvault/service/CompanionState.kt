package com.sainion.callvault.service

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Process-wide state for the Companion Recorder ("dual recording" second-phone mode) so the UI
 * can reflect whether a manual recording is in progress even after navigating away and back.
 */
object CompanionState {
    private val _isRecording = MutableStateFlow(false)
    val isRecording: StateFlow<Boolean> = _isRecording

    private val _startedAt = MutableStateFlow(0L)
    val startedAt: StateFlow<Long> = _startedAt

    fun onStarted(startedAt: Long) {
        _startedAt.value = startedAt
        _isRecording.value = true
    }

    fun onStopped() {
        _isRecording.value = false
        _startedAt.value = 0L
    }
}
