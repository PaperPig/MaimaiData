package com.paperpig.maimaidata.ui.rating

import android.app.Activity.RESULT_OK
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings as AndroidSettings
import android.view.Menu
import android.view.MenuInflater
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.core.view.MenuProvider
import androidx.lifecycle.lifecycleScope
import com.paperpig.maimaidata.R
import com.paperpig.maimaidata.crawler.CrawlerCaller
import com.paperpig.maimaidata.crawler.WechatCrawlerListener
import com.paperpig.maimaidata.databinding.FragmentRatingBinding
import com.paperpig.maimaidata.model.toSharedModel
import com.paperpig.maimaidata.network.server.HttpServerService
import com.paperpig.maimaidata.network.vpn.core.LocalVpnService
import com.paperpig.maimaidata.repository.PlayerProfileRepository
import com.paperpig.maimaidata.shared.account.LxnsAccountMessage
import com.paperpig.maimaidata.shared.account.LxnsAccountRules
import com.paperpig.maimaidata.shared.account.LxnsBindCoordinator
import com.paperpig.maimaidata.shared.account.LxnsBindSavedState
import com.paperpig.maimaidata.shared.profile.PlayerProfile as SharedPlayerProfile
import com.paperpig.maimaidata.shared.proxy.ProxyStartValidation
import com.paperpig.maimaidata.shared.proxy.SharedProberUploadTarget
import com.paperpig.maimaidata.shared.proxy.WechatProxyCoordinator
import com.paperpig.maimaidata.shared.proxy.WechatProxyPreferencesStore
import com.paperpig.maimaidata.shared.proxy.WechatProxyRules
import com.paperpig.maimaidata.shared.rating.RatingAccountsSummary
import com.paperpig.maimaidata.shared.rating.RatingTabScreen
import com.paperpig.maimaidata.shared.ui.LocalMaimaiImageRenderer
import com.paperpig.maimaidata.ui.BaseFragment
import com.paperpig.maimaidata.ui.MainActivity
import com.paperpig.maimaidata.ui.about.SettingsActivity
import com.paperpig.maimaidata.ui.checklist.LevelCheckActivity
import com.paperpig.maimaidata.ui.checklist.VersionCheckActivity
import com.paperpig.maimaidata.ui.compose.AndroidMaimaiImageRenderer
import com.paperpig.maimaidata.ui.finaletodx.FinaleToDxActivity
import com.paperpig.maimaidata.ui.maimaidxprober.AndroidLxnsAccountClient
import com.paperpig.maimaidata.ui.maimaidxprober.AndroidLxnsAccountStore
import com.paperpig.maimaidata.ui.maimaidxprober.FriendManageActivity
import com.paperpig.maimaidata.ui.maimaidxprober.LoginActivity
import com.paperpig.maimaidata.ui.maimaidxprober.ProberActivity
import com.paperpig.maimaidata.utils.FriendStore
import com.paperpig.maimaidata.utils.SpUtil
import com.paperpig.maimaidata.widgets.ProberUploadTarget
import com.paperpig.maimaidata.widgets.Settings
import java.text.SimpleDateFormat
import java.util.Locale
import kotlin.random.Random

class RatingFragment : BaseFragment<FragmentRatingBinding>(), WechatCrawlerListener,
    LocalVpnService.onStatusChangedListener {

    private lateinit var binding: FragmentRatingBinding

    private lateinit var lxnsBindCoordinator: LxnsBindCoordinator
    private lateinit var wechatProxyCoordinator: WechatProxyCoordinator
    private var currentPlayerProfile by mutableStateOf<SharedPlayerProfile?>(null)
    private var accountsSummary by mutableStateOf(RatingAccountsSummary())
    private var bottomPaddingPx by mutableIntStateOf(0)
    private var scrollToTopTick by mutableIntStateOf(0)
    private val profileRepository by lazy { PlayerProfileRepository.getInstance() }

    private val httpServiceIntent by lazy {
        Intent(requireContext(), HttpServerService::class.java)
    }

    private val vpnActivityResultLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            startProxyServices()
        } else {
            // 系统可能直接关闭授权页，主动提示用户检查 VPN 设置。
            wechatProxyCoordinator.showVpnAuthFailedDialog()
        }
    }

    companion object {
        @JvmStatic
        fun newInstance() = RatingFragment()

        const val TAG = "RatingFragment"
        private const val KEY_LXNS_BIND_VISIBLE = "lxns_bind_visible"
        private const val KEY_LXNS_BIND_TOKEN = "lxns_bind_token"
        private const val KEY_LXNS_BIND_TOKEN_VISIBLE = "lxns_bind_token_visible"
        private const val KEY_LXNS_BIND_ERROR_TYPE = "lxns_bind_error_type"
        private const val KEY_LXNS_BIND_ERROR_MESSAGE = "lxns_bind_error_message"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val savedLxnsState = savedInstanceState?.let { bundle ->
            if (bundle.containsKey(KEY_LXNS_BIND_VISIBLE)) {
                LxnsBindSavedState(
                    isVisible = bundle.getBoolean(KEY_LXNS_BIND_VISIBLE, false),
                    tokenInput = bundle.getString(KEY_LXNS_BIND_TOKEN, ""),
                    isTokenVisible = bundle.getBoolean(KEY_LXNS_BIND_TOKEN_VISIBLE, false),
                    errorType = bundle.getString(KEY_LXNS_BIND_ERROR_TYPE),
                    errorMessage = bundle.getString(KEY_LXNS_BIND_ERROR_MESSAGE)
                )
            } else {
                null
            }
        }
        lxnsBindCoordinator = LxnsBindCoordinator(
            store = AndroidLxnsAccountStore(),
            client = AndroidLxnsAccountClient(),
            initialSavedState = savedLxnsState
        )
        wechatProxyCoordinator = WechatProxyCoordinator(
            preferencesStore = AndroidWechatProxyPreferencesStore(),
            isSupported = true
        )
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        if (::lxnsBindCoordinator.isInitialized) {
            val saved = lxnsBindCoordinator.exportSavedState()
            outState.putBoolean(KEY_LXNS_BIND_VISIBLE, saved.isVisible)
            outState.putString(KEY_LXNS_BIND_TOKEN, saved.tokenInput)
            outState.putBoolean(KEY_LXNS_BIND_TOKEN_VISIBLE, saved.isTokenVisible)
            outState.putString(KEY_LXNS_BIND_ERROR_TYPE, saved.errorType)
            outState.putString(KEY_LXNS_BIND_ERROR_MESSAGE, saved.errorMessage)
        }
    }

    override fun getViewBinding(container: ViewGroup?): FragmentRatingBinding {
        binding = FragmentRatingBinding.inflate(layoutInflater, container, false)
        return binding
    }

    override fun onResume() {
        super.onResume()
        refreshAccountStates()
        wechatProxyCoordinator.refreshPreferences()
        wechatProxyCoordinator.onProxyStatusChanged(LocalVpnService.IsRunning)
    }

    private fun refreshAccountStates() {
        val lxnsBound = SpUtil.hasLxnsBound()
        accountsSummary = RatingAccountsSummary(
            divingFishUserName = SpUtil.getUserName(),
            lxnsDisplayName = if (lxnsBound) {
                LxnsAccountRules.displayNameForBoundAccount(
                    SpUtil.getLxnsPlayerName(),
                    SpUtil.getLxnsFriendCode()
                )
            } else {
                null
            },
            lxnsRating = if (lxnsBound) SpUtil.getLxnsRating() else 0,
            friendCount = FriendStore.getInstance().count()
        )
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        (activity as? MainActivity)?.let {
            updateBottomPadding(it.getBottomContentPaddingPx())
        }
        wechatProxyCoordinator.onProxyStatusChanged(LocalVpnService.IsRunning)

        binding.ratingCompose.apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                val bindState by lxnsBindCoordinator.uiState.collectAsState()
                val proxyState by wechatProxyCoordinator.uiState.collectAsState()
                CompositionLocalProvider(LocalMaimaiImageRenderer provides AndroidMaimaiImageRenderer) {
                    RatingTabScreen(
                        playerProfile = currentPlayerProfile,
                        accountsSummary = accountsSummary,
                        lxnsBindState = bindState,
                        proxyState = proxyState,
                        bottomPaddingPx = bottomPaddingPx,
                        scrollToTopTick = scrollToTopTick,
                        onContentScrolled = { dy, canScrollUp ->
                            if (!isHidden) {
                                (activity as? MainActivity)?.onContentScrolled(
                                    dy = dy,
                                    canScrollUp = canScrollUp
                                )
                            }
                        },
                        onDivingFishLoginClick = {
                            startActivity(Intent(context, LoginActivity::class.java))
                        },
                        onDivingFishQueryClick = {
                            startActivity(Intent(context, ProberActivity::class.java))
                        },
                        onLxnsBindClick = {
                            lxnsBindCoordinator.open()
                        },
                        onLxnsQueryClick = {
                            ProberActivity.actionStart(requireContext(), ProberActivity.SOURCE_LXNS)
                        },
                        onFriendsManageClick = {
                            startActivity(Intent(context, FriendManageActivity::class.java))
                        },
                        onVersionCheckClick = {
                            startActivity(Intent(context, VersionCheckActivity::class.java))
                        },
                        onLevelCheckClick = {
                            startActivity(Intent(context, LevelCheckActivity::class.java))
                        },
                        onFinaleToDxClick = {
                            startActivity(Intent(context, FinaleToDxActivity::class.java))
                        },
                        onRatingCalcClick = {
                            startActivity(Intent(context, RatingCalculatorActivity::class.java))
                        },
                        onBreakDistributionClick = {
                            startActivity(Intent(context, BreakDistributionActivity::class.java))
                        },
                        onLxnsTokenInputChange = lxnsBindCoordinator::onTokenInputChange,
                        onLxnsToggleTokenVisibility = lxnsBindCoordinator::toggleTokenVisibility,
                        onLxnsSubmitBind = {
                            lxnsBindCoordinator.submitBind(
                                scope = viewLifecycleOwner.lifecycleScope,
                                onBound = {
                                    if (isAdded) {
                                        refreshAccountStates()
                                    }
                                },
                                onMessage = ::showLxnsMessage
                            )
                        },
                        onLxnsUnbind = {
                            lxnsBindCoordinator.unbind(
                                onUnbound = {
                                    if (isAdded) {
                                        refreshAccountStates()
                                    }
                                },
                                onMessage = ::showLxnsMessage
                            )
                        },
                        onLxnsDismiss = lxnsBindCoordinator::dismiss,
                        onProxySelectTarget = wechatProxyCoordinator::selectUploadTarget,
                        onProxyToggleDifficultyExpanded = wechatProxyCoordinator::toggleDifficultyExpanded,
                        onProxyToggleDifficulty = wechatProxyCoordinator::toggleDifficulty,
                        onProxyToggleClick = ::onProxyToggleClicked,
                        onProxyOpenLogSheet = wechatProxyCoordinator::openLogSheet,
                        onProxyDismissLogSheet = wechatProxyCoordinator::dismissLogSheet,
                        onProxyOpenHelpDialog = wechatProxyCoordinator::openHelpDialog,
                        onProxyDismissHelpDialog = wechatProxyCoordinator::dismissHelpDialog,
                        onVpnOpenSettings = ::openVpnSettings,
                        onVpnDismissAuthFailedDialog = wechatProxyCoordinator::dismissVpnAuthFailedDialog
                    )
                }
            }
        }

        profileRepository.getProfileLiveData().observe(viewLifecycleOwner) { profile ->
            currentPlayerProfile = profile?.toSharedModel()
        }

        CrawlerCaller.setOnWechatCrawlerListener(this)
        LocalVpnService.addOnStatusChangedListener(this)

        requireActivity().addMenuProvider(object : MenuProvider {
            override fun onPrepareMenu(menu: Menu) {
                menu.findItem(R.id.settings).isVisible = !isHidden
            }

            override fun onCreateMenu(menu: Menu, menuInflater: MenuInflater) {
                menuInflater.inflate(R.menu.about_menu, menu)
            }

            override fun onMenuItemSelected(menuItem: MenuItem): Boolean {
                when (menuItem.itemId) {
                    R.id.settings -> {
                        startActivity(Intent(requireContext(), SettingsActivity::class.java))
                        return true
                    }
                }
                return false
            }
        })
    }

    private fun onProxyToggleClicked() {
        if (!LocalVpnService.IsRunning) {
            val intent: Intent? = LocalVpnService.prepare(context)
            if (intent == null) {
                startProxyServices()
            } else {
                vpnActivityResultLauncher.launch(intent)
            }
        } else {
            LocalVpnService.IsRunning = false
            stopHttpService()
        }
    }

    private fun openVpnSettings() {
        wechatProxyCoordinator.dismissVpnAuthFailedDialog()
        try {
            startActivity(Intent(AndroidSettings.ACTION_VPN_SETTINGS))
        } catch (_: ActivityNotFoundException) {
            // 部分设备没有独立的 VPN 设置入口，提示用户手动打开。
            Toast.makeText(
                requireContext(),
                R.string.vpn_open_settings_manually,
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    private fun startProxyServices() {
        val target = SharedProberUploadTarget.fromPrefValue(Settings.getProberUploadTarget().prefValue)
        when (
            WechatProxyRules.validateBeforeStart(
                target = target,
                hasDivingFishAccount = SpUtil.getUserName().isNotEmpty(),
                hasLxnsBound = SpUtil.hasLxnsBound()
            )
        ) {
            ProxyStartValidation.MISSING_BOTH -> {
                Toast.makeText(
                    requireContext(),
                    getString(R.string.vpn_please_login_both),
                    Toast.LENGTH_SHORT
                ).show()
                return
            }

            ProxyStartValidation.MISSING_DIVING_FISH -> {
                Toast.makeText(
                    requireContext(),
                    getString(R.string.vpn_please_login),
                    Toast.LENGTH_SHORT
                ).show()
                return
            }

            ProxyStartValidation.MISSING_LXNS -> {
                Toast.makeText(
                    requireContext(),
                    getString(R.string.vpn_please_bind_lxns),
                    Toast.LENGTH_SHORT
                ).show()
                lxnsBindCoordinator.open()
                return
            }

            ProxyStartValidation.READY -> Unit
        }
        startVPNService()
        startHttpService()
        createLinkUrl()
        getWechatApi()
    }

    private fun createLinkUrl() {
        val link = WechatProxyRules.generateProxyLink(Random::nextInt)

        val mClipData = ClipData.newPlainText("copyText", link)
        (requireContext().getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(
            mClipData
        )

        Toast.makeText(
            requireContext(),
            "已复制链接，请在微信中粘贴并打开",
            Toast.LENGTH_SHORT
        ).show()
    }

    private fun getWechatApi() {
        try {
            val intent = Intent(Intent.ACTION_MAIN)
            val cmp = ComponentName("com.tencent.mm", "com.tencent.mm.ui.LauncherUI")
            intent.apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                component = cmp
            }
            startActivity(intent)
        } catch (_: ActivityNotFoundException) {
        }
    }

    private fun startVPNService() {
        requireContext().startService(Intent(requireContext(), LocalVpnService::class.java))
    }

    private fun startHttpService() {
        requireContext().startService(httpServiceIntent)
    }

    private fun stopHttpService() {
        requireContext().stopService(httpServiceIntent)
    }

    private fun currentTimestamp(): String {
        return SimpleDateFormat("HH:mm:ss", Locale.getDefault())
            .format(System.currentTimeMillis())
    }

    override fun onStatusChanged(status: String, isRunning: Boolean) {
        val runnable = {
            if (::wechatProxyCoordinator.isInitialized) {
                wechatProxyCoordinator.onProxyStatusChanged(isRunning)
            }
        }
        val host = activity
        if (host != null) {
            host.runOnUiThread(runnable)
        } else {
            runnable()
        }
    }

    override fun onLogReceived(logString: String) {
        wechatProxyCoordinator.onLogReceived(currentTimestamp(), logString)
    }

    override fun onMessageReceived(logString: String) {
        wechatProxyCoordinator.onMessageReceived(currentTimestamp(), logString)
    }

    override fun onStartAuth() {
        wechatProxyCoordinator.onStartAuth()
    }

    override fun onFinishUpdate() {
        wechatProxyCoordinator.onFinishUpdate()
        stopHttpService()
        refreshLxnsPlayerProfileIfNeeded()
    }

    private fun showLxnsMessage(message: LxnsAccountMessage) {
        if (!isAdded) return
        val ctx = requireContext()
        val (text, duration) = when (message) {
            is LxnsAccountMessage.BindSuccess ->
                ctx.getString(R.string.lxns_bind_success, message.playerName, message.rating) to Toast.LENGTH_SHORT

            LxnsAccountMessage.BindPendingSync ->
                ctx.getString(R.string.lxns_bind_pending_success) to Toast.LENGTH_LONG

            LxnsAccountMessage.UnbindSuccess ->
                ctx.getString(R.string.lxns_unbind_success) to Toast.LENGTH_SHORT
        }
        Toast.makeText(ctx, text, duration).show()
    }

    private fun refreshLxnsPlayerProfileIfNeeded() {
        if (!isAdded || view == null) return
        lxnsBindCoordinator.refreshBoundPlayerSilently(
            scope = viewLifecycleOwner.lifecycleScope,
            includesLxnsTarget = Settings.getProberUploadTarget().includesLxns(),
            onUpdated = {
                if (isAdded) {
                    refreshAccountStates()
                }
            }
        )
    }

    override fun onDestroyView() {
        if (::lxnsBindCoordinator.isInitialized) {
            lxnsBindCoordinator.cancelActiveRequests()
        }
        super.onDestroyView()
    }

    override fun onError(e: Exception) {
        val message = e.message?.takeIf { it.isNotBlank() } ?: e.toString()
        wechatProxyCoordinator.onError(currentTimestamp(), message)
        stopHttpService()
    }

    override fun onDestroy() {
        super.onDestroy()
        CrawlerCaller.removeOnWechatCrawlerListener()
        LocalVpnService.removeOnStatusChangedListener(this)
    }

    fun updateBottomPadding(contentPaddingBottom: Int) {
        if (!isAdded) return
        bottomPaddingPx = contentPaddingBottom
    }

    /**
     * 再次点击底栏当前 Tab：平滑滚动回顶部
     */
    fun onTabReselected() {
        if (!isAdded) return
        scrollToTopTick++
        (activity as? MainActivity)?.setBottomBarVisible(true)
    }
}

private class AndroidWechatProxyPreferencesStore : WechatProxyPreferencesStore {
    override fun getUploadTarget(): SharedProberUploadTarget {
        return SharedProberUploadTarget.fromPrefValue(Settings.getProberUploadTarget().prefValue)
    }

    override fun setUploadTarget(target: SharedProberUploadTarget) {
        Settings.setProberUploadTarget(ProberUploadTarget.fromPrefValue(target.prefValue))
    }

    override fun getSelectedDifficulties(): Set<Int> {
        return Settings.getUpdateDifficulty()
    }

    override fun setSelectedDifficulties(difficulties: Set<Int>) {
        Settings.setUpdateDifficulty(difficulties)
    }
}
