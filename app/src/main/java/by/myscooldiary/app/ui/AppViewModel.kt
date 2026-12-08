package by.myscooldiary.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import by.myscooldiary.app.data.AuthSession
import by.myscooldiary.app.data.SettingsStore
import by.myscooldiary.app.data.api.dto.ChildDto
import by.myscooldiary.app.data.repository.AppRepository
import kotlinx.coroutines.launch

class AppViewModel(
    private val repository: AppRepository,
    private val settings: SettingsStore,
) : ViewModel() {
    val state = repository.state
    val settingsState = settings.state
    val networkOnline = repository.networkOnline

    fun bootstrap() = viewModelScope.launch {
        repository.bootstrap()
        repository.loadGrades()
        warmOtherChildrenCache()
    }

    private fun warmOtherChildrenCache() = viewModelScope.launch {
        repository.cacheAllChildren()
    }

    fun login(session: AuthSession) = viewModelScope.launch {
        repository.login(session)
        repository.loadGrades()
        warmOtherChildrenCache()
    }

    fun refresh(force: Boolean = false) = viewModelScope.launch {
        if (repository.refresh(force)) repository.loadGrades()
    }

    /** Pull-to-refresh: no network request while offline. */
    fun pullToRefresh() = viewModelScope.launch {
        if (!repository.networkOnline.value) return@launch
        if (repository.refresh(force = true)) {
            repository.loadGrades()
            repository.loadBells()
        }
    }

    fun loadWeek(uuid: String) = viewModelScope.launch {
        // Quarter analytics do not depend on the displayed week: avoid a full
        // grades refetch (subjects, finals, all weeks) on every week switch.
        repository.loadWeek(uuid)
    }

    /** Fast return to the real current week without a full refresh. */
    fun resetToCurrentWeek() = viewModelScope.launch {
        state.value.actualWeekUuid?.let { repository.loadWeek(it) }
    }

    fun selectChild(child: ChildDto) = viewModelScope.launch {
        repository.selectChild(child)
        repository.loadGrades()
    }

    fun loadBells() = viewModelScope.launch { repository.loadBells() }

    fun connectionLost() = viewModelScope.launch { repository.onConnectionLost() }

    fun connectionRestored() {
        repository.onConnectionRestored()
        refresh(force = true)
    }

    fun subjectTitle(key: String): String = repository.subjectTitle(key)

    fun logout() = viewModelScope.launch { repository.logout() }

    fun setTheme(mode: String) = settings.setTheme(mode)

    fun setAccent(id: String) = settings.setAccent(id)

    fun setActiveChild(id: String) = settings.setActiveChild(id)
}
