package com.example.fluxio.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.fluxio.TransferViewModel

@Composable
fun LoginScreen(
    model: TransferViewModel,
    modifier: Modifier = Modifier
) {
    val focusManager = LocalFocusManager.current

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState()),
        contentAlignment = Alignment.Center
    ) {
        val isWide = maxWidth >= 720.dp
        val outerPadding = if (isWide) 32.dp else 20.dp

        if (isWide) {
            Row(
                modifier = Modifier
                    .widthIn(max = 980.dp)
                    .fillMaxWidth()
                    .padding(outerPadding),
                horizontalArrangement = Arrangement.spacedBy(28.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                BrandIntroSection(modifier = Modifier.weight(1f))
                LoginFormCard(
                    model = model,
                    onSubmit = {
                        focusManager.clearFocus()
                        if (!model.busy && model.password.isNotEmpty()) {
                            model.login()
                        }
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .widthIn(max = 460.dp)
                    .fillMaxWidth()
                    .padding(outerPadding),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                BrandIntroSection()
                LoginFormCard(
                    model = model,
                    onSubmit = {
                        focusManager.clearFocus()
                        if (!model.busy && model.password.isNotEmpty()) {
                            model.login()
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun BrandIntroSection(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Surface(
            color = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            shape = RoundedCornerShape(10.dp)
        ) {
            Text(
                text = "CLOUD FILE TRANSFER",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
            )
        }
        Text(
            text = "Fluxio Storage",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "Tải lên, lưu trữ và khôi phục file dung lượng lớn lên tới 5 GiB với luồng streaming tối ưu bộ nhớ.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun LoginFormCard(
    model: TransferViewModel,
    onSubmit: () -> Unit,
    modifier: Modifier = Modifier
) {
    ElevatedCard(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    ) {
        Column(
            modifier = Modifier.padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (com.example.fluxio.BuildConfig.BUILD_TYPE == "benchmark") {
                androidx.compose.material3.FilledTonalButton(
                    onClick = model::enterLab, enabled = !model.busy, modifier = Modifier.fillMaxWidth()
                ) { Text("Thực nghiệm Android · ${model.uploadMode.label}") }
            }
            Text(
                text = "Đăng nhập máy chủ",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold
            )

            AnimatedVisibility(visible = model.status.isNotEmpty() || model.busy) {
                val container = if (model.isError) {
                    MaterialTheme.colorScheme.errorContainer
                } else {
                    MaterialTheme.colorScheme.primaryContainer
                }
                val content = if (model.isError) {
                    MaterialTheme.colorScheme.onErrorContainer
                } else {
                    MaterialTheme.colorScheme.onPrimaryContainer
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = container,
                    contentColor = content,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (model.status.isNotEmpty()) {
                            Text(
                                text = model.status,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium
                            )
                        }
                        if (model.busy) {
                            LinearProgressIndicator(
                                modifier = Modifier.fillMaxWidth(),
                                color = content,
                                trackColor = content.copy(alpha = 0.2f)
                            )
                        }
                    }
                }
            }

            OutlinedTextField(
                value = model.endpoint,
                onValueChange = { model.endpoint = it },
                modifier = Modifier.fillMaxWidth(),
                enabled = !model.busy,
                label = { Text("Server URL") },
                placeholder = { Text("https://example.com/") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Uri,
                    imeAction = ImeAction.Next
                )
            )

            OutlinedTextField(
                value = model.username,
                onValueChange = { model.username = it },
                modifier = Modifier.fillMaxWidth(),
                enabled = !model.busy,
                label = { Text("Username") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
            )

            OutlinedTextField(
                value = model.password,
                onValueChange = { model.password = it },
                modifier = Modifier.fillMaxWidth(),
                enabled = !model.busy,
                label = { Text("Password") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(onDone = { onSubmit() })
            )

            Spacer(modifier = Modifier.height(2.dp))

            Button(
                onClick = onSubmit,
                enabled = !model.busy && model.password.isNotEmpty(),
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(vertical = 14.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Đăng nhập")
            }
        }
    }
}
