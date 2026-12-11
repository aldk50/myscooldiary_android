package by.myscooldiary.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import by.myscooldiary.app.R
import by.myscooldiary.app.data.AuthSession
import by.myscooldiary.app.data.SettingsStore
import by.myscooldiary.app.data.StoredCredentials
import by.myscooldiary.app.data.api.dto.ChildDto
import by.myscooldiary.app.data.repository.AppRepository
import by.myscooldiary.app.data.repository.Phase
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch

class AppViewModel(
    private val repository: AppRepository,
    private val settings: SettingsStore,
) : ViewModel() {
    val state = repository.state
    val settingsState = settings.state
    val networkOnline = repository.networkOnline

    private val _toggleError = MutableSharedFlow<Int>()
    val toggleError: SharedFlow<Int> = _toggleError.asSharedFlow()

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

    /** WebView login: optionally keep the credentials typed on the site. */
    fun loginFromWeb(session: AuthSession, credentials: StoredCredentials?) =
        viewModelScope.launch {
            if (credentials != null) repository.saveWebCredentials(credentials)
            repository.login(session)
            repository.loadGrades()
            warmOtherChildrenCache()
        }

    fun loginWithCredentials(
        login: String,
        password: String,
        remember: Boolean,
        onError: () -> Unit,
    ) = viewModelScope.launch {
        try {
            repository.loginWithCredentials(login, password, remember)
            repository.loadGrades()
            warmOtherChildrenCache()
        } catch (e: Exception) {
            onError()
        }
    }

    fun loginWithStoredCredentials(onError: () -> Unit) =
        viewModelScope.launch {
            val ok = runCatching { repository.loginWithStoredCredentials() }.getOrDefault(false)
            if (!ok) {
                onError()
                return@launch
            }
            repository.loadGrades()
            warmOtherChildrenCache()
        }

    fun clearLoginMessage() = repository.clearLoginMessage()

    fun setAutoLoginEnabled(enabled: Boolean) = viewModelScope.launch {
        if (enabled && !repository.credentialsAvailable.value) {
            _toggleError.emit(R.string.credentials_missing)
            return@launch
        }
        repository.setAutoLoginEnabled(enabled)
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
        if (state.value.phase is Phase.WaitingForNetwork) {
            bootstrap()
        } else {
            refresh(force = true)
        }
    }

    fun subjectTitle(key: String): String = repository.subjectTitle(key)

    fun logout() = viewModelScope.launch { repository.logout() }

    fun setTheme(mode: String) = settings.setTheme(mode)

    fun setAccent(id: String) = settings.setAccent(id)

    fun setActiveChild(id: String) = settings.setActiveChild(id)
}
