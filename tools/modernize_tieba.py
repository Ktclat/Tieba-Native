#!/usr/bin/env python3
"""Apply deterministic Tieba Native changes to an imported TiebaLite checkout."""
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent

def patch(path: str, before: str, after: str, expected: int = 1) -> None:
    target = ROOT / path
    src = target.read_text(encoding="utf-8")
    count = src.count(before)
    if count != expected:
        raise RuntimeError(f"{path}: expected {expected} matches, found {count}: {before[:90]!r}")
    target.write_text(src.replace(before, after), encoding="utf-8")

MAIN = "app/src/main/java/com/huanchengfly/tieba/post/ui/page/main/MainPage.kt"
BASE_VM = "app/src/main/java/com/huanchengfly/tieba/post/arch/BaseViewModel.kt"
FORUM_VM = "app/src/main/java/com/huanchengfly/tieba/post/ui/page/forum/ForumViewModel.kt"
FRS = "app/src/main/java/com/huanchengfly/tieba/post/repository/FrsPageRepository.kt"
PB = "app/src/main/java/com/huanchengfly/tieba/post/repository/PbPageRepository.kt"

# The floating bar reserves layout space and observes nested scroll without consuming it.
patch(MAIN, "import androidx.compose.foundation.layout.Column\n",
      "import androidx.compose.foundation.layout.Box\nimport androidx.compose.foundation.layout.Column\n"
      "import androidx.compose.foundation.layout.height\n"
      "import androidx.compose.foundation.layout.navigationBarsPadding\n"
      "import androidx.compose.foundation.layout.padding\n"
      "import androidx.compose.foundation.layout.fillMaxWidth\n")
patch(MAIN, "import androidx.compose.runtime.getValue\n",
      "import androidx.compose.runtime.getValue\nimport androidx.compose.runtime.mutableFloatStateOf\n")
patch(MAIN, "import androidx.compose.ui.Alignment\n",
      "import androidx.compose.ui.Alignment\n"
      "import androidx.compose.ui.draw.clipToBounds\n"
      "import androidx.compose.ui.geometry.Offset\n"
      "import androidx.compose.ui.graphics.graphicsLayer\n"
      "import androidx.compose.ui.input.nestedscroll.NestedScrollConnection\n"
      "import androidx.compose.ui.input.nestedscroll.NestedScrollSource\n"
      "import androidx.compose.ui.input.nestedscroll.nestedScroll\n"
      "import androidx.compose.ui.platform.LocalDensity\n"
      "import androidx.compose.ui.unit.dp\n")

marker = '    val onReselected: (Int) -> Unit = {\n'
observer = '''    // Observes child scroll, consuming none of its distance.
    // The Scaffold bottom bar owns layout height, never overlays page content.
    val navHideFraction = remember { mutableFloatStateOf(0f) }
    val navScrollRangePx = with(LocalDensity.current) { 132.dp.toPx() }
    val navScrollObserver = remember(navigationType, navScrollRangePx) {
        object : NestedScrollConnection {
            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                if (navigationType == MainNavigationType.BOTTOM_NAVIGATION &&
                    (source == NestedScrollSource.Drag || source == NestedScrollSource.Fling)
                ) {
                    navHideFraction.floatValue = updateNavigationHideFraction(
                        current = navHideFraction.floatValue,
                        consumedDyPx = consumed.y,
                        distancePx = navScrollRangePx,
                    )
                }
                return Offset.Zero
            }
        }
    }
    LaunchedEffect(pagerState.currentPage) {
        navHideFraction.floatValue = 0f
    }

'''
patch(MAIN, marker, observer + marker)
patch(MAIN, '                modifier = Modifier.fillMaxSize(),\n                bottomBar = {\n',
      '                modifier = Modifier.fillMaxSize().nestedScroll(navScrollObserver),\n                bottomBar = {\n')
patch(MAIN, '''                    AnimatedVisibility(visible = navigationType == MainNavigationType.BOTTOM_NAVIGATION) {
                        BottomNavigation(
                            currentPosition = pagerState.currentPage,
                            onChangePosition = {
                                coroutineScope.launch { pagerState.scrollToPage(it) }
                            },
                            onReselected = onReselected,
                            navigationItems = navigationItems,
                            themeColors = themeColors,
                        )
                    }
''', '''                    if (navigationType == MainNavigationType.BOTTOM_NAVIGATION) {
                        val visibleFraction = 1f - navHideFraction.floatValue
                        // Reserve bottom space above the Android gesture inset.
                        // As the capsule collapses, content gets the space back.
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .navigationBarsPadding()
                                .height(82.dp * visibleFraction)
                                .clipToBounds()
                        ) {
                            FloatingBottomNavigation(
                                currentPosition = pagerState.currentPage,
                                onChangePosition = {
                                    coroutineScope.launch { pagerState.scrollToPage(it) }
                                },
                                onReselected = onReselected,
                                navigationItems = navigationItems,
                                themeColors = themeColors,
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .padding(horizontal = 18.dp, vertical = 6.dp)
                                    .graphicsLayer { alpha = visibleFraction },
                            )
                        }
                    }
''')

# Avoid permanently displaying loading UI after a successful forum request.
patch(FORUM_VM, '''            is Success -> oldState.copy(
                isLoading = true,
                isError = false,
''', '''            is Success -> oldState.copy(
                isLoading = false,
                isError = false,
''')

# Replace the global last-response slot with a 16-key, thread-safe LRU.
patch(FRS, '''    var lastHash: String = ""
    var lastResponse: FrsPageResponse? = null
''', '''    private const val MAX_CACHED_PAGES = 16
    private val cacheLock = Any()
    private val cachedPages = object : LinkedHashMap<String, FrsPageResponse>(
        MAX_CACHED_PAGES, 0.75f, true
    ) {
        override fun removeEldestEntry(
            eldest: MutableMap.MutableEntry<String, FrsPageResponse>?
        ): Boolean = size > MAX_CACHED_PAGES
    }
''')
patch(FRS, '''        if (!forceNew && lastResponse != null && lastHash == hash) {
            return flowOf(lastResponse!!)
        }
        lastHash = hash
''', '''        if (!forceNew) {
            val cached = synchronized(cacheLock) { cachedPages[hash] }
            if (cached != null) return flowOf(cached)
        }
''')
patch(FRS, '''            .onEach { lastResponse = it }
''', '''            .onEach { result ->
                synchronized(cacheLock) { cachedPages[hash] = result }
            }
''')

# Use a single lookup map and a known API exception for missing authors.
patch(PB, '''                val userList = response.data_.user_list
                val postList = response.data_.post_list.map {
''', '''                val userList = response.data_.user_list
                val userById = userList.associateBy { it.id }
                val postList = response.data_.post_list.map {
''')
patch(PB, 'userList.first { user -> user.id == it.author_id }',
      'userById[it.author_id] ?: throw TiebaUnknownException', expected=2)
patch(PB, 'userList.first { user -> user.id == subPost.author_id }',
      'userById[subPost.author_id] ?: throw TiebaUnknownException', expected=2)

# Intent / response / event details can contain private account information.
patch(BASE_VM, 'import android.util.Log\n', '')
patch(BASE_VM, '            Log.i("ViewModel", "partialChange $it")\n', '')
patch(BASE_VM, '                Log.i("ViewModel", "event $event")\n', '')
patch(BASE_VM, '        Log.i("ViewModel", "send $intent")\n', '')

# Raise minimum OS to Android 8.0 and make a conservative, compatible build upgrade.
GRADLE = "app/build.gradle.kts"
patch(GRADLE, '    buildToolsVersion = "34.0.0"\n    compileSdk = 34\n',
      '    compileSdk = 35\n')
patch(GRADLE, '        minSdk = 21\n', '        minSdk = 26\n')
patch(GRADLE, '        targetSdk = 34\n', '        targetSdk = 35\n')
patch(GRADLE, '        targetCompatibility = JavaVersion.VERSION_11\n',
      '        targetCompatibility = JavaVersion.VERSION_17\n')
patch(GRADLE, '        sourceCompatibility = JavaVersion.VERSION_11\n',
      '        sourceCompatibility = JavaVersion.VERSION_17\n')
patch(GRADLE, '        jvmTarget = "11"\n', '        jvmTarget = "17"\n')
patch("gradle/sweet-dependency/sweet-dependency-config.yaml",
      '  com.android.application:\n    version: 8.2.2\n',
      '  com.android.application:\n    version: 8.6.1\n')
patch("gradle/wrapper/gradle-wrapper.properties",
      "gradle-8.2-all.zip", "gradle-8.7-all.zip")

print("Applied Tieba Native modernization patches.")
