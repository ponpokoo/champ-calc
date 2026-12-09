package com.pokechamp.calc.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pokechamp.calc.domain.engine.MegaItemSync
import com.pokechamp.calc.domain.model.MegaFormLink
import com.pokechamp.calc.domain.model.PokemonSpecies

@Composable
internal fun MegaFormPicker(
    species: PokemonSpecies,
    itemId: String?,
    forms: List<MegaFormLink>,
    onToggleMega: (String?) -> Unit,
    content: @Composable (stateDescription: String, clickLabel: String, onClick: () -> Unit) -> Unit
) {
    var showDialog by remember(species.id, itemId, forms) { mutableStateOf(false) }
    val canChoose = !species.isMega && itemId == null && forms.size > 1
    val nextForm = if (species.isMega) null else MegaItemSync.preferredMegaForm(forms, itemId)
    val stateDescription = if (species.isMega) {
        val formName = forms.firstOrNull { it.megaPokemonId == species.id }?.labelJa ?: species.nameJa
        "メガシンカ中（$formName）"
    } else {
        "通常"
    }
    val clickLabel = when {
        canChoose -> "メガシンカ先を選択"
        species.isMega -> "通常の姿に戻す"
        nextForm != null -> "${nextForm.labelJa}に切り替え"
        else -> "メガシンカに切り替え"
    }
    content(stateDescription, clickLabel) {
        if (canChoose) showDialog = true else onToggleMega(nextForm?.megaPokemonId)
    }
    if (showDialog && canChoose) {
        AlertDialog(
            onDismissRequest = { showDialog = false },
            title = { Text("メガシンカ先を選択") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    forms.forEach { form ->
                        TextButton(
                            onClick = {
                                showDialog = false
                                onToggleMega(form.megaPokemonId)
                            },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        ) {
                            Text(form.labelJa, modifier = Modifier.fillMaxWidth())
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showDialog = false }) { Text("キャンセル") }
            }
        )
    }
}
