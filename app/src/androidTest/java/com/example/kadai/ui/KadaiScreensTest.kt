package com.example.kadai.ui

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.kadai.domain.model.MediaType
import com.example.kadai.ui.components.KadaiBottomNav
import com.example.kadai.ui.components.KadaiErrorState
import com.example.kadai.ui.screens.login.LoginScreen
import com.example.kadai.ui.screens.login.LoginUiState
import com.example.kadai.ui.screens.proof.GroupProofItem
import com.example.kadai.ui.screens.proof.GroupProofsScreen
import com.example.kadai.ui.screens.proof.GroupProofsUiState
import com.example.kadai.ui.theme.KadaiTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Pruebas de composables (T-17): estados de las pantallas, navegación de la barra
 * inferior y la regla de que nadie puede votar su propia prueba.
 */
@RunWith(AndroidJUnit4::class)
class KadaiScreensTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun login_showsErrorAndForwardsActions() {
        var loginClicks = 0
        var googleClicks = 0
        var registerClicks = 0
        compose.setContent {
            KadaiTheme {
                LoginScreen(
                    state = LoginUiState(email = "ana@kadai.app", error = "El correo o la contraseña no son correctos."),
                    onEmailChange = {},
                    onPasswordChange = {},
                    onLoginClick = { loginClicks++ },
                    onGoogleClick = { googleClicks++ },
                    onRegisterClick = { registerClicks++ },
                    onForgotClick = {}
                )
            }
        }

        compose.onNodeWithText("El correo o la contraseña no son correctos.").assertIsDisplayed()
        compose.onNodeWithText("Iniciar sesión").performClick()
        compose.onNodeWithText("Continuar con Google").performScrollTo().assertIsDisplayed().performClick()
        compose.onNodeWithText("Regístrate", substring = true).performScrollTo().assertIsDisplayed().performClick()

        assertEquals(1, loginClicks)
        assertEquals(1, googleClicks)
        assertEquals(1, registerClicks)
    }

    @Test
    fun groupProofs_ownProofHasNoVoteControls() {
        val voted = mutableListOf<Pair<String, Boolean>>()
        compose.setContent {
            KadaiTheme {
                GroupProofsScreen(
                    state = GroupProofsUiState(
                        isLoading = false,
                        groupName = "Pandilla",
                        challengeTitle = "Vista desde lo alto",
                        isOpen = true,
                        items = listOf(proofItem("mine", own = true), proofItem("other", own = false))
                    ),
                    onBack = {},
                    onFilterChange = {},
                    onOpenProof = {},
                    onVote = { item, positive -> voted += item.proofId to positive },
                    onToggleReaction = { _, _ -> },
                    onRetry = {}
                )
            }
        }

        compose.onNodeWithText("No puedes votar tu propia prueba").assertIsDisplayed()
        // Solo la prueba ajena ofrece el control deslizante de votación.
        val voteControls = compose.onAllNodesWithContentDescription("Votar la prueba", substring = true)
        voteControls.assertCountEquals(1)
        val actions = voteControls[0].fetchSemanticsNode().config[SemanticsActions.CustomActions]
        compose.runOnUiThread {
            assertTrue(actions.first { it.label == "Votar válida" }.action())
        }
        compose.waitForIdle()

        assertEquals(listOf("other" to true), voted)
    }

    @Test
    fun groupProofs_showsEmptyState() {
        compose.setContent {
            KadaiTheme {
                GroupProofsScreen(
                    state = GroupProofsUiState(isLoading = false, groupName = "Pandilla", isOpen = true),
                    onBack = {},
                    onFilterChange = {},
                    onOpenProof = {},
                    onVote = { _, _ -> },
                    onToggleReaction = { _, _ -> },
                    onRetry = {}
                )
            }
        }

        compose.onNodeWithText("Nadie ha entregado aún").assertIsDisplayed()
    }

    @Test
    fun errorState_retries() {
        var retried = false
        compose.setContent {
            KadaiTheme { KadaiErrorState(message = "Sin conexión.", onRetry = { retried = true }) }
        }

        compose.onNodeWithText("Sin conexión.").assertIsDisplayed()
        compose.onNodeWithText("Reintentar").performClick()

        assertTrue(retried)
    }

    @Test
    fun bottomNav_showsBadgeAndNavigates() {
        val routes = mutableListOf<String>()
        compose.setContent {
            KadaiTheme {
                KadaiBottomNav(currentRoute = "home", notifCount = 3, onRouteChange = { routes += it })
            }
        }

        compose.onNodeWithText("3").assertIsDisplayed()
        compose.onNodeWithText("Grupos").performClick()
        compose.onNodeWithText("Perfil").performClick()

        assertEquals(listOf("groups", "profile"), routes)
    }

    private fun proofItem(id: String, own: Boolean) = GroupProofItem(
        proofId = id,
        authorName = if (own) "Ana" else "Luis",
        authorInitial = if (own) "A" else "L",
        mediaType = MediaType.PHOTO,
        storagePath = "",
        submittedAtText = "hace 5 min",
        positiveVotes = 0,
        negativeVotes = 0,
        userVote = null,
        isOwn = own,
        isPending = true,
        isValid = false,
        reactions = emptyMap(),
        myReactions = emptySet()
    )
}
