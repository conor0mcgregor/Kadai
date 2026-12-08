package com.example.kadai.ui.screens.login

import android.content.Context
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.example.kadai.R
import com.example.kadai.domain.model.AuthError
import com.example.kadai.domain.model.AuthException
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential

/**
 * Obtiene el token de identidad de Google con Credential Manager.
 *
 * Vive en la capa de UI porque necesita el contexto de la Activity para mostrar el
 * selector de cuentas; el token se entrega después al [com.example.kadai.domain.repository.AuthRepository].
 * El identificador del cliente web lo genera el plugin google-services a partir de
 * `google-services.json`.
 */
suspend fun requestGoogleIdToken(activityContext: Context): String {
    val option = GetSignInWithGoogleOption
        .Builder(activityContext.getString(R.string.default_web_client_id))
        .build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(option)
        .build()
    val credential = try {
        CredentialManager.create(activityContext).getCredential(activityContext, request).credential
    } catch (cancelled: GetCredentialCancellationException) {
        throw AuthException(AuthError.CANCELLED, cancelled)
    } catch (noAccount: NoCredentialException) {
        throw AuthException(AuthError.USER_NOT_FOUND, noAccount)
    } catch (error: GetCredentialException) {
        throw AuthException(AuthError.UNKNOWN, error)
    }
    if (credential is CustomCredential &&
        credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
    ) {
        return GoogleIdTokenCredential.createFrom(credential.data).idToken
    }
    throw AuthException(AuthError.UNKNOWN)
}
