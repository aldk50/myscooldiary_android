package by.myscooldiary.app

import android.content.Context
import androidx.room.Room
import by.myscooldiary.app.data.CredentialStore
import by.myscooldiary.app.data.ElectivesStore
import by.myscooldiary.app.data.SettingsStore
import by.myscooldiary.app.data.TokenStore
import by.myscooldiary.app.data.UpdateStore
import by.myscooldiary.app.data.api.ESchoolApi
import by.myscooldiary.app.data.cache.RoomCache
import by.myscooldiary.app.data.db.AppDatabase
import by.myscooldiary.app.data.repository.AppRepository
import by.myscooldiary.app.util.NetworkMonitor
import by.myscooldiary.app.util.UpdateChecker
import by.myscooldiary.app.util.UpdateInstaller

/** Manual dependency container — no DI framework, no third-party services. */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val tokenStore by lazy { TokenStore(appContext) }
    val settings by lazy { SettingsStore(appContext) }
    val credentialStore by lazy { CredentialStore(appContext) }
    val updateStore by lazy { UpdateStore(appContext) }
    val updateChecker by lazy { UpdateChecker() }
    val updateInstaller by lazy { UpdateInstaller(appContext) }
    val electivesStore by lazy { ElectivesStore(appContext) }
    val repository by lazy {
        AppRepository(
            context = appContext,
            tokenStore = tokenStore,
            settings = settings,
            credentialStore = credentialStore,
            cache = RoomCache(Room.databaseBuilder(appContext, AppDatabase::class.java, "myscooldiary-cache.db").build().cachedEntries()),
            apiFactory = { ESchoolApi(tokenStore) },
            networkMonitor = NetworkMonitor(appContext),
        )
    }
}
