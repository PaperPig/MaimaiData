package com.paperpig.maimaidata.ui.maimaidxprober

import android.content.Intent
import android.os.Bundle
import android.text.InputType
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.widget.Toast
import com.google.android.material.dialog.MaterialAlertDialogBuilder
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
            val account = SpUtil.getAccountHistory().firstOrNull { it.first == selected }
                ?: return@setFragmentResultListener

            if (result.getBoolean(AccountListBottomSheet.RESULT_DELETE)) {
                SpUtil.removeAccount(selected)
                Toast.makeText(
                    this, getString(R.string.saved_account_removed, selected), Toast.LENGTH_SHORT
                ).show()
            } else {
                binding.username.setText(account.first)
                binding.password.setText(account.second)
            }
        }
        binding.showAccountListButton.setOnClickListener {
            val accounts = SpUtil.getAccountHistory().map { it.first }
            AccountListBottomSheet.newInstance(accounts).show(supportFragmentManager, "AccountList")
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
            loginRequest = MaimaiDataRequests.login(username, password)
                .subscribe({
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
                    binding.loading.visibility = View.GONE
                    it.printStackTrace()
                })
        }
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.diving_fish_login_menu, menu)
        return true
    }

    override fun onPrepareOptionsMenu(menu: Menu): Boolean {
        menu.findItem(R.id.action_sign_out_diving_fish).isVisible = SpUtil.getUserName().isNotBlank()
        return super.onPrepareOptionsMenu(menu)
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean = when (item.itemId) {
        android.R.id.home -> {
            finish()
            true
        }
        R.id.action_sign_out_diving_fish -> {
            MaterialAlertDialogBuilder(this)
                .setTitle(R.string.diving_fish_sign_out)
                .setMessage(R.string.diving_fish_sign_out_message)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.diving_fish_sign_out) { _, _ ->
                    loginRequest?.dispose()
                    SpUtil.clearDivingFishSession()
                    binding.username.text.clear()
                    binding.password.text.clear()
                    binding.loading.visibility = View.GONE
                    invalidateOptionsMenu()
                    Toast.makeText(this, R.string.diving_fish_signed_out, Toast.LENGTH_SHORT).show()
                }
                .show()
            true
        }
        else -> super.onOptionsItemSelected(item)
    }

    override fun onDestroy() {
        loginRequest?.dispose()
        super.onDestroy()
    }
}
