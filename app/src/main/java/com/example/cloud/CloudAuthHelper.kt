package com.example.cloud

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import java.security.MessageDigest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write"),
}

tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

fun handleFirestoreError(exception: Throwable, operationType: OperationType, path: String?): String {
    val causes = generateSequence(exception) { it.cause }
    val rootError = causes.firstOrNull { it is FirebaseFirestoreException }
        ?: causes.firstOrNull { it !is CancellationException }
        ?: exception

    val currentUser = runCatching { Firebase.auth.currentUser }.getOrNull()
    val providerInfoList = currentUser?.providerData?.map { provider ->
        JSONObject().apply {
            put("providerId", provider.providerId)
            put("email", provider.email)
        }
    } ?: emptyList()

    val authInfoJson = JSONObject().apply {
        put("userId", currentUser?.uid)
        put("email", currentUser?.email)
        put("emailVerified", currentUser?.isEmailVerified)
        put("tenantId", currentUser?.tenantId)
        put("providerInfo", JSONArray(providerInfoList))
    }

    val errorInfoJson = JSONObject().apply {
        put("error", rootError.message ?: rootError.toString())
        put("operationType", operationType.value)
        put("path", path)
        put("authInfo", authInfoJson)
    }

    val jsonString = errorInfoJson.toString()
    Log.e("FirestoreError", "Firestore Error: $jsonString")
    return jsonString
}

object CloudAuthHelper {
    private const val TAG = "Auth"

    fun firebaseReadinessError(context: Context): String? {
        val appCtx = context.applicationContext
        if (FirebaseApp.getApps(appCtx).isNotEmpty()) return null
        val hasAppId = appCtx.resources.getIdentifier("google_app_id", "string", appCtx.packageName) != 0
        if (!hasAppId) {
            return "APK compilé sans app/google-services.json (ressource Firebase absente). Ajoutez app/google-services.json sur GitHub ou le secret GOOGLE_SERVICES_JSON."
        }
        return try {
            val options = FirebaseOptions.fromResource(appCtx)
                ?: return "Configuration Firebase illisible dans cet APK."
            if (FirebaseApp.initializeApp(appCtx, options) != null) null
            else "Impossible d'initialiser Firebase dans cet APK."
        } catch (e: Exception) {
            Log.e(TAG, "Firebase initialization failed", e)
            "Erreur Firebase : ${e.localizedMessage ?: "initialisation impossible"}"
        }
    }

    fun isFirebaseReady(context: Context): Boolean = firebaseReadinessError(context) == null

    fun getInstalledApkSha1(context: Context): String? {
        return runCatching {
            val pm = context.packageManager
            val pkg = context.packageName
            val sigBytes = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val info = pm.getPackageInfo(pkg, PackageManager.GET_SIGNING_CERTIFICATES)
                val signingInfo = info.signingInfo ?: return null
                if (signingInfo.hasMultipleSigners()) {
                    signingInfo.apkContentsSigners.firstOrNull()?.toByteArray()
                } else {
                    signingInfo.signingCertificateHistory.firstOrNull()?.toByteArray()
                }
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(pkg, PackageManager.GET_SIGNATURES).signatures?.firstOrNull()?.toByteArray()
            } ?: return null
            MessageDigest.getInstance("SHA-1").digest(sigBytes).joinToString(":") { "%02X".format(it) }
        }.getOrNull()
    }

    private fun resolveWebClientId(context: Context): String? {
        return try {
            val resId = context.resources.getIdentifier(
                "default_web_client_id",
                "string",
                context.packageName
            )
            if (resId != 0) context.getString(resId).takeIf { it.isNotBlank() } else null
        } catch (_: Exception) {
            null
        }
    }

    private fun isLikelyConfigOrAuthErrorInCancellation(message: String): Boolean {
        val m = message.lowercase()
        val errorHints = listOf(
            "28444", "28436", "developer", "reauth", "authorized", "caller",
            "signature", "mismatch", "oauth", "not set up", "not allowed",
            "[10]", "10:", "[16]", "16:", "client", "configuration"
        )
        return errorHints.any { m.contains(it) }
    }

    private fun formatSha1Hint(context: Context): String {
        val sha1 = getInstalledApkSha1(context) ?: return ""
        return "\nSHA-1 de cet APK : $sha1"
    }

    fun attemptAutoSignIn(
        context: Context,
        scope: CoroutineScope,
        onAuthSuccess: (FirebaseUser) -> Unit,
        onUnauthenticated: () -> Unit = {}
    ) {
        if (!isFirebaseReady(context)) {
            onUnauthenticated()
            return
        }
        runCatching { Firebase.auth.currentUser }.getOrNull()?.let {
            onAuthSuccess(it)
            return
        }
        val activity = context.findActivity() ?: run {
            onUnauthenticated()
            return
        }
        val clientId = resolveWebClientId(context) ?: run {
            onUnauthenticated()
            return
        }
        val credentialManager = CredentialManager.create(context)
        val googleIdOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(true)
            .setServerClientId(clientId)
            .setAutoSelectEnabled(false)
            .build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()

        scope.launch {
            try {
                val cred = credentialManager.getCredential(activity, request).credential
                if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                    val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                    val result = Firebase.auth.signInWithCredential(
                        GoogleAuthProvider.getCredential(token, null)
                    ).await()
                    val user = result.user
                    if (user != null) onAuthSuccess(user) else onUnauthenticated()
                } else {
                    onUnauthenticated()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                onUnauthenticated()
            }
        }
    }

    fun onGoogleSignInClicked(
        context: Context,
        scope: CoroutineScope,
        onAuthSuccess: (FirebaseUser) -> Unit,
        onAuthError: (String) -> Unit,
        onAuthCancelled: (String?) -> Unit = {},
        useAlternativeOption: Boolean = false
    ) {
        val activity = context.findActivity() ?: run {
            onAuthError("Impossible de lancer la connexion Google sans contexte d'activité.")
            return
        }
        firebaseReadinessError(context)?.let { error ->
            onAuthError(error)
            return
        }
        val clientId = resolveWebClientId(context) ?: run {
            onAuthError("Configuration Google Sign-In manquante (ajoutez app/google-services.json à la compilation).")
            return
        }
        val credentialManager = CredentialManager.create(context)
        val option = if (useAlternativeOption) {
            GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(false)
                .setServerClientId(clientId)
                .setAutoSelectEnabled(false)
                .build()
        } else {
            GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
        }
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(option)
            .build()

        scope.launch {
            try {
                val cred = credentialManager.getCredential(activity, request).credential
                if (cred !is CustomCredential || cred.type != TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                    onAuthError("Type d'identifiant Google inattendu (${cred.type}).")
                    return@launch
                }
                val token = try {
                    GoogleIdTokenCredential.createFrom(cred.data).idToken
                } catch (e: GoogleIdTokenParsingException) {
                    Log.e(TAG, "Failed parsing Google ID token", e)
                    onAuthError("Jeton Google illisible : ${e.localizedMessage ?: "format invalide"}.")
                    return@launch
                }
                try {
                    val result = Firebase.auth.signInWithCredential(
                        GoogleAuthProvider.getCredential(token, null)
                    ).await()
                    val user = result.user
                    if (user != null) {
                        onAuthSuccess(user)
                    } else {
                        onAuthError("Compte Google introuvable après validation Firebase.")
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: FirebaseNetworkException) {
                    Log.e(TAG, "Firebase network error during sign-in", e)
                    onAuthError("Erreur réseau lors de la connexion Google. Vérifiez votre connexion Internet.")
                } catch (e: FirebaseAuthException) {
                    Log.e(TAG, "Firebase auth error: ${e.errorCode}", e)
                    val detail = when (e.errorCode) {
                        "ERROR_OPERATION_NOT_ALLOWED" ->
                            "La connexion Google n'est pas activée dans Firebase Authentication."
                        "ERROR_INVALID_CREDENTIAL" ->
                            "Identifiant Google refusé par Firebase (vérifiez la configuration OAuth / SHA-1)."
                        "ERROR_USER_DISABLED" ->
                            "Ce compte Google est désactivé sur Firebase."
                        else -> e.localizedMessage ?: e.errorCode
                    }
                    onAuthError("$detail (${e.errorCode})${formatSha1Hint(context)}")
                }
            } catch (e: GetCredentialCancellationException) {
                val rawMsg = e.message.orEmpty()
                Log.w(TAG, "Google Sign-In flow cancelled or dismissed: $rawMsg", e)
                if (isLikelyConfigOrAuthErrorInCancellation(rawMsg)) {
                    onAuthError(
                        "Google a refusé la connexion après sélection du compte ($rawMsg). " +
                            "Vérifiez que l'empreinte SHA-1 de cet APK est bien enregistrée dans Firebase." +
                            formatSha1Hint(context)
                    )
                } else {
                    onAuthCancelled(
                        "Connexion interrompue après sélection du compte. Si cela se répète, essayez la méthode alternative." +
                            formatSha1Hint(context)
                    )
                }
            } catch (e: NoCredentialException) {
                Log.w(TAG, "No Google credential available: ${e.message}", e)
                onAuthError(
                    "Aucun compte Google disponible ou signature APK non reconnue par Google Play." +
                        formatSha1Hint(context)
                )
            } catch (e: GetCredentialException) {
                Log.e(TAG, "Credential Manager error: ${e.type} - ${e.message}", e)
                val msg = e.message.orEmpty()
                val friendly = when {
                    msg.contains("28444") || msg.contains("10:") || msg.contains("DEVELOPER_ERROR", ignoreCase = true) ->
                        "Signature APK ou configuration OAuth non reconnue par Google ($msg)."
                    msg.contains("16:") || msg.contains("reauth", ignoreCase = true) ->
                        "Échec de réauthentification du compte Google sur l'appareil ($msg)."
                    else -> "Erreur Google (${e.type}) : ${msg.ifBlank { "connexion impossible." }}"
                }
                onAuthError(friendly + formatSha1Hint(context))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Google Sign-In failed", e)
                val msg = e.localizedMessage.orEmpty()
                val friendly = when {
                    msg.contains("10:") || msg.contains("DEVELOPER_ERROR", ignoreCase = true) ->
                        "Signature APK non reconnue par Google (SHA-1 différent)."
                    else -> msg.ifBlank { "Échec de connexion au compte Google (${e.javaClass.simpleName})." }
                }
                onAuthError(friendly + formatSha1Hint(context))
            }
        }
    }

    fun signOut(
        context: Context,
        scope: CoroutineScope,
        onSignOutComplete: () -> Unit = {}
    ) {
        val credentialManager = CredentialManager.create(context)
        scope.launch {
            withContext(NonCancellable) {
                try {
                    credentialManager.clearCredentialState(ClearCredentialStateRequest())
                } catch (e: Exception) {
                    Log.w(TAG, "Failed to clear credential state: ${e.message}")
                } finally {
                    runCatching { Firebase.auth.signOut() }
                    onSignOutComplete()
                }
            }
        }
    }
}
