package by.myscooldiary.app.ui

import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.material3.rememberDrawerState
import by.myscooldiary.app.R
import by.myscooldiary.app.ui.components.BannerKind
import by.myscooldiary.app.ui.components.BannerState
import by.myscooldiary.app.ui.components.CachedBanner
import by.myscooldiary.app.ui.components.ConnectivityBanner
import by.myscooldiary.app.ui.components.ConnectivityBannerTransitions
import by.myscooldiary.app.ui.components.ClassStudentSubtitle
import by.myscooldiary.app.ui.components.EmptyState
import by.myscooldiary.app.ui.components.LoadingState
import by.myscooldiary.app.ui.bells.BellsScreen
import by.myscooldiary.app.ui.diary.DiaryScreen
import by.myscooldiary.app.ui.electives.ElectivesScreen
import by.myscooldiary.app.ui.grades.GradesScreen
import by.myscooldiary.app.ui.grades.SubjectDetailScreen
import by.myscooldiary.app.ui.login.LoginScreen
import by.myscooldiary.app.ui.settings.SettingsScreen
import by.myscooldiary.app.ui.theme.AppTheme
import by.myscooldiary.app.data.repository.Phase
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun MyScoolDiaryApp(viewModel: AppViewModel) {
    val state by viewModel.state.collectAsState()
    val settings by viewModel.settingsState.collectAsState()
    val updateInfo by viewModel.updateInfo.collectAsState()

    AppTheme(settings.themeMode, settings.accentId) {
        val lifecycleOwner = LocalLifecycleOwner.current
        DisposableEffect(lifecycleOwner) {
            val observer = LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_RESUME) viewModel.refresh()
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
        }
        LaunchedEffect(Unit) { viewModel.bootstrap() }
        // Watch connectivity at app level so auto sign-in also resumes when
        // the user is on the login/waiting screen, not only in MainContent.
        LaunchedEffect(Unit) {
            var previous: Boolean? = null
            viewModel.networkOnline.collect { online ->
                val wasKnown = previous != null
                previous = online
                if (!wasKnown) {
                    if (!online) viewModel.connectionLost()
                } else {
                    if (online) viewModel.connectionRestored() else viewModel.connectionLost()
                }
            }
        }

        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            when (val phase = state.phase) {
                Phase.LoggedOut -> LoginScreen(
                    onLoggedIn = { session, activeChildId, credentials ->
                        if (activeChildId != null && settings.activeChildId == null) {
                            viewModel.setActiveChild(activeChildId)
                        }
                        viewModel.loginFromWeb(session, credentials)
                    },
                )

                Phase.Loading -> LoadingState(
                    text = stringResource(R.string.loading),
                    modifier = Modifier.fillMaxSize(),
                )

                is Phase.Failed -> EmptyState(
                    iconPainter = painterResource(R.drawable.ic_app_wifi_off),
                    title = stringResource(R.string.no_data),
                    description = phase.message,
                    actionLabel = stringResource(R.string.retry),
                    onAction = { viewModel.bootstrap() },
                    modifier = Modifier.fillMaxSize(),
                )

                Phase.WaitingForNetwork -> EmptyState(
                    iconPainter = painterResource(R.drawable.ic_app_wifi_off),
                    title = stringResource(R.string.no_connection),
                    description = stringResource(R.string.waiting_for_network),
                    actionLabel = stringResource(R.string.retry),
                    onAction = { viewModel.bootstrap() },
                    modifier = Modifier.fillMaxSize(),
                )

                Phase.Ready -> MainContent(state, settings, viewModel)
            }
        }

        updateInfo?.let { info ->
            AlertDialog(
                onDismissRequest = { viewModel.updateLater() },
                title = { Text(stringResource(R.string.update_available_title)) },
                text = {
                    Text(stringResource(R.string.update_available_message, info.tag))
                },
                confirmButton = {
                    TextButton(onClick = { viewModel.updateInstall() }) {
                        Text(stringResource(R.string.update_install))
                    }
                },
                dismissButton = {
                    Row {
                        TextButton(onClick = { viewModel.updateLater() }) {
                            Text(stringResource(R.string.update_later))
                        }
                        TextButton(onClick = { viewModel.updateSkip() }) {
                            Text(stringResource(R.string.update_skip))
                        }
                    }
                },
            )
        }
    }
}

private enum class Tab(val route: String, val labelRes: Int) {
    DIARY("diary", R.string.tab_diary),
    GRADES("grades", R.string.tab_grades),
    BELLS("bells", R.string.tab_bells),
}

/** Surname and first name only — the API also returns a patronymic. */
private fun childShortName(name: String): String =
    name.trim().split(Regex("\\s+")).take(2).joinToString(" ")

@Composable
private fun StudentSelector(
    state: by.myscooldiary.app.data.repository.AppState,
    viewModel: AppViewModel,
) {
    if (state.children.size <= 1) return
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Text(
            stringResource(R.string.child),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        state.children.forEach { child ->
            val id = child.id.orEmpty()
            Row(
                modifier = Modifier.fillMaxWidth()
                    .clickable { viewModel.selectChild(child) }
                    .padding(vertical = 8.dp),
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
            ) {
                Text(
                    childShortName(child.displayName.ifBlank { id }),
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (state.activeChild?.id == id) {
                    Icon(
                        Icons.Filled.Check,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}

@Composable
private fun MainContent(
    state: by.myscooldiary.app.data.repository.AppState,
    settings: by.myscooldiary.app.data.AppSettings,
    viewModel: AppViewModel,
) {
    val navController: NavHostController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    var banner by remember { mutableStateOf(BannerState()) }
    val transitions = remember { ConnectivityBannerTransitions() }
    LaunchedEffect(Unit) {
        var previous: Boolean? = null
        viewModel.networkOnline.collect { online ->
            val wasKnown = previous != null
            previous = online
            if (!wasKnown) {
                if (online) return@collect
                banner = transitions.initial(online)
            } else {
                banner = transitions.changed(online)
            }
        }
    }

    // A new banner state restarts its own timer. Cancelling a single shared
    // job used to leave a stale collapse from the previous transition.
    LaunchedEffect(banner) {
        val kind = banner.kind
        if (kind == BannerKind.NONE || !banner.expanded) return@LaunchedEffect
        delay(transitions.duration(kind))
        banner = transitions.afterTimeout(kind)
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(modifier = Modifier.fillMaxWidth(0.9f)) {
                Spacer(Modifier.height(16.dp))
                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                    ) {
                        Image(
                            painter = painterResource(R.drawable.ic_launcher_foreground),
                            contentDescription = null,
                            modifier = Modifier.size(76.dp).padding(end = 12.dp),
                        )
                        Text(
                            stringResource(R.string.app_name),
                            style = MaterialTheme.typography.titleLarge,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = {
                            scope.launch { drawerState.close() }
                            if (currentRoute != "settings") {
                                navController.navigate("settings") {
                                    popUpTo(Tab.DIARY.route) { inclusive = false }
                                    launchSingleTop = true
                                }
                            }
                        }) {
                            Icon(
                                Icons.Filled.Settings,
                                contentDescription = stringResource(R.string.tab_settings),
                            )
                        }
                    }
                    // Full width for the pupil name: the enlarged icon no longer
                    // steals space from it.
                    ClassStudentSubtitle(state.className, state.studentName)
                }
                Spacer(Modifier.height(8.dp))
                StudentSelector(state, viewModel)
                Spacer(Modifier.height(12.dp))
                Tab.entries.forEach { tab ->
                    NavigationDrawerItem(
                        label = { Text(stringResource(tab.labelRes)) },
                        icon = {
                            Icon(
                                when (tab) {
                                    Tab.DIARY -> painterResource(R.drawable.ic_app_book)
                                    Tab.GRADES -> painterResource(R.drawable.ic_app_bar_chart)
                                    Tab.BELLS -> painterResource(R.drawable.ic_app_schedule)
                                },
                                contentDescription = null,
                            )
                        },
                        selected = currentRoute == tab.route,
                        onClick = {
                            scope.launch { drawerState.close() }
                            if (currentRoute != tab.route) {
                                navController.navigate(tab.route) {
                                    popUpTo(Tab.DIARY.route) { inclusive = false }
                                    launchSingleTop = true
                                }
                            }
                        },
                        modifier = Modifier.padding(horizontal = 12.dp),
                    )
                }
                NavigationDrawerItem(
                    label = { Text(stringResource(R.string.electives_title)) },
                    icon = {
                        Icon(
                            painterResource(R.drawable.ic_app_book),
                            contentDescription = null,
                        )
                    },
                    selected = currentRoute == "electives",
                    onClick = {
                        scope.launch { drawerState.close() }
                        if (currentRoute != "electives") {
                            navController.navigate("electives") {
                                popUpTo(Tab.DIARY.route) { inclusive = false }
                                launchSingleTop = true
                            }
                        }
                    },
                    modifier = Modifier.padding(horizontal = 12.dp),
                )
            }
        },
    ) {
        Scaffold { padding ->
            Column(Modifier.padding(padding).fillMaxSize()) {
                AnimatedVisibility(
                    visible = state.isShowingCachedData,
                    enter = slideInVertically(initialOffsetY = { h: Int -> -h }) + expandVertically(),
                    exit = slideOutVertically(targetOffsetY = { h: Int -> -h }) + shrinkVertically(),
                ) {
                    CachedBanner(state.cacheUpdatedAt)
                }
                Box(Modifier.fillMaxSize().weight(1f)) {
                    NavHost(
                        navController = navController,
                        startDestination = Tab.DIARY.route,
                        modifier = Modifier.fillMaxSize(),
                    ) {
                    composable(Tab.DIARY.route) {
                        DiaryScreen(
                            state = state,
                            viewModel = viewModel,
                            onOpenDrawer = { scope.launch { drawerState.open() } },
                        )
                    }
                    composable(Tab.GRADES.route) {
                        GradesScreen(
                            state = state,
                            viewModel = viewModel,
                            onOpenDrawer = { scope.launch { drawerState.open() } },
                            onSubject = { key -> navController.navigate("subject/${Uri.encode(key)}") },
                        )
                    }
                    composable(Tab.BELLS.route) {
                        BellsScreen(
                            state = state,
                            viewModel = viewModel,
                            onOpenDrawer = { scope.launch { drawerState.open() } },
                        )
                    }
                    composable("electives") {
                        ElectivesScreen(
                            state = state,
                            viewModel = viewModel,
                            onBack = { navController.popBackStack() },
                        )
                    }
                    composable("subject/{key}") { entry ->
                        val key = entry.arguments?.getString("key")?.let { Uri.decode(it) }.orEmpty()
                        SubjectDetailScreen(
                            subjectKey = key,
                            state = state,
                            viewModel = viewModel,
                            onBack = { navController.popBackStack() },
                        )
                    }
                        composable("settings") {
                            SettingsScreen(
                                state = state,
                                settings = settings,
                                viewModel = viewModel,
                                onBack = { navController.popBackStack() },
                            )
                        }
                    }
                    ConnectivityBanner(
                        state = banner,
                        modifier = Modifier.align(androidx.compose.ui.Alignment.BottomCenter),
                    )
                }
            }
        }
    }
}

/** Kept for previews/tests that need an inert host. */
@Composable
fun NavigationSurface(content: @Composable () -> Unit) = Box(Modifier.fillMaxSize()) { content() }
