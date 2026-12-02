package com.cfiles.app

import android.util.Patterns
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await

data class AuthState(
    val user: FirebaseUser? = FirebaseAuth.getInstance().currentUser,
    val loading: Boolean = false,
    val error: String? = null,
    val info: String? = null,
)

/**
 * Firebase does the heavy security work server-side (password hashing, session tokens,
 * OTP/reset-link expiry, one-time reset links, brute-force throttling).
 * This ViewModel adds: validation, email verification, a client-side lockout, clear errors.
 */
class AuthViewModel : ViewModel() {
    private val auth = FirebaseAuth.getInstance()
    private val _state = MutableStateFlow(AuthState())
    val state: StateFlow<AuthState> = _state.asStateFlow()

    private var failedAttempts = 0
    private var lockedUntil = 0L

    private fun validEmail(e: String) = Patterns.EMAIL_ADDRESS.matcher(e.trim()).matches()

    private fun validate(email: String, password: String, signUp: Boolean): String? {
        if (!validEmail(email)) return "Enter a valid email address"
        if (password.length < 8) return "Password must be at least 8 characters"
        if (signUp && (password.none { it.isDigit() } || password.none { it.isLetter() }))
            return "Use letters and numbers in your password"
        return null
    }

    private fun run(block: suspend () -> String?) {
        _state.value = _state.value.copy(loading = true, error = null, info = null)
        viewModelScope.launch {
            try {
                val info = block()
                _state.value = AuthState(user = auth.currentUser, info = info)
            } catch (t: Throwable) {
                _state.value = _state.value.copy(loading = false, error = friendly(t))
            }
        }
    }

    fun signIn(email: String, password: String) {
        val now = System.currentTimeMillis()
        if (now < lockedUntil) {
            _state.value = _state.value.copy(error = "Too many attempts. Try again in ${(lockedUntil - now) / 1000}s")
            return
        }
        validate(email, password, false)?.let { _state.value = _state.value.copy(error = it); return }
        run {
            try {
                auth.signInWithEmailAndPassword(email.trim(), password).await()
                failedAttempts = 0
                val u = auth.currentUser
                if (u != null && !u.isEmailVerified) {
                    u.sendEmailVerification().await()
                    auth.signOut()
                    "Please verify your email first. We sent you a new verification link."
                } else null
            } catch (e: Exception) {
                failedAttempts++
                if (failedAttempts >= 5) {
                    lockedUntil = System.currentTimeMillis() + 60_000
                    failedAttempts = 0
                }
                throw e
            }
        }
    }

    fun signUp(email: String, password: String) {
        validate(email, password, true)?.let { _state.value = _state.value.copy(error = it); return }
        run {
            auth.createUserWithEmailAndPassword(email.trim(), password).await()
            auth.currentUser?.sendEmailVerification()?.await()
            auth.signOut()
            "Account created. Check your inbox and verify your email, then log in."
        }
    }

    fun resetPassword(email: String) {
        if (!validEmail(email)) { _state.value = _state.value.copy(error = "Enter a valid email address"); return }
        run {
            runCatching { auth.sendPasswordResetEmail(email.trim()).await() }
            // Same message whether or not the email exists, so accounts can't be probed.
            "If that email has an account, a reset link is on its way."
        }
    }

    fun signOut() {
        auth.signOut()
        _state.value = AuthState(user = null)
    }

    fun deleteAccount(password: String) {
        val u = auth.currentUser ?: return
        val email = u.email ?: return
        run {
            u.reauthenticate(EmailAuthProvider.getCredential(email, password)).await()
            u.delete().await()
            "Account deleted."
        }
    }

    fun clearMessages() { _state.value = _state.value.copy(error = null, info = null) }

    private fun friendly(e: Throwable): String {
        val m = e.message.orEmpty()
        return when {
            "network" in m.lowercase() -> "No internet connection"
            "already in use" in m -> "An account with this email already exists"
            "too many" in m.lowercase() -> "Too many attempts. Try again later"
            // Same text for wrong password and unknown email: don't reveal which.
            "password" in m.lowercase() || "no user" in m.lowercase() || "credential" in m.lowercase() ->
                "Email or password is incorrect"
            else -> "Something went wrong. Please try again"
        }
    }
}
