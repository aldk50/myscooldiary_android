package by.myscooldiary.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import by.myscooldiary.app.R
import by.myscooldiary.app.data.AuthSession
import by.myscooldiary.app.data.ElectivesStore
import by.myscooldiary.app.data.SettingsStore
import by.myscooldiary.app.data.StoredCredentials
import by.myscooldiary.app.data.UpdateStore
import by.myscooldiary.app.data.api.dto.ChildDto
import by.myscooldiary.app.data.model.Elective
import by.myscooldiary.app.data.repository.AppRepository
import by.myscooldiary.app.data.repository.Phase
import by.myscooldiary.app.util.UpdateChecker
import by.myscooldiary.app.util.UpdateInfo
import by.myscooldiary.app.util.UpdateInstaller
import by.myscooldiary.app.util.UpdateResult
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class AppViewModel(
    private val repository: AppRepository,
    private val settings: SettingsStore,
    private val updateChecker: UpdateChecker,
    private val updateStore: UpdateStore,
    private val updateInstaller: UpdateInstaller,
    private val electivesStore: ElectivesStore,
) : ViewModel() {
    val state = repository.state
    val settingsState = settings.state
    val networkOnline = repository.networkOnline
    val electives = electivesStore.electives

    private val _toggleError = MutableSharedFlow<Int>()
    val toggleError: SharedFlow<Int> = _toggleError.asSharedFlow()
    private val _updateInfo = MutableStateFlow<UpdateInfo?>(null)
    val updateInfo: StateFlow<UpdateInfo?> = _updateInfo.asStateFlow()
    private val _updateMessage = MutableSharedFlow<Int>()
    val updateMessage: SharedFlow<Int> = _updateMessage.asSharedFlow()

    fun bootstrap() = viewModelScope.launch {
        repository.bootstrap()
        repository.loadGrades()
        warmOtherChildrenCache()
        checkForUpdates()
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

    fun setUpdateCheckEnabled(enabled: Boolean) {
        settings.setUpdateCheckEnabled(enabled)
    }

    fun setUpdateWifiOnly(enabled: Boolean) {
        settings.setUpdateWifiOnly(enabled)
    }

    fun checkForUpdates(force: Boolean = false) = viewModelScope.launch {
        val prefs = settings.state.value
        if (!force && !prefs.updateCheckEnabled) return@launch
        if (!repository.networkOnline.value) {
            if (force) _updateMessage.emit(R.string.no_connection)
            return@launch
        }
        if (prefs.updateWifiOnly && !repository.networkIsWifi()) {
            if (force) _updateMessage.emit(R.string.update_wifi_only)
            return@launch
        }
        if (!updateStore.shouldCheck(force, System.currentTimeMillis())) return@launch
        updateStore.markChecked()
        when (val result = updateChecker.check()) {
            is UpdateResult.Available -> {
                if (result.info.tag != updateStore.skippedVersion()) {
                    _updateInfo.value = result.info
                }
            }
            UpdateResult.None -> if (force) _updateMessage.emit(R.string.update_no_update)
            UpdateResult.Error -> if (force) _updateMessage.emit(R.string.update_check_failed)
        }
    }

    fun updateLater() {
        _updateInfo.value = null
        updateStore.remindNextLaunch()
    }

    fun updateSkip() {
        val info = _updateInfo.value ?: return
        updateStore.skipVersion(info.tag)
        _updateInfo.value = null
    }

    fun updateInstall() = viewModelScope.launch {
        val info = _updateInfo.value ?: return@launch
        _updateInfo.value = null
        if (!updateInstaller.canInstallApks()) {
            _updateMessage.emit(R.string.update_install_permission)
            updateInstaller.openInstallPermissionSettings()
            return@launch
        }
        val id = updateInstaller.download(info, settings.state.value.updateWifiOnly)
        updateStore.setPendingDownloadId(id)
        _updateMessage.emit(R.string.update_download_started)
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

    fun upsertElective(elective: Elective) = electivesStore.upsert(elective)

    fun deleteElective(id: String) = electivesStore.delete(id)

    fun newElectiveId(): String = electivesStore.newId()
}
