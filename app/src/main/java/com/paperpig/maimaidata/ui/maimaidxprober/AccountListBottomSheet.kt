package com.paperpig.maimaidata.ui.maimaidxprober

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.appcompat.app.AlertDialog
import androidx.core.os.bundleOf
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.paperpig.maimaidata.R
import com.paperpig.maimaidata.databinding.FragmentAccountListBottomSheetBinding
import com.paperpig.maimaidata.utils.SpUtil

class AccountListBottomSheet : BottomSheetDialogFragment() {
    companion object {
        const val REQUEST_KEY = "saved_diving_fish_account"
        const val RESULT_ACCOUNT = "account"
        const val RESULT_DELETE = "delete"
    }

    override fun getTheme(): Int = R.style.Theme_Material3_Light_BottomSheetDialog

    private var deleteConfirmation: AlertDialog? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        val binding = FragmentAccountListBottomSheetBinding.inflate(inflater, container, false)
        val accounts = SpUtil.getManagedDivingFishUsernames()
        binding.accountEmptyState.visibility = if (accounts.isEmpty()) View.VISIBLE else View.GONE
        binding.accountListHint.visibility = if (accounts.isEmpty()) View.GONE else View.VISIBLE
        binding.accountRecyclerView.apply {
            layoutManager = LinearLayoutManager(context)
            adapter = AccountAdapter(
                accounts,
                currentAccount = SpUtil.getUserName(),
                onAccountSelected = { sendAccountResult(it, delete = false) },
                onAccountDelete = ::confirmDelete
            )
        }
        return binding.root
    }

    private fun confirmDelete(account: String) {
        if (deleteConfirmation?.isShowing == true) return
        val message = if (account == SpUtil.getUserName()) {
            R.string.delete_current_account_message
        } else {
            R.string.delete_saved_account_message
        }
        deleteConfirmation = MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.remove_saved_account)
            .setMessage(getString(message, account))
            .setNegativeButton(R.string.common_cancel, null)
            .setPositiveButton(R.string.delete_account_action) { _, _ ->
                sendAccountResult(account, delete = true)
            }
            .show()
    }

    private fun sendAccountResult(account: String, delete: Boolean) {
        parentFragmentManager.setFragmentResult(
            REQUEST_KEY,
            bundleOf(RESULT_ACCOUNT to account, RESULT_DELETE to delete)
        )
        dismiss()
    }

    override fun onDestroyView() {
        deleteConfirmation?.dismiss()
        deleteConfirmation = null
        super.onDestroyView()
    }
}
