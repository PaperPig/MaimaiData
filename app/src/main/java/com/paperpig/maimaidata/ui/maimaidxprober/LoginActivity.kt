package com.paperpig.maimaidata.ui.maimaidxprober

import android.content.Intent
import android.os.Bundle
import android.text.InputType
import android.view.MenuItem
import android.view.View
import android.widget.Toast
import com.google.gson.Gson
import com.paperpig.maimaidata.R
import com.paperpig.maimaidata.databinding.ActivityLoginBinding
import com.paperpig.maimaidata.model.ResponseErrorBody
import com.paperpig.maimaidata.network.MaimaiDataRequests
import com.paperpig.maimaidata.ui.BaseActivity
import com.paperpig.maimaidata.utils.SpUtil
import io.reactivex.disposables.Disposable

class LoginActivity : BaseActivity<ActivityLoginBinding>() {
    private var isPasswordVisible = false
    private var loginRequest: Disposable? = null
    private var pendingLoginUsername: String? = null

    override val includeImeInBottomInset: Boolean = true

    override fun inflateBinding() = ActivityLoginBinding.inflate(layoutInflater)

    override fun topInsetTargetView(): View = binding.toolbarLayout.toolbar

    override fun bottomInsetTargetView(): View = binding.container

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setSupportActionBar(binding.toolbarLayout.toolbar)

        supportActionBar?.apply {
            setDisplayHomeAsUpEnabled(true)
            setDisplayShowHomeEnabled(true)
            title = getString(R.string.login)
        }

        binding.username.setText(SpUtil.getUserName())
        binding.password.setText(SpUtil.getPassword())

        supportFragmentManager.setFragmentResultListener(AccountListBottomSheet.REQUEST_KEY, this) { _, result ->
            val selected = result.getString(AccountListBottomSheet.RESULT_ACCOUNT)
                ?: return@setFragmentResultListener
            if (selected !in SpUtil.getManagedDivingFishUsernames()) return@setFragmentResultListener

            if (result.getBoolean(AccountListBottomSheet.RESULT_DELETE)) {
                val signedOut = SpUtil.removeAccount(selected)
                if (signedOut || pendingLoginUsername == selected) {
                    cancelPendingLogin()
                }
                if (signedOut || binding.username.text.toString() == selected) {
                    clearLoginFields()
                }
                val message = if (signedOut) {
                    R.string.saved_account_removed_and_signed_out
                } else {
                    R.string.saved_account_removed
                }
                Toast.makeText(this, getString(message, selected), Toast.LENGTH_SHORT).show()
            } else {
                val password = if (selected == SpUtil.getUserName()) {
                    SpUtil.getPassword()
                } else {
                    SpUtil.getAccountHistory().firstOrNull { it.first == selected }?.second
                        ?: return@setFragmentResultListener
                }
                binding.username.setText(selected)
                binding.password.setText(password)
            }
        }
        binding.showAccountListButton.setOnClickListener {
            AccountListBottomSheet().show(supportFragmentManager, "AccountList")
        }

        binding.eyeIcon.setOnClickListener {
            isPasswordVisible = !isPasswordVisible
            if (isPasswordVisible) {
                binding.password.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                binding.eyeIcon.setImageResource(R.drawable.eye_closed)
            } else {
                binding.password.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
                binding.eyeIcon.setImageResource(R.drawable.eye_open)
            }
            binding.password.setSelection(binding.password.text.length)
        }

        binding.loginBtn.setOnClickListener {
            val username = binding.username.text.toString()
            val password = binding.password.text.toString()

            if (username.isEmpty() || password.isEmpty()) {
                Toast.makeText(this, R.string.type_in_account_pwd_hint, Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            binding.loading.visibility = View.VISIBLE
            loginRequest?.dispose()
            pendingLoginUsername = username
            loginRequest = MaimaiDataRequests.login(username, password)
                .subscribe({
                    pendingLoginUsername = null
                    binding.loading.visibility = View.GONE

                    if (it.code() == 200) {
                        val cookie = it.headers()["set-cookie"] ?: ""
                        if (cookie.isNotBlank()) {
                            SpUtil.putLoginInfo(username, password, cookie)
                            startActivity(Intent(this, ProberActivity::class.java))
                            finish()
                        }
                    } else {
                        val errorString = it.errorBody()?.string()
                        val errorEntity = Gson().fromJson(errorString, ResponseErrorBody::class.java)
                        Toast.makeText(this, errorEntity.message, Toast.LENGTH_SHORT).show()
                    }
                }, {
                    pendingLoginUsername = null
                    binding.loading.visibility = View.GONE
                    it.printStackTrace()
                })
        }
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean = when (item.itemId) {
        android.R.id.home -> {
            finish()
            true
        }
        else -> super.onOptionsItemSelected(item)
    }

    private fun cancelPendingLogin() {
        loginRequest?.dispose()
        loginRequest = null
        pendingLoginUsername = null
        binding.loading.visibility = View.GONE
    }

    private fun clearLoginFields() {
        binding.username.text.clear()
        binding.password.text.clear()
    }

    override fun onDestroy() {
        loginRequest?.dispose()
        super.onDestroy()
    }
}
