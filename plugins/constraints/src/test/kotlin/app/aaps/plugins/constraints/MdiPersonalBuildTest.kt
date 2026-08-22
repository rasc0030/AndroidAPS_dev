package app.aaps.plugins.constraints

import app.aaps.core.objects.constraints.ConstraintObject
import app.aaps.plugins.constraints.di.ConstraintsPluginsListModule
import app.aaps.plugins.constraints.di.ObjectivesModule
import app.aaps.plugins.constraints.objectives.ObjectivesPlugin
import app.aaps.plugins.constraints.objectives.objectives.Objective
import app.aaps.shared.tests.TestBaseWithProfile
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import org.mockito.kotlin.mock

/**
 * Guards the "personal MDI build" customisation: this fork ships without objectives, so nothing in
 * the app may be gated behind them.
 *
 * These tests exist to fail loudly when an upstream merge silently restores the gating — the three
 * edits live in DI modules and a wizard definition, none of which break the build when reverted.
 * If one of these fails after a merge, re-apply the corresponding edit rather than relaxing the test.
 */
class MdiPersonalBuildTest : TestBaseWithProfile() {

    /** Edit 1 — [ObjectivesModule] must hand out an empty list regardless of what is bound. */
    @Test
    fun objectivesListIsEmpty() {
        val allObjectives = mapOf(0 to mock<Objective>(), 1 to mock<Objective>())

        val provided = ObjectivesModule.Provide().providesObjectives(allObjectives)

        assertThat(provided).isEmpty()
    }

    /**
     * Edit 1 (effect) — with an empty list every constraint guard in [ObjectivesPlugin] must fall
     * through its `if (objectives.isEmpty()) return value` early return and leave the value untouched.
     */
    @Test
    fun emptyObjectivesUnlockEveryConstraint() = runTest {
        val plugin = ObjectivesPlugin(aapsLogger, rh, preferences, config, emptyList())

        assertThat(plugin.isLoopInvocationAllowed(ConstraintObject(true, aapsLogger)).value()).isTrue()
        assertThat(plugin.isClosedLoopAllowed(ConstraintObject(true, aapsLogger)).value()).isTrue()
        assertThat(plugin.isAutosensModeEnabled(ConstraintObject(true, aapsLogger)).value()).isTrue()
        assertThat(plugin.isSMBModeEnabled(ConstraintObject(true, aapsLogger)).value()).isTrue()
        assertThat(plugin.isAutomationEnabled(ConstraintObject(true, aapsLogger)).value()).isTrue()
        assertThat(plugin.isConcentrationEnabled(ConstraintObject(true, aapsLogger)).value()).isTrue()
        // LGS is the inverse: it must NOT be forced on
        assertThat(plugin.isLgsForced(ConstraintObject(false, aapsLogger)).value()).isFalse()
    }

    /**
     * Edit 3 — [ObjectivesPlugin] must not be registered into the plugin map. Unregistering is what
     * actually disables it: `PluginBase.isEnabled()` returns true unconditionally for CONSTRAINTS
     * plugins, so ConstraintsCheckerImpl's `if (!p.isEnabled()) continue` would never skip it.
     */
    @Test
    fun objectivesPluginIsNotRegistered() {
        val boundPlugins = ConstraintsPluginsListModule::class.java.declaredMethods.map { it.name }

        assertThat(boundPlugins).doesNotContain("bindObjectivesPlugin")
    }
}
