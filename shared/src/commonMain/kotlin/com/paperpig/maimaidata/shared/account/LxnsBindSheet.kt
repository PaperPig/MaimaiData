package com.paperpig.maimaidata.shared.account

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.paperpig.maimaidata.shared.resources.Res
import com.paperpig.maimaidata.shared.resources.ic_visibility
import com.paperpig.maimaidata.shared.resources.ic_visibility_off
import com.paperpig.maimaidata.shared.resources.lxns_bind_confirm
import com.paperpig.maimaidata.shared.resources.lxns_bind_failed_default
import com.paperpig.maimaidata.shared.resources.lxns_bind_tips
import com.paperpig.maimaidata.shared.resources.lxns_bind_title
import com.paperpig.maimaidata.shared.resources.lxns_hide_token
import com.paperpig.maimaidata.shared.resources.lxns_invalid_token_input
import com.paperpig.maimaidata.shared.resources.lxns_show_token
import com.paperpig.maimaidata.shared.resources.lxns_unbind
import com.paperpig.maimaidata.shared.resources.lxns_user_token_hint
import com.paperpig.maimaidata.shared.ui.MaimaiColors
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private val LxnsErrorRed = Color(0xFFFF4646)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LxnsBindSheet(
    state: LxnsBindUiState,
    onTokenInputChange: (String) -> Unit,
    onToggleTokenVisibility: () -> Unit,
    onSubmitBind: () -> Unit,
    onUnbind: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        dragHandle = null,
        containerColor = MaimaiColors.CardSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
                .padding(20.dp)
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .width(48.dp)
                    .height(3.dp)
                    .background(MaimaiColors.BrandPrimary)
            )

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = stringResource(Res.string.lxns_bind_title),
                color = Color.Black,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = stringResource(Res.string.lxns_bind_tips),
                color = MaimaiColors.SecondaryText,
                fontSize = 12.sp,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(14.dp))

            OutlinedTextField(
                value = state.tokenInput,
                onValueChange = onTokenInputChange,
                label = { Text(text = stringResource(Res.string.lxns_user_token_hint)) },
                singleLine = true,
                readOnly = state.isBinding,
                visualTransformation = if (state.isTokenVisible) {
                    VisualTransformation.None
                } else {
                    PasswordVisualTransformation()
                },
                trailingIcon = {
                    IconButton(
                        onClick = onToggleTokenVisibility,
                        modifier = Modifier.testTag("lxns_token_visibility_toggle")
                    ) {
                        Icon(
                            painter = painterResource(
                                if (state.isTokenVisible) {
                                    Res.drawable.ic_visibility_off
                                } else {
                                    Res.drawable.ic_visibility
                                }
                            ),
                            contentDescription = stringResource(
                                if (state.isTokenVisible) {
                                    Res.string.lxns_hide_token
                                } else {
                                    Res.string.lxns_show_token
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
                        if (LxnsAccountRules.validateToken(state.tokenInput) == LxnsTokenValidation.VALID) {
                            focusManager.clearFocus()
                            keyboardController?.hide()
                        }
                        onSubmitBind()
                    }
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("lxns_token_input")
            )

            state.error?.let { error ->
                val errorText = when (error) {
                    LxnsBindError.InvalidTokenInput -> stringResource(Res.string.lxns_invalid_token_input)
                    LxnsBindError.GenericBindFailure -> stringResource(Res.string.lxns_bind_failed_default)
                    is LxnsBindError.Message -> error.text
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = errorText,
                    color = LxnsErrorRed,
                    fontSize = 12.sp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("lxns_bind_error")
                )
            }

            if (state.isBinding) {
                Spacer(modifier = Modifier.height(10.dp))
                LinearProgressIndicator(
                    color = MaimaiColors.BrandPrimary,
                    trackColor = MaimaiColors.ProgressTrack,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("lxns_bind_progress")
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (state.hasBoundAccount) {
                    OutlinedButton(
                        onClick = {
                            focusManager.clearFocus()
                            keyboardController?.hide()
                            onUnbind()
                        },
                        enabled = !state.isBinding,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, MaimaiColors.CardStroke),
                        modifier = Modifier.testTag("lxns_unbind_button")
                    ) {
                        Text(
                            text = stringResource(Res.string.lxns_unbind),
                            color = MaimaiColors.PrimaryText
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                }

                Button(
                    onClick = {
                        if (LxnsAccountRules.validateToken(state.tokenInput) == LxnsTokenValidation.VALID) {
                            focusManager.clearFocus()
                            keyboardController?.hide()
                        }
                        onSubmitBind()
                    },
                    enabled = !state.isBinding,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaimaiColors.BrandPrimary,
                        contentColor = Color.White
                    ),
                    modifier = Modifier.testTag("lxns_bind_confirm_button")
                ) {
                    Text(text = stringResource(Res.string.lxns_bind_confirm))
                }
            }
        }
    }
}
