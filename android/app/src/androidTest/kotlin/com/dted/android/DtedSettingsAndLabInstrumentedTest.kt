package com.dted.android

import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.action.ViewActions.scrollTo
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Nivelul 2 QA — Teste Android instrumentate (Espresso) pe dispozitiv real:
 * Verifică ecranele SettingsActivity și KeyboardLabActivity, comenzile, preseturile,
 * persistența preferințelor în DtedPrefs și restaurarea lor.
 */
@RunWith(AndroidJUnit4::class)
class DtedSettingsAndLabInstrumentedTest {

    @Test
    fun settingsPresetsAndFeedbackPersistInDtedPrefs() {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        ActivityScenario.launch(SettingsActivity::class.java).use {
            // 1. Aplicăm profilul Simplă și verificăm persistența reală
            onView(withId(R.id.btnPresetSimple)).perform(scrollTo(), click())
            assertFalse("Simplă trebuie să ascundă rândul de cifre", DtedPrefs.isNumberRowEnabled(ctx))
            assertFalse("Simplă trebuie să ascundă bara de sugestii", DtedPrefs.isSuggestionsBarEnabled(ctx))
            assertFalse("Simplă trebuie să ascundă bara de instrumente", DtedPrefs.isToolbarEnabled(ctx))

            // 2. Aplicăm profilul O mână
            onView(withId(R.id.btnPresetOneHanded)).perform(scrollTo(), click())
            assertEquals(KeyboardState.ViewMode.ONE_HANDED_RIGHT, DtedPrefs.getViewMode(ctx))
            assertEquals(95, DtedPrefs.getScalePercent(ctx))

            // 3. Aplicăm profilul Compactă
            onView(withId(R.id.btnPresetCompact)).perform(scrollTo(), click())
            assertEquals(85, DtedPrefs.getScalePercent(ctx))

            // 4. Testăm ciclarea feedback-ului haptic și vizual
            val beforeHaptic = DtedPrefs.getHapticLevel(ctx)
            onView(withId(R.id.btnCycleHaptic)).perform(scrollTo(), click())
            assertTrue(DtedPrefs.getHapticLevel(ctx) != beforeHaptic)

            val beforeVisual = DtedPrefs.getVisualStyle(ctx)
            onView(withId(R.id.btnCycleVisualStyle)).perform(scrollTo(), click())
            assertTrue(DtedPrefs.getVisualStyle(ctx) != beforeVisual)

            // 5. Restaurăm profilul Completă (pentru testele ulterioare)
            onView(withId(R.id.btnPresetFull)).perform(scrollTo(), click())
            assertTrue(DtedPrefs.isNumberRowEnabled(ctx))
            assertTrue(DtedPrefs.isSuggestionsBarEnabled(ctx))
            assertTrue(DtedPrefs.isToolbarEnabled(ctx))
            assertEquals(100, DtedPrefs.getScalePercent(ctx))
            // Restaurăm haptic Discretă + efect Glow
            DtedPrefs.setHapticLevel(ctx, FeedbackManager.HapticLevel.LIGHT)
            DtedPrefs.setVisualStyle(ctx, FeedbackManager.VisualStyle.GLOW)
        }
    }

    @Test
    fun keyboardLabExposesAllTenFieldTypesAndClearAll() {
        ActivityScenario.launch(KeyboardLabActivity::class.java).use {
            onView(withId(R.id.labSimpleText)).perform(scrollTo()).check(matches(isDisplayed()))
            onView(withId(R.id.labMultilineText)).perform(scrollTo()).check(matches(isDisplayed()))
            onView(withId(R.id.labEmail)).perform(scrollTo()).check(matches(isDisplayed()))
            onView(withId(R.id.labUrl)).perform(scrollTo()).check(matches(isDisplayed()))
            onView(withId(R.id.labPhone)).perform(scrollTo()).check(matches(isDisplayed()))
            onView(withId(R.id.labNumber)).perform(scrollTo()).check(matches(isDisplayed()))
            onView(withId(R.id.labPassword)).perform(scrollTo()).check(matches(isDisplayed()))
            onView(withId(R.id.labSearch)).perform(scrollTo()).check(matches(isDisplayed()))
            onView(withId(R.id.labFormNext)).perform(scrollTo()).check(matches(isDisplayed()))
            onView(withId(R.id.labFormDone)).perform(scrollTo()).check(matches(isDisplayed()))
            onView(withId(R.id.labMessage)).perform(scrollTo()).check(matches(isDisplayed()))
            onView(withId(R.id.labClearAll)).perform(scrollTo(), click())
        }
    }
}
