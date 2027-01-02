package com.paperpig.maimaidata.ui.maimaidxprober

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import com.paperpig.maimaidata.R
import com.paperpig.maimaidata.shared.account.DivingFishAccountMessage
import com.paperpig.maimaidata.shared.account.DivingFishLoginCoordinator
import com.paperpig.maimaidata.shared.account.DivingFishLoginSavedState
import com.paperpig.maimaidata.shared.account.DivingFishLoginScreen
import com.paperpig.maimaidata.utils.enableAppEdgeToEdge

class LoginActivity : AppCompatActivity() {

    private lateinit var coordinator: DivingFishLoginCoordinator
    private var isNavigatingToProber by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableAppEdgeToEdge(
            lightNavigationBar = true,
            lightStatusBar = false
        )

        val savedState = savedInstanceState?.let { bundle ->
            if (bundle.containsKey(KEY_USERNAME)) {
                DivingFishLoginSavedState(
                    username = bundle.getString(KEY_USERNAME, ""),
                    password = bundle.getString(KEY_PASSWORD, ""),
                    isPasswordVisible = bundle.getBoolean(KEY_PASSWORD_VISIBLE, false),
                    isAccountSheetVisible = bundle.getBoolean(KEY_SHEET_VISIBLE, false),
                    pendingDeleteUsername = bundle.getString(KEY_PENDING_DELETE_USERNAME)
                )
            } else {
                null
            }
        }

        coordinator = DivingFishLoginCoordinator(
            store = AndroidDivingFishAccountStore(),
            authClient = AndroidDivingFishAuthClient(),
            initialSavedState = savedState
        )

        setContent {
            val state by coordinator.uiState.collectAsState()
            val displayState = if (isNavigatingToProber) {
                state.copy(isLoggingIn = true)
            } else {
                state
            }
            DivingFishLoginScreen(
                state = displayState,
                onUsernameChange = coordinator::onUsernameChange,
                onPasswordChange = coordinator::onPasswordChange,
                onTogglePasswordVisibility = coordinator::togglePasswordVisibility,
                onSubmitLogin = {
                    coordinator.submitLogin(
                        scope = lifecycleScope,
                        onSuccess = {
                            if (!isFinishing && !isDestroyed) {
                                isNavigatingToProber = true
                                startActivity(Intent(this, ProberActivity::class.java))
                                finish()
                            }
                        },
                        onMessage = ::showAccountMessage
                    )
                },
                onOpenAccountSheet = coordinator::openAccountSheet,
                onDismissAccountSheet = coordinator::dismissAccountSheet,
                onSelectAccount = coordinator::selectAccount,
                onRequestDeleteAccount = coordinator::requestDeleteAccount,
                onCancelDeleteAccount = coordinator::cancelDeleteAccount,
                onConfirmDeleteAccount = {
                    coordinator.confirmDeleteAccount(onMessage = ::showAccountMessage)
                },
                onOpenUrl = ::openUrl,
                onNavigateBack = { finish() }
            )
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        if (::coordinator.isInitialized) {
            val saved = coordinator.exportSavedState()
            outState.putString(KEY_USERNAME, saved.username)
            outState.putString(KEY_PASSWORD, saved.password)
            outState.putBoolean(KEY_PASSWORD_VISIBLE, saved.isPasswordVisible)
            outState.putBoolean(KEY_SHEET_VISIBLE, saved.isAccountSheetVisible)
            outState.putString(KEY_PENDING_DELETE_USERNAME, saved.pendingDeleteUsername)
        }
    }

    override fun onDestroy() {
        if (::coordinator.isInitialized) {
            coordinator.cancelLogin()
        }
        super.onDestroy()
    }

    private fun showAccountMessage(message: DivingFishAccountMessage) {
        if (isFinishing || isDestroyed) return
        val text = when (message) {
            DivingFishAccountMessage.MissingCredentials ->
                getString(R.string.type_in_account_pwd_hint)

            is DivingFishAccountMessage.AccountRemoved -> {
                val resId = if (message.signedOut) {
                    R.string.saved_account_removed_and_signed_out
                } else {
                    R.string.saved_account_removed
                }
                getString(resId, message.username)
            }

            is DivingFishAccountMessage.ServerError -> message.message

            DivingFishAccountMessage.LoginFailed ->
                getString(R.string.diving_fish_login_failed)
        }
        Toast.makeText(this, text, Toast.LENGTH_SHORT).show()
    }

    private fun openUrl(url: String) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url.trim())))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, R.string.open_browser_failed, Toast.LENGTH_SHORT).show()
        }
    }

    companion object {
        private const val KEY_USERNAME = "diving_fish_login_username"
        private const val KEY_PASSWORD = "diving_fish_login_password"
        private const val KEY_PASSWORD_VISIBLE = "diving_fish_login_password_visible"
        private const val KEY_SHEET_VISIBLE = "diving_fish_login_sheet_visible"
        private const val KEY_PENDING_DELETE_USERNAME = "diving_fish_login_pending_delete"
    }
}
