package com.paperpig.maimaidata.ui.maimaidxprober

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.paperpig.maimaidata.R
import com.paperpig.maimaidata.databinding.ItemDivingFishAccountBinding

class AccountAdapter(
    private val accounts: List<String>,
    private val currentAccount: String,
    private val onAccountSelected: (String) -> Unit,
    private val onAccountDelete: (String) -> Unit
) : RecyclerView.Adapter<AccountAdapter.ViewHolder>() {

    inner class ViewHolder(val binding: ItemDivingFishAccountBinding) : RecyclerView.ViewHolder(binding.root) {
        init {
            binding.root.setOnClickListener {
                accounts.getOrNull(bindingAdapterPosition)?.let(onAccountSelected)
            }
            binding.accountDeleteButton.setOnClickListener {
                accounts.getOrNull(bindingAdapterPosition)?.let(onAccountDelete)
            }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder =
        ViewHolder(ItemDivingFishAccountBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun getItemCount(): Int = accounts.size

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val account = accounts[position]
        with(holder.binding) {
            accountName.text = account
            accountCurrentBadge.visibility = if (account == currentAccount) View.VISIBLE else View.GONE
            accountDeleteButton.contentDescription = root.context.getString(R.string.delete_account_accessibility, account)
        }
    }
}
