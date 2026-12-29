package com.paperpig.maimaidata.ui.maimaidxprober

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.paperpig.maimaidata.R
import com.paperpig.maimaidata.databinding.ItemFriendAccountBinding
import com.paperpig.maimaidata.model.FriendAccount
import com.paperpig.maimaidata.model.FriendSource
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class FriendAdapter(
    private val onRefreshClick: (FriendAccount) -> Unit,
    private val onRemoveClick: (FriendAccount) -> Unit
) : RecyclerView.Adapter<FriendAdapter.ViewHolder>() {

    private var items: List<FriendAccount> = emptyList()
    private val busyIds: MutableSet<String> = mutableSetOf()
    private val dateFormatter = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())

    class ViewHolder(val binding: ItemFriendAccountBinding) : RecyclerView.ViewHolder(binding.root)

    fun submitList(newItems: List<FriendAccount>) {
        items = newItems
        notifyDataSetChanged()
    }

    fun setBusy(friendId: String, busy: Boolean) {
        val changed = if (busy) busyIds.add(friendId) else busyIds.remove(friendId)
        if (!changed) return
        val index = items.indexOfFirst { it.id == friendId }
        if (index >= 0) {
            notifyItemChanged(index)
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemFriendAccountBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return ViewHolder(binding)
    }

    override fun getItemCount(): Int = items.size

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val friend = items[position]
        val context = holder.itemView.context
        val isBusy = busyIds.contains(friend.id)

        with(holder.binding) {
            val isLxns = friend.source == FriendSource.LXNS
            friendSourceBadgeTv.setText(
                if (isLxns) R.string.friend_source_lxns_badge else R.string.friend_source_df_badge
            )
            friendNameTv.text = friend.effectiveDisplayName
            friendRatingTv.text = if (friend.rating > 0) {
                context.getString(R.string.friend_rating, friend.rating)
            } else {
                context.getString(R.string.friend_rating_unsynced)
            }

            val subtitle = friend.identifier.takeIf { it.isNotBlank() }?.let { id ->
                context.getString(
                    if (isLxns) R.string.friend_subtitle_lxns_code else R.string.friend_subtitle_df_id,
                    id
                )
            }.orEmpty()
            if (subtitle.isNotBlank()) {
                friendSubtitleTv.visibility = View.VISIBLE
                friendSubtitleTv.text = subtitle
            } else {
                friendSubtitleTv.visibility = View.GONE
            }

            friendRecordsTv.text = if (friend.scoreSyncedAtEpochMs <= 0L) {
                context.getString(R.string.friend_records_unsynced)
            } else {
                context.getString(R.string.friend_records_count, friend.recordCount)
            }
            friendTokenStateTv.visibility = if (friend.scoreAccessRevoked) View.VISIBLE else View.GONE
            if (friend.scoreAccessRevoked) friendTokenStateTv.setText(R.string.friend_score_access_revoked)

            val syncTimeText = if (friend.scoreSyncedAtEpochMs > 0L) {
                dateFormatter.format(Date(friend.scoreSyncedAtEpochMs))
            } else {
                "-"
            }
            friendLastSyncTv.text = context.getString(R.string.friend_last_sync, syncTimeText)

            friendRefreshBtn.isEnabled = !isBusy
            friendRemoveBtn.isEnabled = !isBusy
            friendRefreshBtn.setOnClickListener { onRefreshClick(friend) }
            friendRemoveBtn.setOnClickListener { onRemoveClick(friend) }
        }
    }
}
