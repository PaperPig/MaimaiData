package com.paperpig.maimaidata.ui.maimaidxprober

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.os.bundleOf
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.paperpig.maimaidata.R
import com.paperpig.maimaidata.databinding.FragmentAccountListBottomSheetBinding

class AccountListBottomSheet : BottomSheetDialogFragment() {
    companion object {
        const val REQUEST_KEY = "saved_diving_fish_account"
        const val RESULT_ACCOUNT = "account"
        const val RESULT_DELETE = "delete"
        private const val ARG_ACCOUNTS = "accounts"
        private const val STATE_DELETE_MODE = "delete_mode"

        fun newInstance(accounts: List<String>) = AccountListBottomSheet().apply {
            arguments = bundleOf(ARG_ACCOUNTS to ArrayList(accounts))
        }
    }

    override fun getTheme(): Int {
        return R.style.Theme_Material3_Light_BottomSheetDialog
    }

    private var deleteMode = false
    private lateinit var binding: FragmentAccountListBottomSheetBinding

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View? {
        binding = FragmentAccountListBottomSheetBinding.inflate(layoutInflater, container, false)

        val accounts = arguments?.getStringArrayList(ARG_ACCOUNTS).orEmpty()
        deleteMode = savedInstanceState?.getBoolean(STATE_DELETE_MODE) == true && accounts.isNotEmpty()
        binding.accountEmptyState.visibility = if (accounts.isEmpty()) View.VISIBLE else View.GONE
        binding.deleteModeButton.visibility = if (accounts.isEmpty()) View.GONE else View.VISIBLE
        binding.accountRecyclerView.apply {
            layoutManager = LinearLayoutManager(context)
            adapter = AccountAdapter(accounts) { selected ->
                parentFragmentManager.setFragmentResult(
                    REQUEST_KEY,
                    bundleOf(RESULT_ACCOUNT to selected, RESULT_DELETE to deleteMode)
                )
                dismiss()
            }
        }

        updateTitle()
        binding.deleteModeButton.setOnClickListener {
            deleteMode = !deleteMode
            updateTitle()
        }

        return binding.root
    }

    private fun updateTitle() {
        binding.titleText.setText(if (deleteMode) R.string.remove_saved_account else R.string.selectAccount)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(STATE_DELETE_MODE, deleteMode)
    }
}
