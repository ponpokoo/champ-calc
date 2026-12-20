package com.pokechamp.calc.ui.settings

import com.pokechamp.calc.ui.testing.InMemoryUserPreferencesRepository
import com.pokechamp.calc.BuildConfig
import com.pokechamp.calc.data.local.VoiceSound
import com.pokechamp.calc.domain.model.BattleFormat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var fakePrefs: InMemoryUserPreferencesRepository

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        fakePrefs = InMemoryUserPreferencesRepository()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun versionInfoMatchesBuildConfig() {
        val version = AppLicenseCatalog.currentVersion()
        assertEquals(BuildConfig.VERSION_NAME, version.versionName)
        assertEquals(BuildConfig.VERSION_CODE, version.versionCode)
        assertEquals("${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})", version.displayText)
    }

    @Test
    fun appLicenseTextMatchesRepositoryLicenseFile() {
        val licenseFile = listOf(File("../LICENSE"), File("LICENSE")).firstOrNull { it.isFile }
            ?: error("Could not locate root LICENSE file")
        val normalizedFile = licenseFile.readText().replace("\r\n", "\n").trim()
        val normalizedCatalog = AppLicenseCatalog.APP_LICENSE_TEXT.replace("\r\n", "\n").trim()
        assertEquals(normalizedFile, normalizedCatalog)
    }

    @Test
    fun bundledLibrariesAndAssetsArePresent() {
        assertTrue(AppLicenseCatalog.bundledLibraries.isNotEmpty())
        assertTrue(AppLicenseCatalog.bundledAssets.isNotEmpty())
        (AppLicenseCatalog.bundledLibraries + AppLicenseCatalog.bundledAssets).forEach { item ->
            assertTrue(item.name.isNotBlank())
            assertTrue(item.licenseName.isNotBlank())
            assertTrue(item.copyrightOrSource.isNotBlank())
            assertTrue(item.descriptionJa.isNotBlank())
        }
    }

    @Test
    fun setDefaultDoublesPersistsPreferenceAndNotifiesCallback() = runTest(testDispatcher) {
        val notified = mutableListOf<BattleFormat>()
        val vm = SettingsViewModel(
            userPreferencesRepository = fakePrefs,
            onDefaultBattleFormatChanged = { notified += it }
        )

        val collector = backgroundScope.launch { vm.uiState.collect {} }
        advanceUntilIdle()
        assertFalse(vm.uiState.value.defaultDoubles)

        vm.setDefaultDoubles(true)
        advanceUntilIdle()

        assertTrue(vm.uiState.value.defaultDoubles)
        assertEquals("DOUBLES", fakePrefs.preferences.first().battleFormat)
        assertEquals(listOf(BattleFormat.DOUBLES), notified)

        vm.setDefaultDoubles(false)
        advanceUntilIdle()

        assertFalse(vm.uiState.value.defaultDoubles)
        assertEquals("SINGLES", fakePrefs.preferences.first().battleFormat)
        assertEquals(listOf(BattleFormat.DOUBLES, BattleFormat.SINGLES), notified)

        collector.cancel()
    }

    @Test
    fun voiceSwitchesDefaultOnAndPersistIndependently() = runTest(testDispatcher) {
        val vm = SettingsViewModel(fakePrefs)
        val collector = backgroundScope.launch { vm.uiState.collect {} }
        advanceUntilIdle()
        val all = VoiceSound.entries.toSet()
        assertEquals(all, vm.uiState.value.voiceSounds)
        for (sound in all) {
            vm.setVoiceSound(sound, false)
            advanceUntilIdle()
            assertEquals(all - sound, vm.uiState.value.voiceSounds)
            assertEquals(all - sound, fakePrefs.preferences.first().voiceSounds)
            vm.setVoiceSound(sound, true)
            advanceUntilIdle()
            assertEquals(all, vm.uiState.value.voiceSounds)
        }
        collector.cancel()
    }

    @Test
    fun setDynamicColorPersistsPreference() = runTest(testDispatcher) {
        val vm = SettingsViewModel(userPreferencesRepository = fakePrefs)

        val collector = backgroundScope.launch { vm.uiState.collect {} }
        advanceUntilIdle()
        assertTrue(vm.uiState.value.dynamicColor)

        vm.setDynamicColor(false)
        advanceUntilIdle()

        assertFalse(vm.uiState.value.dynamicColor)
        assertFalse(fakePrefs.preferences.first().dynamicColor)

        collector.cancel()
    }
}
