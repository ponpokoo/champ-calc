package com.pokechamp.calc.ui.settings

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pokechamp.calc.R
import com.pokechamp.calc.data.local.VoiceSound
import com.pokechamp.calc.ui.components.AppTopHeaderBar
import com.pokechamp.calc.ui.components.edgeToEdgeSystemInsets
import com.pokechamp.calc.ui.theme.ChampUiTokens
import com.pokechamp.calc.ui.theme.ExpressiveMotion

private enum class SettingsSubPage(val titleJa: String) {
    MAIN("設定"),
    APP_LICENSE("アプリ本体のライセンス"),
    OSS_AND_ASSETS("ライブラリ・素材のライセンス")
}

@Composable
fun SettingsScreen(
    state: SettingsUiState,
    onSetDefaultDoubles: (Boolean) -> Unit,
    onSetDynamicColor: (Boolean) -> Unit,
    onSetVoiceSound: (VoiceSound, Boolean) -> Unit,
    onOpenVoiceGuide: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    var currentPage by rememberSaveable { mutableStateOf(SettingsSubPage.MAIN) }
    val supportsDynamicColor = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val systemInsets = edgeToEdgeSystemInsets
    val bottomInset = with(LocalDensity.current) { systemInsets.getBottom(this).toDp() }

    BackHandler(enabled = currentPage != SettingsSubPage.MAIN) {
        currentPage = SettingsSubPage.MAIN
    }

    Column(modifier = modifier.fillMaxSize()) {
        SettingsTopBar(
            title = currentPage.titleJa,
            onBack = {
                if (currentPage != SettingsSubPage.MAIN) {
                    currentPage = SettingsSubPage.MAIN
                } else {
                    onBack()
                }
            }
        )

        AnimatedContent(
            targetState = currentPage,
            transitionSpec = {
                fadeIn(ExpressiveMotion.fastEffects()) togetherWith
                    fadeOut(ExpressiveMotion.fastEffects())
            },
            label = "settingsSubPageTransition",
            modifier = Modifier
                .weight(1f)
                .windowInsetsPadding(systemInsets.only(WindowInsetsSides.Horizontal))
        ) { page ->
            when (page) {
                SettingsSubPage.MAIN -> SettingsMainContent(
                    state = state,
                    supportsDynamicColor = supportsDynamicColor,
                    bottomInset = bottomInset,
                    onSetDefaultDoubles = onSetDefaultDoubles,
                    onSetDynamicColor = onSetDynamicColor,
                    onSetVoiceSound = onSetVoiceSound,
                    onOpenVoiceGuide = onOpenVoiceGuide,
                    onOpenAppLicense = { currentPage = SettingsSubPage.APP_LICENSE },
                    onOpenOssAndAssets = { currentPage = SettingsSubPage.OSS_AND_ASSETS }
                )

                SettingsSubPage.APP_LICENSE -> AppLicenseDetailContent(bottomInset)
                SettingsSubPage.OSS_AND_ASSETS -> OssAndAssetsLicenseContent(bottomInset)
            }
        }
    }
}

@Composable
private fun SettingsTopBar(
    title: String,
    onBack: () -> Unit
) {
    AppTopHeaderBar(
        contentPadding = PaddingValues(horizontal = 6.dp),
        horizontalSpacing = 4.dp
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .clickable(
                    role = Role.Button,
                    onClickLabel = "前の画面に戻る",
                    onClick = onBack
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_arrow_back),
                contentDescription = "戻る",
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(22.dp)
            )
        }

        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun SettingsMainContent(
    state: SettingsUiState,
    supportsDynamicColor: Boolean,
    bottomInset: Dp,
    onSetDefaultDoubles: (Boolean) -> Unit,
    onSetDynamicColor: (Boolean) -> Unit,
    onSetVoiceSound: (VoiceSound, Boolean) -> Unit,
    onOpenVoiceGuide: () -> Unit,
    onOpenAppLicense: () -> Unit,
    onOpenOssAndAssets: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = ChampUiTokens.ListScreenHorizontalPadding,
            top = 10.dp,
            end = ChampUiTokens.ListScreenHorizontalPadding,
            bottom = 14.dp + bottomInset
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SettingsSection(title = "計算設定") {
                SettingsSwitchRow(
                    iconRes = R.drawable.ic_groups,
                    title = "初期ルールをダブルにする",
                    subtitle = "起動時や入力リセット時の初期ルールをダブルバトルにします",
                    checked = state.defaultDoubles,
                    enabled = true,
                    onCheckedChange = onSetDefaultDoubles
                )
            }
        }

        item {
            SettingsSection(title = "表示設定") {
                SettingsSwitchRow(
                    iconRes = R.drawable.ic_palette,
                    title = "ダイナミックカラー",
                    subtitle = if (supportsDynamicColor) {
                        "端末の壁紙に合わせた配色を適用します"
                    } else {
                        "Android 12 以上で利用できます"
                    },
                    checked = if (supportsDynamicColor) state.dynamicColor else false,
                    enabled = supportsDynamicColor,
                    onCheckedChange = onSetDynamicColor
                )
            }
        }

        item {
            SettingsSection(title = "音声入力") {
                VoiceSound.entries.forEachIndexed { index, sound ->
                    if (index > 0) HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                    )
                    val (title, subtitle) = when (sound) {
                        VoiceSound.RESULT -> "計算結果の読み上げ" to "音声入力で確定した撃破判定と確率を読み上げます"
                        VoiceSound.GUIDANCE -> "音声操作の案内" to "再入力や候補の確認を音声で案内します"
                        VoiceSound.READY -> "マイク起動音" to "話し始められるタイミングを音で知らせます"
                    }
                    SettingsSwitchRow(
                        iconRes = R.drawable.ic_mic,
                        title = title,
                        subtitle = subtitle,
                        checked = sound in state.voiceSounds,
                        enabled = true,
                        onCheckedChange = { onSetVoiceSound(sound, it) }
                    )
                }
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                )
                SettingsNavigationRow(
                    iconRes = R.drawable.ic_help_outline,
                    title = "音声入力ガイド",
                    subtitle = "話し方の例・持ち物や特性の指定方法",
                    onClick = onOpenVoiceGuide
                )
            }
        }

        item {
            SettingsSection(title = "アプリ情報") {
                SettingsInfoRow(
                    iconRes = R.drawable.ic_info,
                    title = "バージョン",
                    subtitle = AppLicenseCatalog.APP_NAME,
                    valueText = state.versionInfo.displayText
                )
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                )
                SettingsNavigationRow(
                    iconRes = R.drawable.ic_description,
                    title = "アプリ本体のライセンス",
                    subtitle = AppLicenseCatalog.APP_LICENSE_NAME,
                    onClick = onOpenAppLicense
                )
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                )
                SettingsNavigationRow(
                    iconRes = R.drawable.ic_description,
                    title = "ライブラリ・素材のライセンス",
                    subtitle = "同梱 OSS ライブラリ・スプライト素材・権利表記",
                    onClick = onOpenOssAndAssets
                )
            }
        }
    }
}

@Composable
private fun SettingsSection(
    title: String,
    content: @Composable () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
        Surface(
            shape = ChampUiTokens.CardShape,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = ChampUiTokens.subtleBorder(),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                content()
            }
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    @DrawableRes iconRes: Int,
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                enabled = enabled,
                role = Role.Switch,
                onClick = { onCheckedChange(!checked) }
            )
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            tint = if (enabled) {
                MaterialTheme.colorScheme.onSurfaceVariant
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
            },
            modifier = Modifier.size(22.dp)
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Bold,
                color = if (enabled) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                }
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = null,
            enabled = enabled
        )
    }
}

@Composable
private fun SettingsInfoRow(
    @DrawableRes iconRes: Int,
    title: String,
    subtitle: String,
    valueText: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(22.dp)
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            text = valueText,
            style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun SettingsNavigationRow(
    @DrawableRes iconRes: Int,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                role = Role.Button,
                onClick = onClick
            )
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(22.dp)
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Icon(
            painter = painterResource(R.drawable.ic_chevron_right),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun AppLicenseDetailContent(bottomInset: Dp) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 16.dp + bottomInset),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "${AppLicenseCatalog.APP_NAME} — ${AppLicenseCatalog.APP_LICENSE_NAME}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    SelectionContainer {
                        Text(
                            text = AppLicenseCatalog.APP_LICENSE_TEXT,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = FontFamily.Monospace
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OssAndAssetsLicenseContent(bottomInset: Dp) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 16.dp + bottomInset),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                text = "同梱ライブラリ",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }
        items(AppLicenseCatalog.bundledLibraries) { item ->
            LicenseCreditCard(item = item)
        }

        item {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "同梱素材・アイコン・クレジット",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }
        items(AppLicenseCatalog.bundledAssets) { item ->
            LicenseCreditCard(item = item)
        }

        item {
            Spacer(modifier = Modifier.height(4.dp))
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "権利表記",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = AppLicenseCatalog.UNOFFICIAL_DISCLAIMER_JA,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun LicenseCreditCard(item: LicenseCreditItem) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
            }
            Text(
                text = "${item.licenseName} / ${item.copyrightOrSource}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = item.descriptionJa,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (!item.licenseText.isNullOrBlank()) {
                SelectionContainer {
                    Text(
                        text = item.licenseText,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = FontFamily.Monospace
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
