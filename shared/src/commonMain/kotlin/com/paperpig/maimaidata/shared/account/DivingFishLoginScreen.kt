package com.paperpig.maimaidata.shared.account

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.paperpig.maimaidata.shared.resources.Res
import com.paperpig.maimaidata.shared.resources.account_management
import com.paperpig.maimaidata.shared.resources.diving_fish_prober
import com.paperpig.maimaidata.shared.resources.hide_password
import com.paperpig.maimaidata.shared.resources.ic_visibility
import com.paperpig.maimaidata.shared.resources.ic_visibility_off
import com.paperpig.maimaidata.shared.resources.login
import com.paperpig.maimaidata.shared.resources.password
import com.paperpig.maimaidata.shared.resources.prober_tips
import com.paperpig.maimaidata.shared.resources.prober_url
import com.paperpig.maimaidata.shared.resources.show_password
import com.paperpig.maimaidata.shared.resources.username
import com.paperpig.maimaidata.shared.ui.MaimaiCard
import com.paperpig.maimaidata.shared.ui.MaimaiColors
import com.paperpig.maimaidata.shared.ui.MaimaiTheme
import com.paperpig.maimaidata.shared.ui.MaimaiTopBar
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

@Composable
fun DivingFishLoginScreen(
    state: DivingFishLoginUiState,
    onUsernameChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onTogglePasswordVisibility: () -> Unit,
    onSubmitLogin: () -> Unit,
    onOpenAccountSheet: () -> Unit,
    onDismissAccountSheet: () -> Unit,
    onSelectAccount: (String) -> Unit,
    onRequestDeleteAccount: (ManagedDivingFishAccount) -> Unit,
    onCancelDeleteAccount: () -> Unit,
    onConfirmDeleteAccount: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    MaimaiTheme {
        val focusManager = LocalFocusManager.current
        val keyboardController = LocalSoftwareKeyboardController.current

        Column(
            modifier = modifier
                .fillMaxSize()
                .background(MaimaiColors.CanvasBackground)
        ) {
            MaimaiTopBar(
                title = stringResource(Res.string.login),
                onNavigateBack = onNavigateBack
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .windowInsetsPadding(
                        WindowInsets.navigationBars
                            .union(WindowInsets.ime)
                            .union(
                                WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal)
                            )
                    )
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                MaimaiCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Text(
                            text = stringResource(Res.string.diving_fish_prober),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaimaiColors.PrimaryText
                        )

                        OutlinedTextField(
                            value = state.username,
                            onValueChange = onUsernameChange,
                            label = { Text(text = stringResource(Res.string.username)) },
                            singleLine = true,
                            readOnly = state.isLoggingIn,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Text,
                                imeAction = ImeAction.Next
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("diving_fish_username_input")
                        )

                        OutlinedTextField(
                            value = state.password,
                            onValueChange = onPasswordChange,
                            label = { Text(text = stringResource(Res.string.password)) },
                            singleLine = true,
                            readOnly = state.isLoggingIn,
                            visualTransformation = if (state.isPasswordVisible) {
                                VisualTransformation.None
                            } else {
                                PasswordVisualTransformation()
                            },
                            trailingIcon = {
                                IconButton(
                                    onClick = onTogglePasswordVisibility
                                ) {
                                    Icon(
                                        painter = painterResource(
                                            if (state.isPasswordVisible) {
                                                Res.drawable.ic_visibility_off
                                            } else {
                                                Res.drawable.ic_visibility
                                            }
                                        ),
                                        contentDescription = stringResource(
                                            if (state.isPasswordVisible) {
                                                Res.string.hide_password
                                            } else {
                                                Res.string.show_password
                                            }
                                        ),
                                        tint = MaimaiColors.SecondaryText,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            },
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Password,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(
                                onDone = {
                                    if (state.username.isNotEmpty() && state.password.isNotEmpty()) {
                                        focusManager.clearFocus()
                                        keyboardController?.hide()
                                    }
                                    onSubmitLogin()
                                }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("diving_fish_password_input")
                        )

                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = {
                                    if (state.username.isNotEmpty() && state.password.isNotEmpty()) {
                                        focusManager.clearFocus()
                                        keyboardController?.hide()
                                    }
                                    onSubmitLogin()
                                },
                                enabled = !state.isLoggingIn,
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaimaiColors.BrandPrimary,
                                    contentColor = Color.White,
                                    disabledContainerColor = MaimaiColors.BrandPrimary,
                                    disabledContentColor = Color.White
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (state.isLoggingIn) {
                                        CircularProgressIndicator(
                                            color = Color.White,
                                            strokeWidth = 2.dp,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Text(text = stringResource(Res.string.login))
                                }
                            }

                            OutlinedButton(
                                onClick = {
                                    focusManager.clearFocus()
                                    keyboardController?.hide()
                                    onOpenAccountSheet()
                                },
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, MaimaiColors.CardStroke),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("diving_fish_account_list_button")
                            ) {
                                Text(
                                    text = stringResource(Res.string.account_management),
                                    color = MaimaiColors.PrimaryText
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = stringResource(Res.string.prober_tips),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaimaiColors.SecondaryText,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = stringResource(Res.string.prober_url),
                        style = MaterialTheme.typography.bodySmall.copy(
                            textDecoration = TextDecoration.Underline
                        ),
                        color = MaimaiColors.BrandPrimary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .clickable { onOpenUrl(DivingFishAccountRules.PROBER_GITHUB_URL) }
                            .padding(vertical = 4.dp, horizontal = 8.dp)
                    )
                }
            }
        }

        if (state.isAccountSheetVisible) {
            DivingFishAccountSheet(
                accounts = state.managedAccounts,
                onSelectAccount = onSelectAccount,
                onRequestDeleteAccount = onRequestDeleteAccount,
                onDismiss = onDismissAccountSheet
            )
        }

        state.pendingDeleteAccount?.let { account ->
            DivingFishDeleteConfirmDialog(
                account = account,
                onCancel = onCancelDeleteAccount,
                onConfirm = onConfirmDeleteAccount
            )
        }
    }
}
