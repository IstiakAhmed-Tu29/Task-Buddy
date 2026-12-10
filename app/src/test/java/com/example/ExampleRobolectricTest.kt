package com.example

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.ThemeMode
import com.example.data.sync.ConnectivityObserver
import com.example.i18n.AppLanguage
import com.example.i18n.LocalAppLanguage
import com.example.i18n.LocalAppLocale
import com.example.i18n.LocalAppResources
import com.example.ui.components.FittedSingleLineText
import com.example.ui.screens.OnboardingAuthScreen
import com.example.ui.theme.DailyTaskManagerTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

import androidx.compose.ui.test.performScrollTo

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xhdpi")
class ExampleRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `read string from context matches Task Buddy`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("Task Buddy", appName)
    }

    @Test
    fun `fitted single line text renders in tight container and button intrinsics`() {
        composeTestRule.setContent {
            DailyTaskManagerTheme(themeMode = ThemeMode.DARK) {
                Box(modifier = Modifier.width(120.dp)) {
                    Button(onClick = {}) {
                        FittedSingleLineText(
                            text = "Sign up with Google",
                            minFontSize = 9.sp
                        )
                    }
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Sign up with Google").assertIsDisplayed()
    }

    @Test
    fun `connectivity observer constructs without main thread blocking crash`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val observer = ConnectivityObserver(context)
        assertEquals(false, observer.isOnline.value)
    }

    @Test
    fun `onboarding auth screen renders Task Buddy header pager and google buttons above fold`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        composeTestRule.setContent {
            CompositionLocalProvider(
                LocalAppLanguage provides AppLanguage.ENGLISH,
                LocalAppLocale provides AppLanguage.ENGLISH.locale,
                LocalAppResources provides context.resources
            ) {
                DailyTaskManagerTheme(themeMode = ThemeMode.DARK) {
                    OnboardingAuthScreen(onAuthSuccess = {})
                }
            }
        }
        composeTestRule.onNodeWithTag("auth_app_name").assertIsDisplayed()
        composeTestRule.onNodeWithTag("auth_app_tagline").assertIsDisplayed()
        composeTestRule.onNodeWithTag("auth_feature_pager").assertIsDisplayed()
        composeTestRule.onNodeWithTag("google_signup_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("google_login_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("auth_language_toggle").assertIsDisplayed()
    }
}
