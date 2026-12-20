package com.example.kadai.ui

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.kadai.BuildConfig
import com.example.kadai.MainActivity
import org.junit.Assume.assumeFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DemoFlowTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    private fun waitFor(label: String) {
        compose.waitUntil(45_000) {
            compose.onAllNodesWithText(label).fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun loginReadNotificationsAndJoinGroup() {
        assumeFalse(BuildConfig.USE_FIREBASE)
        waitFor("Alex")
        compose.onNodeWithText("Alex").performScrollTo().performClick()
        waitFor("Avisos")
        compose.onNodeWithText("Avisos").performClick()
        waitFor("3 sin leer")
        compose.onAllNodesWithContentDescription("Marcar como leído")[0].performClick()
        waitFor("2 sin leer")
        compose.onNodeWithText("Marcar todo como leído").performClick()
        waitFor("Todo leído")
        compose.onAllNodesWithContentDescription("Marcar como leído").assertCountEquals(0)
        compose.onNodeWithText("Grupos").performClick()
        waitFor("Unirse")
        compose.onNodeWithText("Unirse").performScrollTo().performClick()
        waitFor("Buscar grupo")
        compose.onNode(hasSetTextAction()).performTextReplacement("Mu6cXe3pRf")
        compose.onNodeWithText("Buscar grupo").performClick()
        waitFor("Unirme a Músicos")
        compose.onNodeWithText("Unirme a Músicos").performScrollTo().performClick()
        waitFor("Ver pruebas del grupo")
        compose.onNode(hasText("Mu6cXe3pRf")).assertIsDisplayed()
        compose.onNodeWithText("Ver pruebas del grupo").performClick()
        waitFor("Sara L.")
        compose.onAllNodesWithText("Ver")[0].performScrollTo().performClick()
        waitFor("Encuentra tres colores · Músicos")
        compose.onNodeWithContentDescription("Imagen de la prueba").assertIsDisplayed()
        compose.onNodeWithContentDescription("Volver").performClick()
        waitFor("Sara L.")
        compose.onNodeWithText("Avisos").performClick()
        waitFor("Todo leído")

        compose.onNodeWithText("Perfil").performClick()
        waitFor("Alex García")
        compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("Ajustes de la cuenta"))
        compose.onNodeWithText("Ajustes de la cuenta").performClick()
        waitFor("Cerrar sesión")
        compose.onNodeWithText("Cerrar sesión").performScrollTo().performClick()
        waitFor("María")
        compose.onNodeWithText("María").performScrollTo().performClick()
        waitFor("Avisos")
        compose.onNodeWithText("Avisos").performClick()
        waitFor("1 sin leer")
    }
}
