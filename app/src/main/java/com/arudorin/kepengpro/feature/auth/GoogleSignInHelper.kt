package com.arudorin.kepengpro.feature.auth

import android.app.Activity
import android.content.Intent
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInClient
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import android.content.Context
import kotlinx.coroutines.tasks.await

/**
 * OAuth client id for Google Sign-In.
 *
 * This is the **web** client (type 3) from google-services.json. Google
 * Sign-In for Android needs it to mint an ID token even though the Android
 * client (type 1) is what ties the package and signing certificate together.
 * It is not a secret — it is shipped inside every build that uses it.
 */
object GoogleAuthConfig {
    const val WEB_CLIENT_ID =
        "503500672544-6ojhfiecvocgqnlcu7vh3uq9766sl75f.apps.googleusercontent.com"
}

object GoogleSignInHelper {

    fun signInIntent(activity: Activity, webClientId: String): Intent? {
        return try {
            val options = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
                .requestIdToken(webClientId)
                .requestEmail()
                .build()
            GoogleSignIn.getClient(activity, options).signInIntent
        } catch (t: Throwable) {
            null
        }
    }

    fun extractIdToken(data: Intent): String? = try {
        GoogleSignIn.getSignedInAccountFromIntent(data)
            .getResult(ApiException::class.java)
            ?.idToken
    } catch (t: Throwable) {
        null
    }

    suspend fun signInWithFirebase(idToken: String): String? {
        val credential = GoogleAuthProvider.getCredential(idToken, null)
        val result = FirebaseAuth.getInstance().signInWithCredential(credential).await()
        return result.user?.uid
    }

    fun signOut(context: Context) {
        val options = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN).build()
        GoogleSignIn.getClient(context, options).signOut()
        FirebaseAuth.getInstance().signOut()
    }

    fun client(context: Context, webClientId: String): GoogleSignInClient =
        GoogleSignIn.getClient(
            context,
            GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
                .requestIdToken(webClientId)
                .requestEmail()
                .build()
        )
}
