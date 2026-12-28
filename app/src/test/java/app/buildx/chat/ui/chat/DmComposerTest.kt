package app.buildx.chat.ui.chat

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import app.buildx.chat.data.model.AppAppearance
import app.buildx.chat.data.model.DmMessage
import app.buildx.chat.ui.theme.BuildXTheme
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ar-rIQ-w411dp-h820dp-xxhdpi")
class DmComposerTest {
    @get:Rule val compose = createComposeRule()

    private lateinit var view: android.view.View

    private fun capture(name: String) {
        val dest = System.getenv("DM_CAPTURE_DIR") ?: return
        // Robolectric has no hardware frame commit callback for WindowCapture.
        val region = compose.onNodeWithTag("scene").fetchSemanticsNode().boundsInRoot
        val bottomBand = minOf(region.height.toInt(), (region.width * .39f).toInt())
        val field = compose.onNodeWithTag("dm_field").fetchSemanticsNode().boundsInRoot
        check(field.top >= region.bottom - bottomBand && field.bottom <= region.bottom) { "Field outside captured area: $field, $region" }
        val bitmap = compose.runOnIdle {
            Bitmap.createBitmap(region.width.toInt(), bottomBand, Bitmap.Config.ARGB_8888).also {
                val canvas = android.graphics.Canvas(it)
                canvas.translate(-region.left, bottomBand - region.bottom)
                view.draw(canvas)
            }
        }
        File(dest).mkdirs()
        File(dest, name + ".png").outputStream().use {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    @Test fun typingReplySwitchJumpCancelAndSend() {
        val text = mutableStateOf("")
        val reply = mutableStateOf<DmMessage?>(null)
        val first = DmMessage(id = "a", conversationId = "c", senderId = "u", senderDisplayName = "علي",
            content = "نلتقي اليوم بالخمسة؟", createdAt = "2026-11-12T18:30:00Z")
        var jumped = ""
        var sent = ""
        var recording = false
        compose.setContent {
            view = LocalView.current
            BuildXTheme(appearance = AppAppearance.DARK) {
                Box(Modifier.fillMaxWidth().height(370.dp).testTag("scene")) {
                    Box(Modifier.fillMaxSize().background(Color(0xff101c28)))
                    Box(Modifier.align(Alignment.BottomStart).width(92.dp).height(42.dp)
                        .background(Color(0xff274c76)))
                    ChatComposer("", { text.value = it }, emptyList(), {},
                        reply.value, { reply.value = null }, null, {}, {},
                        onSendClick = { sent = text.value; text.value = ""; reply.value = null },
                        onVoiceDictationClick = { recording = true },
                        chatColors = BuildXTheme.colors.toChatColors(), reduceMotion = false,
                        modifier = Modifier.align(Alignment.BottomCenter),
                        currentText = { text.value }, onReplyPreviewClick = { jumped = it })
                }
            }
        }
        compose.onNodeWithTag("dm_voice").assertIsDisplayed()
        capture("idle")
        compose.onNodeWithTag("dm_field").performTextInput("أكيد")
        compose.onNodeWithTag("dm_send").assertIsDisplayed()
        compose.runOnIdle { reply.value = first }
        compose.onNodeWithTag("dm_panel").assertIsDisplayed()
        capture("reply")
        compose.runOnIdle { reply.value = first.copy(id = "b", content = "الساعة ستة؟") }
        compose.waitForIdle()
        capture("switch")
        compose.onNodeWithTag("dm_quote").performClick()
        compose.runOnIdle { assertEquals("b", jumped) }
        compose.onNodeWithTag("dm_close").performClick()
        compose.onNodeWithTag("dm_panel").assertDoesNotExist()
        compose.runOnIdle { assertEquals("أكيد", text.value) }
        capture("typing")
        compose.runOnIdle { reply.value = first }
        compose.onNodeWithTag("dm_send").performClick()
        compose.onNodeWithTag("dm_voice").assertIsDisplayed()
        compose.onNodeWithTag("dm_panel").assertDoesNotExist()
        compose.runOnIdle {
            assertEquals("أكيد", sent)
            assertEquals(false, recording)
        }
        compose.onNodeWithTag("dm_field").performTextInput("   ")
        compose.onNodeWithTag("dm_voice").assertIsDisplayed()
        compose.onNodeWithTag("dm_field").performTextReplacement("one\ntwo\nثلاثة")
        compose.onNodeWithTag("dm_send").assertIsDisplayed()
        capture("multiline")
        compose.onNodeWithTag("dm_field").performTextClearance()
        compose.onNodeWithContentDescription("Emoji").performClick()
        compose.onNodeWithTag("dm_emoji_tray").assertIsDisplayed()
        compose.onNodeWithTag("dm_field").performTextInput("👍")
        compose.onNodeWithTag("dm_send").performClick()
        compose.runOnIdle { assertEquals("👍", sent) }
        compose.onNodeWithTag("dm_emoji_tray").assertIsDisplayed()
        compose.onNodeWithContentDescription("Keyboard").performClick()
        compose.onNodeWithTag("dm_emoji_tray").assertDoesNotExist()
        compose.onNodeWithTag("dm_voice").performClick()
        compose.runOnIdle { assertEquals(true, recording) }
    }
}
