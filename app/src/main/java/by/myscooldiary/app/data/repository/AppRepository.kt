package by.myscooldiary.app.data.repository

import android.content.Context
import by.myscooldiary.app.BuildConfig
import by.myscooldiary.app.R
import by.myscooldiary.app.data.AuthSession
import by.myscooldiary.app.data.SettingsStore
import by.myscooldiary.app.data.TokenStore
import by.myscooldiary.app.data.api.ESchoolApi
import by.myscooldiary.app.data.api.UnauthorizedException
import by.myscooldiary.app.data.api.dto.BellEntry
import by.myscooldiary.app.data.api.dto.BellsParser
import by.myscooldiary.app.data.api.dto.ChildDto
import by.myscooldiary.app.data.api.dto.asFlexibleString
import by.myscooldiary.app.data.api.dto.ClassesResponseDto
import by.myscooldiary.app.data.api.dto.DiaryDayDto
import by.myscooldiary.app.data.api.dto.FinalMarksDto
import by.myscooldiary.app.data.api.dto.MeDto
import by.myscooldiary.app.data.api.dto.SubjectDto
import by.myscooldiary.app.data.api.dto.TimeActivityDto
import by.myscooldiary.app.data.api.dto.WeekActivityDto
import by.myscooldiary.app.data.cache.CachedGradeSummary
import by.myscooldiary.app.data.cache.RoomCache
import by.myscooldiary.app.data.cache.toCache
import by.myscooldiary.app.domain.DatedMark
import by.myscooldiary.app.domain.MarkValue
import by.myscooldiary.app.domain.Period
import by.myscooldiary.app.domain.PeriodGrouping
import by.myscooldiary.app.domain.PeriodRange
import by.myscooldiary.app.domain.SubjectSummary
import by.myscooldiary.app.domain.quarterPeriods
import by.myscooldiary.app.util.DateParser
import by.myscooldiary.app.util.NetworkMonitor
import by.myscooldiary.app.util.hhmm
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate
import java.time.ZoneId

sealed interface Phase {
    data object LoggedOut : Phase
    data object Loading : Phase
    data object Ready : Phase
    data class Failed(val message: String) : Phase
}

data class AppState(
    val phase: Phase = Phase.LoggedOut,
    val schoolId: String? = null,
    val studentId: String? = null,
    val classUuid: String? = null,
    val className: String? = null,
    val classNumber: Int? = null,
    val studentName: String? = null,
    val accountName: String? = null,
    val children: List<ChildDto> = emptyList(),
    val activeChild: ChildDto? = null,
    val weeks: List<WeekActivityDto> = emptyList(),
    val currentWeekUuid: String? = null,
    /** The real current week, independent of the week the user is viewing. */
    val actualWeekUuid: String? = null,
    val weekDays: List<DiaryDayDto> = emptyList(),
    val isLoadingWeek: Boolean = false,
    val isLoadingGrades: Boolean = false,
    val bells: List<BellEntry> = emptyList(),
    val isLoadingBells: Boolean = false,
    val isRefreshing: Boolean = false,
    val subjects: List<SubjectDto> = emptyList(),
    val summary: List<SubjectSummary> = emptyList(),
    val summarySubjectIds: List<String> = emptyList(),
    val subjectMarks: Map<String, List<DatedMark>> = emptyMap(),
    val cacheUpdatedAt: Long? = null,
    val isShowingCachedData: Boolean = false,
)

/**
 * Single owner of authentication, loading, offline fallback and grade
 * aggregation. Screens only observe [state].
 */
class AppRepository(
    private val context: Context,
    private val tokenStore: TokenStore,
    private val settings: SettingsStore,
    private val cache: RoomCache,
    private val apiFactory: () -> ESchoolApi,
    private val networkMonitor: NetworkMonitor,
    private val nowMillis: () -> Long = System::currentTimeMillis,
) {
    private val _state = MutableStateFlow(AppState())
    val state: StateFlow<AppState> = _state.asStateFlow()
    val networkOnline: StateFlow<Boolean> get() = networkMonitor.online

    private var api: ESchoolApi? = null
    private var timeActivities: List<TimeActivityDto> = emptyList()
    private var childClassLevels: Map<String, Int> = emptyMap()
    private var isRefreshing = false
    private var gradesRunning = false
    private var gradesGeneration = 0L
    private var weekLoadToken = 0L
    private var lastNetworkRefreshAt = 0L
    /** Incremented whenever [fetch] falls back to cached data. */
    private var cacheFallbackCount = 0
    /** Cancels background preloading when the user picks another pupil. */
    private var preloadGeneration = 0L
    /** Serializes startup bootstrap with an explicit login. */
    private val authMutex = Mutex()

    companion object {
        /** Silent refreshes (on resume / worker) are throttled; manual ones are not. */
        private const val REFRESH_THROTTLE_MS = 30_000L
    }

    // ------------------------------------------------------------------ session

    suspend fun bootstrap() = authMutex.withLock { bootstrapLocked() }

    private suspend fun bootstrapLocked() {
        update { copy(phase = Phase.Loading) }
        resetData()

        val stored = tokenStore.load()
        if (stored == null) {
            update { copy(phase = Phase.LoggedOut) }
            return
        }

        val client = apiFactory().also { api = it }
        // Offline: never invalidate an expired token — the cached diary must
        // remain open until a real 401 arrives from the server.
        if (networkMonitor.isOnline()) {
            try {
                client.refreshIfNeeded()
            } catch (e: UnauthorizedException) {
                invalidateSession()
                return
            } catch (e: Exception) {
                // Transient refresh failures must not block startup.
            }
        }

        // Profile and quarter calendar are independent: fetch them together.
        var me: MeDto? = null
        var activities: List<TimeActivityDto>? = null
        coroutineScope {
            val meDeferred = async { fetch("me") { client.me() } }
            val activitiesDeferred = async {
                if (timeActivities.isEmpty()) fetch("time-activities") { client.timeActivities() } else null
            }
            me = meDeferred.await()
            activities = activitiesDeferred.await()
        }
        if (activities != null) timeActivities = activities
        if (me == null) {
            if (isLoggedOut()) return
            update { copy(phase = Phase.Failed(context.getString(R.string.no_data_desc))) }
            return
        }
        apply(me)

        if (_state.value.schoolId == null || _state.value.studentId == null) {
            update { copy(phase = Phase.Failed(context.getString(R.string.student_unknown))) }
            return
        }

        loadStudentScopedData(keepWeekDaysOnFailure = true)
        if (isLoggedOut()) return
        update { copy(phase = Phase.Ready) }
        scheduleGradesLoad()
    }

    suspend fun login(session: AuthSession) = authMutex.withLock {
        tokenStore.save(session)
        cache.clear()
        resetData()
        bootstrapLocked()
    }

    suspend fun logout() = authMutex.withLock {
        tokenStore.clear()
        cache.clear()
        settings.clearActiveChild()
        runCatching {
            android.webkit.CookieManager.getInstance().removeAllCookies(null)
            android.webkit.WebStorage.getInstance().deleteAllData()
        }
        resetData()
        update { copy(phase = Phase.LoggedOut) }
    }

    /** Entry point for WorkManager: warms the cache without disturbing the UI. */
    suspend fun syncInBackground() {
        if (tokenStore.load() == null) return
        if (_state.value.phase is Phase.Ready) refresh(force = true) else bootstrap()
        if (!networkMonitor.isOnline()) return
        if (_state.value.phase is Phase.Ready) cacheAllChildren()
    }

    /** Show the cached-data banner as soon as the connection drops. */
    suspend fun onConnectionLost() {
        if (_state.value.phase !is Phase.Ready) return
        val updatedAt = cache.latestUpdatedAt() ?: _state.value.cacheUpdatedAt
        update { copy(isShowingCachedData = true, cacheUpdatedAt = updatedAt) }
    }

    /** Hide it as soon as the connection is back; fresh data will follow. */
    fun onConnectionRestored() {
        update { copy(isShowingCachedData = false, cacheUpdatedAt = null) }
    }

    /** Returns true when network work actually happened (used to skip grade reload). */
    suspend fun refresh(force: Boolean = false): Boolean {
        val current = _state.value
        if (current.phase !is Phase.Ready || isRefreshing) return false
        if (!force && nowMillis() - lastNetworkRefreshAt < REFRESH_THROTTLE_MS) return false
        lastNetworkRefreshAt = nowMillis()
        isRefreshing = true
        update { copy(isRefreshing = true) }
        try {
            val client = api ?: return false
            if (networkMonitor.isOnline()) {
                try {
                    client.refreshIfNeeded()
                } catch (e: UnauthorizedException) {
                    invalidateSession()
                    return false
                } catch (e: Exception) {
                    // Ignore transient errors, keep using the current token.
                }
            }
            if (isLoggedOut()) return false
            loadStudentScopedData(keepWeekDaysOnFailure = true)
            if (isLoggedOut()) return false
            scheduleGradesLoad()
            return true
        } finally {
            isRefreshing = false
            update { copy(isRefreshing = false) }
        }
    }

    // ------------------------------------------------------------------- diary

    suspend fun loadWeek(weekUuid: String) {
        val current = _state.value
        if (weekUuid == current.currentWeekUuid && current.weekDays.isNotEmpty()) return
        val token = beginWeekLoad()
        update { copy(currentWeekUuid = weekUuid, weekDays = emptyList()) }
        try {
            if (_state.value.classUuid == null) {
                val week = _state.value.weeks.firstOrNull { it.id == weekUuid }
                loadClass(week, cacheKey("classes-$weekUuid", includeClass = false))
            }
            val days = fetchDays(weekUuid)
            val state = _state.value
            if (token == weekLoadToken && weekUuid == state.currentWeekUuid && !isLoggedOut()) {
                update { copy(weekDays = days.orEmpty()) }
            }
        } finally {
            finishWeekLoad(token)
        }
    }

    private suspend fun loadClass(week: WeekActivityDto?, key: String) {
        val client = api ?: return
        val school = _state.value.schoolId ?: return
        val student = _state.value.studentId ?: return
        val range = classRequestRange(week)
        val response = fetch(key) { client.classes(school, student, range.first, range.second) }
        val today = DateParser.apiDate(nowMillis())
        val resolved = response?.resolveClassEntry(today)
        if (resolved != null && resolved.uuid.isNotEmpty()) {
            val number = resolved.number
                ?: resolved.name?.let { Regex("\\d{1,2}").find(it)?.value?.toIntOrNull() }
            val letter = resolved.name
                ?.let { Regex("[A-Za-zА-Яа-яЁё]").find(it)?.value?.uppercase() }
            val label = buildString {
                if (number != null) append(number)
                if (!letter.isNullOrEmpty()) {
                    if (isNotEmpty()) append(' ')
                    append('"').append(letter).append('"')
                }
            }.takeIf { it.isNotEmpty() }
            update {
                copy(
                    classUuid = resolved.uuid,
                    className = label ?: resolved.name,
                    classNumber = number,
                )
            }
        }
    }

    private suspend fun loadStudentScopedData(keepWeekDaysOnFailure: Boolean) {
        val client = api ?: return
        val school = _state.value.schoolId ?: return
        val student = _state.value.studentId ?: return

        // Weeks and the quarter calendar do not depend on each other.
        var activities: List<TimeActivityDto>? = null
        val weeks = coroutineScope {
            // Weeks do not depend on the class, and the class UUID is not
            // known yet at this point — must be stable across child switches.
            val weeksDeferred = async {
                fetch(cacheKey("weeks", includeClass = false)) { client.weekActivities() }
            }
            val activitiesDeferred = async {
                if (timeActivities.isEmpty()) fetch("time-activities") { client.timeActivities() } else null
            }
            val loadedWeeks = weeksDeferred.await()
            activities = activitiesDeferred.await()
            loadedWeeks
        }
        if (activities != null) timeActivities = activities
        if (weeks != null) update { copy(weeks = weeks) }
        if (isLoggedOut()) return

        val picked = pickCurrentWeek(_state.value.weeks)
        val actual = picked?.id?.takeIf { it.isNotEmpty() }
        update { copy(currentWeekUuid = actual, actualWeekUuid = actual) }

        val token = beginWeekLoad()
        try {
            // Always resolve the class here: its `level` is needed to select
            // the right bell schedule, even when a class UUID is already known.
            val today = DateParser.apiDate(nowMillis())
            val key = cacheKey("classes-${_state.value.currentWeekUuid ?: today}", includeClass = false)
            loadClass(picked, key)
            val weekUuid = _state.value.currentWeekUuid
            if (weekUuid != null) {
                val days = fetchDays(weekUuid)
                if (token == weekLoadToken && weekUuid == _state.value.currentWeekUuid) {
                    if (days != null) update { copy(weekDays = days) }
                    else if (!keepWeekDaysOnFailure) update { copy(weekDays = emptyList()) }
                }
            }
        } finally {
            finishWeekLoad(token)
        }
    }

    private suspend fun fetchDays(weekUuid: String): List<DiaryDayDto>? {
        val client = api ?: return null
        val state = _state.value
        val school = state.schoolId ?: return null
        val clazz = state.classUuid ?: return null
        val student = state.studentId ?: return null
        return fetch(cacheKey("week-$weekUuid")) { client.lessons(school, clazz, student, weekUuid) }
    }

    private fun beginWeekLoad(): Long {
        weekLoadToken += 1
        update { copy(isLoadingWeek = true) }
        return weekLoadToken
    }

    private fun finishWeekLoad(token: Long) {
        if (weekLoadToken == token) update { copy(isLoadingWeek = false) }
    }

    suspend fun selectChild(child: ChildDto) {
        val profileId = child.id
        if (profileId.isNullOrEmpty() || _state.value.activeChild?.id == profileId) return
        preloadGeneration += 1
        val previousSchoolId = _state.value.schoolId

        update {
            copy(
                activeChild = child,
                studentId = profileId,
                schoolId = child.schoolId.asFlexibleString() ?: previousSchoolId,
                classUuid = child.classUuid.asFlexibleString(),
                className = null,
                classNumber = null,
                studentName = child.displayName.takeIf { it.isNotBlank() },
                weekDays = emptyList(),
                summary = emptyList(),
                summarySubjectIds = emptyList(),
                subjectMarks = emptyMap(),
                currentWeekUuid = null,
                actualWeekUuid = null,
                weeks = emptyList(),
                subjects = emptyList(),
                cacheUpdatedAt = null,
                isShowingCachedData = false,
            )
        }
        settings.setActiveChild(profileId)
        loadStudentScopedData(keepWeekDaysOnFailure = false)
        if (isLoggedOut()) return
        update { copy(phase = Phase.Ready) }
        scheduleGradesLoad()
    }

    // ------------------------------------------------------------------ grades

    private fun scheduleGradesLoad() {
        // Loading is triggered by the ViewModel / worker; this hook exists to
        // kept as a hook without starting a second coroutine scope.
    }

    suspend fun loadGrades() {
        if (gradesRunning) return
        val client = api ?: return
        val school = _state.value.schoolId ?: return
        val student = _state.value.studentId ?: return

        // Offline the three cached diary weeks cannot produce a correct
        // quarter average. Reuse the summary computed during the last online
        // load instead.
        if (!networkMonitor.isOnline()) {
            val saved = cached<CachedGradeSummary>(cacheKey("grade-summary"))
            if (saved != null && saved.subjects.isNotEmpty()) {
                cached<List<SubjectDto>>(cacheKey("subjects"))?.let {
                    update { copy(subjects = it) }
                }
                update {
                    copy(
                        summary = saved.summaries(),
                        summarySubjectIds = saved.keys(),
                        isLoadingGrades = false,
                    )
                }
                return
            }
        }

        gradesRunning = true
        val fallbacksBefore = cacheFallbackCount
        val generation = ++gradesGeneration
        try {
            if (timeActivities.isEmpty()) {
                val activities = fetch("time-activities") { client.timeActivities() }
                if (activities != null) timeActivities = activities
            }
            if (isLoggedOut()) return

            val clazz = _state.value.classUuid ?: return
            val range = resolveCurrentQuarter()
            val currentWeekUuid = _state.value.currentWeekUuid

            // The current-quarter average needs every mark in that quarter,
            // not just the three weeks kept for the diary. Load all elapsed
            // weeks that overlap the quarter, then trim the cache back down.
            val sortedWeeks = _state.value.weeks.sortedBy {
                DateParser.parse(it.startTs.asFlexibleString()) ?: Long.MAX_VALUE
            }
            val today = nowMillis()
            var weeksToLoad = sortedWeeks.filter { week ->
                val start = DateParser.parse(week.startTs.asFlexibleString()) ?: return@filter false
                val end = DateParser.parse(week.endTs.asFlexibleString()) ?: start
                start <= today && (range == null || end >= range.start)
            }
            if (weeksToLoad.isEmpty() && currentWeekUuid != null) {
                weeksToLoad = listOfNotNull(_state.value.weeks.firstOrNull { it.id == currentWeekUuid })
            }

            // Subjects, finals and lessons for every week are independent.
            val loadedSubjects: List<SubjectDto>?
            val loadedFinals: FinalMarksDto?
            val loadedDays: List<List<DiaryDayDto>?>
            coroutineScope {
                val subjectsDeferred = async {
                    fetch<List<SubjectDto>>(cacheKey("subjects")) { client.subjects(school, clazz, student) }
                }
                val finalsDeferred = async {
                    fetch<FinalMarksDto>(cacheKey("finals")) { client.finalMarks(school, clazz, student) }
                }
                val daysDeferred = weeksToLoad.map { week ->
                    async<List<DiaryDayDto>?> {
                        if (week.id.isEmpty()) null
                        else if (week.id == currentWeekUuid && _state.value.weekDays.isNotEmpty()) {
                            _state.value.weekDays
                        } else {
                            fetchDays(week.id)
                        }
                    }
                }
                loadedSubjects = subjectsDeferred.await()
                loadedFinals = finalsDeferred.await()
                loadedDays = daysDeferred.awaitAll()
            }
            loadedSubjects?.let { update { copy(subjects = it) } }
            if (isLoggedOut()) return

            val marks = mutableMapOf<String, MutableList<DatedMark>>()
            var includedCurrentWeek = false
            for ((index, week) in weeksToLoad.withIndex()) {
                val days = loadedDays.getOrNull(index) ?: continue
                if (isLoggedOut()) return
                if (week.id == currentWeekUuid) includedCurrentWeek = true
                val fallback = DateParser.parse(week.startTs.asFlexibleString()) ?: nowMillis()
                collect(marks, days, fallback)
            }
            if (!includedCurrentWeek && _state.value.weekDays.isNotEmpty()) {
                collect(marks, _state.value.weekDays, nowMillis())
            }
            if (generation != gradesGeneration) return
            rebuildSummary(marks, loadedFinals, range)
            // Persist only a complete online calculation. A partial fetch that
            // fell back to cached weeks would poison the offline summary.
            if (networkMonitor.isOnline() && fallbacksBefore == cacheFallbackCount) {
                val summary = _state.value.summarySubjectIds.zip(_state.value.summary)
                runCatching {
                    cache.save(cacheKey("grade-summary"), summary.toCache(), nowMillis())
                }
            }
            // Keep only the previous/current/next week cached for the diary.
            val currentIndex = weeksToLoad.indexOfFirst { it.id == currentWeekUuid }
            val keepFrom = if (currentIndex >= 0) maxOf(0, currentIndex - 1)
            else maxOf(0, weeksToLoad.lastIndex - 1)
            val keepTo = minOf(weeksToLoad.lastIndex, keepFrom + 2)
            trimWeekCache(weeksToLoad.subList(keepFrom, keepTo + 1))
        } finally {
            gradesRunning = false
        }
    }

    /**
     * Warm the cache for every pupil, not just the selected one. The active
     * state is restored afterwards, so the UI keeps showing the chosen child.
     */
    suspend fun cacheAllChildren() {
        val snapshot = _state.value
        if (snapshot.phase !is Phase.Ready || snapshot.children.size <= 1) return
        val generation = ++preloadGeneration
        for (child in snapshot.children) {
            if (preloadGeneration != generation || isLoggedOut()) return
            if (child.id == snapshot.studentId) continue
            update {
                copy(
                    schoolId = child.schoolId.asFlexibleString() ?: snapshot.schoolId,
                    studentId = child.id,
                    classUuid = child.classUuid.asFlexibleString(),
                    className = null,
                    classNumber = null,
                    activeChild = child,
                    weeks = emptyList(),
                    weekDays = emptyList(),
                    currentWeekUuid = null,
                    actualWeekUuid = null,
                    subjects = emptyList(),
                    summary = emptyList(),
                    summarySubjectIds = emptyList(),
                    cacheUpdatedAt = null,
                    isShowingCachedData = false,
                )
            }
            loadStudentScopedData(keepWeekDaysOnFailure = true)
            if (preloadGeneration != generation || isLoggedOut()) return
            loadGrades()
        }
        if (preloadGeneration != generation || isLoggedOut()) return
        update {
            copy(
                schoolId = snapshot.schoolId,
                studentId = snapshot.studentId,
                classUuid = snapshot.classUuid,
                className = snapshot.className,
                classNumber = snapshot.classNumber,
                activeChild = snapshot.activeChild,
                weeks = snapshot.weeks,
                weekDays = snapshot.weekDays,
                currentWeekUuid = snapshot.currentWeekUuid,
                actualWeekUuid = snapshot.actualWeekUuid,
                subjects = snapshot.subjects,
                summary = snapshot.summary,
                summarySubjectIds = snapshot.summarySubjectIds,
                cacheUpdatedAt = snapshot.cacheUpdatedAt,
                isShowingCachedData = snapshot.isShowingCachedData,
                isLoadingWeek = false,
                isLoadingGrades = false,
            )
        }
    }

    /** The API returns several schedules; keep the one covering our class. */
    private fun filterBellsForClass(all: List<BellEntry>): List<BellEntry> {
        val state = _state.value
        val classNumber = state.classNumber
            ?: state.className?.let { Regex("\\d{1,2}").find(it)?.value?.toIntOrNull() }

        // The real response tags every schedule with its `levels` (class
        // numbers). This is authoritative — never guess from lesson length.
        if (classNumber != null) {
            val byLevel = all.filter { classNumber in it.classNumbers }
            if (byLevel.isNotEmpty()) {
                // A class may appear in more than one schedule (different
                // shifts). Use the pupil's actual lesson times to choose.
                val firstHour = state.weekDays
                    .flatMap { it.slots }
                    .mapNotNull { hhmm(it.startTime.asFlexibleString())?.take(2)?.toIntOrNull() }
                    .minOrNull()
                val shift = firstHour?.let { if (it >= 12) 2 else 1 }
                return if (shift == null) byLevel
                else byLevel.filter { it.shift == shift }.ifEmpty { byLevel }
            }
            val byNumber = all.filter { it.classNumber == classNumber }
            if (byNumber.isNotEmpty()) return byNumber
        }

        // Without a known class number, showing a foreign schedule is worse
        // than showing nothing.
        return all.filter { it.classNumber == null && it.classNumbers.isEmpty() }
    }

    suspend fun loadBells() {
        val client = api ?: return
        val school = _state.value.schoolId ?: return
        if (_state.value.isLoadingBells) return
        update { copy(isLoadingBells = true) }
        try {
            val raw = fetch("bells-$school") { client.bells(school) }
            if (raw != null && !isLoggedOut()) {
                update { copy(bells = filterBellsForClass(BellsParser.parse(raw))) }
            }
        } finally {
            update { copy(isLoadingBells = false) }
        }
    }

    fun subjectTitle(key: String): String {
        val fromSubjects = _state.value.subjects
            .firstOrNull { it.key == key || it.id.asFlexibleString() == key || it.uuid.asFlexibleString() == key }
            ?.resolvedTitle
        if (!fromSubjects.isNullOrBlank()) return fromSubjects
        for (day in _state.value.weekDays) {
            for (slot in day.slots) {
                if (slot.subjectKey == key && slot.title.isNotBlank()) return slot.title
            }
        }
        return key
    }

    private fun collect(
        into: MutableMap<String, MutableList<DatedMark>>,
        days: List<DiaryDayDto>,
        fallbackDate: Long,
    ) {
        for (day in days) {
            val date = DateParser.parse(day.date.asFlexibleString()) ?: fallbackDate
            for (slot in day.slots) {
                val mark = slot.lessonMark ?: continue
                val subjectId = slot.subjectKey ?: continue
                val raw = mark.raw
                if (mark.kind == null && raw.isEmpty()) continue
                val kind = if (mark.kind != null) mark.markKind else MarkValue.inferKind(raw)
                into.getOrPut(subjectId) { mutableListOf() }
                    .add(DatedMark(date, MarkValue(raw, kind)))
            }
        }
    }

    private fun rebuildSummary(
        marksBySubject: Map<String, List<DatedMark>>,
        finals: FinalMarksDto?,
        range: PeriodRange?,
    ) {
        val consumed = mutableSetOf<String>()
        val summaries = mutableListOf<SubjectSummary>()
        val ids = mutableListOf<String>()

        fun append(key: String, finalsKeys: List<String>) {
            val allMarks = marksBySubject[key].orEmpty()
            val selected = if (range != null) PeriodGrouping.filter(allMarks, range)
            else allMarks.map { it.value }
            val average = by.myscooldiary.app.domain.GradeAnalytics.average(selected)
            val target = targetMark(average)
            var finalGrades = emptyMap<Period, Int>()
            for (finalsKey in finalsKeys) {
                val grades = PeriodGrouping.finalGrades(finalsKey, finals)
                if (grades.isNotEmpty()) {
                    finalGrades = grades
                    break
                }
            }
            summaries += PeriodGrouping.subjectSummary(
                current = allMarks,
                range = range,
                final = finalGrades,
                target = target,
            )
            ids += key
        }

        for (subject in _state.value.subjects) {
            val candidates = listOfNotNull(subject.id.asFlexibleString(), subject.uuid.asFlexibleString())
            val key = candidates.firstOrNull { marksBySubject.containsKey(it) } ?: candidates.firstOrNull()
            if (key == null || !consumed.add(key)) continue
            append(key, candidates)
        }
        for (key in marksBySubject.keys) {
            if (consumed.add(key)) append(key, listOf(key))
        }
        update { copy(summary = summaries, summarySubjectIds = ids) }
    }

    /** Smallest integer strictly above the average, capped at 10. */
    private fun targetMark(average: Double?): Int {
        if (average == null) return 10
        return minOf(10, maxOf(1, average.toLong().toInt() + 1))
    }

    private fun resolveCurrentQuarter(): PeriodRange? {
        val parsed = timeActivities.mapNotNull { activity ->
            val start = DateParser.parse(activity.startDate.asFlexibleString()) ?: return@mapNotNull null
            val end = DateParser.parse(activity.endDate.asFlexibleString()) ?: return@mapNotNull null
            Triple(activity, start, end)
        }.sortedBy { it.second }
        if (parsed.isEmpty()) return null

        val quarters = parsed.filter { it.first.isQuarter }
        val today = nowMillis()
        val index = quarters.indexOfFirst { it.second <= today && today <= it.third }
        if (index < 0) return null
        val period = quarterPeriods.getOrElse(index) { quarterPeriods.last() }
        return PeriodRange(period, quarters[index].second, quarters[index].third)
    }

    // -------------------------------------------------------------- profile/UI

    private suspend fun apply(me: MeDto) {
        val kind = me.effectivePersonKind?.uppercase()
        val roles = me.effectiveRoles.map { it.uppercase() }

        // The profile does not contain class levels, so ask the classes
        // endpoint for each child. The youngest class goes first and becomes
        // the default selection when nothing was saved explicitly.
        val levels = resolveChildClassLevels(me.effectiveChildren)
        val children = me.effectiveChildren.sortedWith(
            compareBy<ChildDto>({ levels[it.id] ?: Int.MAX_VALUE }, { it.displayName }),
        )
        childClassLevels = levels
        update { copy(children = children) }

        if (kind == "STUDENT" || "STUDENT" in roles) {
            update {
                copy(
                    schoolId = me.schoolId.asFlexibleString(),
                    studentId = me.effectiveProfileId,
                    activeChild = null,
                    classUuid = me.effectiveClassUuid,
                    className = null,
                    classNumber = null,
                    studentName = me.effectiveFullName,
                    accountName = me.effectiveFullName,
                )
            }
        } else {
            val resetDefault = settings.shouldResetDefaultChild(BuildConfig.VERSION_NAME)
            val savedId = settings.state.value.activeChildId?.takeUnless { resetDefault }
            val activeId = savedId?.takeIf { id -> children.any { it.id == id } }
                ?: children.firstOrNull()?.id
            val child = children.firstOrNull { it.id == activeId }
            update {
                copy(
                    activeChild = child,
                    schoolId = child?.schoolId.asFlexibleString() ?: me.schoolId.asFlexibleString(),
                    studentId = child?.id ?: me.effectiveProfileId,
                    classUuid = child?.classUuid.asFlexibleString() ?: me.effectiveClassUuid,
                    className = null,
                    classNumber = null,
                    studentName = child?.displayName?.takeIf { it.isNotBlank() } ?: me.effectiveFullName,
                    accountName = me.effectiveFullName,
                )
            }
            child?.id?.let { settings.setActiveChild(it) }
        }
    }

    private fun pickCurrentWeek(weeks: List<WeekActivityDto>): WeekActivityDto? {
        val parsed = weeks.mapNotNull { week ->
            val start = DateParser.parse(week.startTs.asFlexibleString()) ?: return@mapNotNull null
            val end = DateParser.parse(week.endTs.asFlexibleString()) ?: return@mapNotNull null
            Triple(week, start, end)
        }.sortedBy { it.second }
        if (parsed.isEmpty()) return weeks.firstOrNull()

        val today = nowMillis()
        return parsed.firstOrNull { it.second <= today && today <= it.third }?.first
            ?: parsed.firstOrNull { it.second > today }?.first
            ?: parsed.lastOrNull()?.first
    }

    private suspend fun resolveChildClassLevels(children: List<ChildDto>): Map<String, Int> {
        if (children.size <= 1) return emptyMap()
        val client = api ?: return emptyMap()
        val today = DateParser.apiDate(nowMillis())
        val range = classRequestRange(null)
        return children.associate { child ->
            val id = child.id.orEmpty()
            val school = child.schoolId.asFlexibleString() ?: _state.value.schoolId.orEmpty()
            val response = fetch("child-class-$school-$id") {
                client.classes(school, id, range.first, range.second)
            }
            val level = response?.resolveClassEntry(today)?.let { resolved ->
                resolved.number
                    ?: resolved.name?.let { Regex("\\d{1,2}").find(it)?.value?.toIntOrNull() }
            }
            id to (level ?: Int.MAX_VALUE)
        }
    }

    private fun classRequestRange(week: WeekActivityDto?): Pair<String, String> {
        val start = week?.startTs?.let { DateParser.parse(it.asFlexibleString()) }
        val end = week?.endTs?.let { DateParser.parse(it.asFlexibleString()) }
        if (start != null && end != null) {
            return DateParser.requestDate(start) to DateParser.requestDate(end)
        }
        val today = LocalDate.now(ZoneId.systemDefault())
        val monday = today.with(java.time.DayOfWeek.MONDAY)
        val sunday = monday.plusDays(6)
        val zone = ZoneId.systemDefault()
        return DateParser.requestDate(monday.atStartOfDay(zone).toInstant().toEpochMilli()) to
            DateParser.requestDate(sunday.atStartOfDay(zone).toInstant().toEpochMilli())
    }

    // -------------------------------------------------------------- cache/util

    private suspend inline fun <reified T> fetch(
        key: String,
        crossinline network: suspend () -> T,
    ): T? {
        // No point waiting for a timeout while the device is offline.
        if (!networkMonitor.isOnline()) {
            cacheFallbackCount += 1
            return cached(key)
        }
        return try {
            val value = network()
            cache.save(key, value, nowMillis())
            update { copy(cacheUpdatedAt = null, isShowingCachedData = false) }
            value
        } catch (e: UnauthorizedException) {
            invalidateSession()
            null
        } catch (e: Exception) {
            cacheFallbackCount += 1
            cached(key)
        }
    }

    private suspend inline fun <reified T> cached(key: String): T? {
        val entry = runCatching { cache.load<T>(key) }.getOrNull() ?: return null
        update { copy(cacheUpdatedAt = entry.updatedAt, isShowingCachedData = true) }
        return entry.value
    }

    private suspend fun trimWeekCache(weeks: List<WeekActivityDto>) {
        val state = _state.value
        if (state.classUuid == null) return
        val keys = weeks.map { cacheKey("week-${it.id}") }
        // Only this pupil's week entries may be trimmed.
        cache.trimWeeks(cacheKey("week-%"), keys)
    }

    private fun cacheKey(prefix: String, includeClass: Boolean = true): String = buildList {
        add(prefix)
        add(_state.value.schoolId ?: "-")
        add(_state.value.studentId ?: "-")
        if (includeClass) add(_state.value.classUuid ?: "-")
    }.joinToString("-")

    private suspend fun invalidateSession() {
        tokenStore.clear()
        cache.clear()
        resetData()
        update { copy(phase = Phase.LoggedOut) }
    }

    private fun isLoggedOut(): Boolean = _state.value.phase is Phase.LoggedOut

    private fun resetData() {
        update {
            copy(
                schoolId = null,
                studentId = null,
                classUuid = null,
                className = null,
                classNumber = null,
                studentName = null,
                accountName = null,
                children = emptyList(),
                activeChild = null,
                weeks = emptyList(),
                currentWeekUuid = null,
                actualWeekUuid = null,
                weekDays = emptyList(),
                isLoadingWeek = false,
                isLoadingGrades = false,
                bells = emptyList(),
                isLoadingBells = false,
                isRefreshing = false,
                subjects = emptyList(),
                summary = emptyList(),
                summarySubjectIds = emptyList(),
                subjectMarks = emptyMap(),
                cacheUpdatedAt = null,
                isShowingCachedData = false,
            )
        }
        timeActivities = emptyList()
        childClassLevels = emptyMap()
        preloadGeneration += 1
        api = null
        isRefreshing = false
        gradesRunning = false
        gradesGeneration += 1
        weekLoadToken += 1
    }

    private fun update(block: AppState.() -> AppState) = _state.update(block)
}
