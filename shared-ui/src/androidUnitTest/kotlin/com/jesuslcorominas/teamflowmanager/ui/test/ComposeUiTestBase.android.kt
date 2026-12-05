package com.jesuslcorominas.teamflowmanager.ui.test

import android.content.ContentProvider
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Before
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
actual abstract class ComposeUiTestBase actual constructor() {
    /**
     * Compose resources read the Android context from a ContentProvider that the app starts on launch
     * but a library unit test never does. The class is internal, so it is loaded by name.
     */
    @Before
    fun startComposeResourcesContextProvider() {
        @Suppress("UNCHECKED_CAST")
        val provider = Class.forName(COMPOSE_RESOURCES_CONTEXT_PROVIDER) as Class<ContentProvider>
        Robolectric.setupContentProvider(provider)
    }

    /**
     * Robolectric starts out of touch mode, where Android hands the focus back to the ComposeView as
     * soon as Compose clears it. Users tap the screen, so the tests run in touch mode as a device would.
     */
    @Before
    fun enterTouchMode() {
        InstrumentationRegistry.getInstrumentation().setInTouchMode(true)
    }

    private companion object {
        const val COMPOSE_RESOURCES_CONTEXT_PROVIDER = "org.jetbrains.compose.resources.AndroidContextProvider"
    }
}
