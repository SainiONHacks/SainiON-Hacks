package com.sainion.callvault.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.sainion.callvault.data.Recording
import com.sainion.callvault.data.RecordingRepository
import com.sainion.callvault.util.Prefs
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class RecordingsViewModel(app: Application) : AndroidViewModel(app) {

    private val repo = RecordingRepository.get(app)
    private val prefs = Prefs(app)

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query

    private val _autoSpeaker = MutableStateFlow(prefs.autoSpeaker)
    val autoSpeaker: StateFlow<Boolean> = _autoSpeaker

    fun setAutoSpeaker(enabled: Boolean) {
        prefs.autoSpeaker = enabled
        _autoSpeaker.value = enabled
    }

    val recordings: StateFlow<List<Recording>> =
        _query
            .flatMapLatest { repo.search(it) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun onQueryChange(q: String) { _query.value = q }

    fun toggleStar(rec: Recording) = viewModelScope.launch { repo.toggleStar(rec) }

    fun delete(rec: Recording) = viewModelScope.launch { repo.delete(rec) }

    fun setTags(rec: Recording, tags: String) =
        viewModelScope.launch { repo.update(rec.copy(tags = tags)) }
}
