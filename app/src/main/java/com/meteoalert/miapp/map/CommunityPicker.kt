package com.meteoalert.miapp.map

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import com.meteoalert.miapp.R
import com.meteoalert.miapp.data.Communities
import com.meteoalert.miapp.data.Community
import com.meteoalert.miapp.data.Severity
import kotlinx.coroutines.launch
import java.text.Normalizer

/** Búsqueda de comunidades sin acentos ni mayúsculas. Pura y testeable. */
object CommunitySearch {
    private val diacritics = Regex("\\p{InCombiningDiacriticalMarks}+")
    fun norm(s: String): String = Normalizer.normalize(s, Normalizer.Form.NFD).replace(diacritics, "").lowercase().trim()

    /** Comunidades ordenadas por nombre cuyo nombre contiene [query] (vacío = todas). */
    fun filter(query: String, all: List<Community> = Communities.all): List<Community> {
        val q = norm(query)
        return all.filter { q.isEmpty() || norm(it.name).contains(q) }.sortedBy { norm(it.name) }
    }
}

/**
 * Selector de comunidad: píldora «Comunidad: X ▾» que abre una hoja con buscador y los 19 territorios,
 * cada uno con un punto del color de su severidad máxima (gris = sin avisos).
 * @param selectedId null = «Todas» (vista general)
 * @param onSelected id elegido o null para «Todas»
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CommunityPicker(
    selectedId: String?,
    severityByCommunity: Map<String, Severity?>,
    onSelected: (String?) -> Unit,
    modifier: Modifier = Modifier,
    /** true = sin superficie propia (para incrustarlo en una barra de controles). */
    embedded: Boolean = false,
    /** Texto de la opción «sin comunidad» (por defecto «Toda España»). */
    allLabel: String = stringResource(R.string.picker_all),
) {
    var open by remember { mutableStateOf(false) }
    val current = selectedId?.let { Communities.byId(it) }
    val shown = current?.name ?: allLabel
    val inner: @Composable () -> Unit = {
        Row(Modifier.padding(start = 14.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Place, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
            Text(
                shown, Modifier.weight(1f).padding(horizontal = 8.dp), style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            Icon(Icons.Filled.ArrowDropDown, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    val pickerDesc = stringResource(R.string.picker_desc, shown)
    val desc = Modifier.heightIn(min = 48.dp).semantics { contentDescription = pickerDesc }
    if (embedded) {
        Box(modifier.then(desc).clip(RoundedCornerShape(50)).clickable { open = true }, contentAlignment = Alignment.CenterStart) { inner() }
    } else Surface(
        onClick = { open = true },
        modifier = modifier.then(desc),
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
        shadowElevation = 6.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
    ) { inner() }
    if (open) {
        val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val scope = androidx.compose.runtime.rememberCoroutineScope()
        fun pick(id: String?) {
            onSelected(id)
            scope.launch { state.hide() }.invokeOnCompletion { open = false }
        }
        ModalBottomSheet(onDismissRequest = { open = false }, sheetState = state) {
            var query by remember { mutableStateOf("") }
            val clearDesc = stringResource(R.string.picker_clear)
            val list = remember(query) { CommunitySearch.filter(query) }
            androidx.compose.foundation.layout.Column(Modifier.imePadding().navigationBarsPadding()) {
                OutlinedTextField(
                    value = query, onValueChange = { query = it }, singleLine = true,
                    placeholder = { Text(stringResource(R.string.picker_search)) },
                    leadingIcon = { Icon(Icons.Filled.Search, null) },
                    trailingIcon = {
                        if (query.isNotEmpty()) Box(
                            Modifier.size(48.dp).clip(CircleShape).clickable { query = "" }.semantics { contentDescription = clearDesc },
                            contentAlignment = Alignment.Center,
                        ) { Icon(Icons.Filled.Close, null) }
                    },
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                )
                LazyColumn(Modifier.fillMaxWidth()) {
                    if (query.isBlank()) item("all") {
                        PickerRow(allLabel, null, selectedId == null, allRow = true) { pick(null) }
                    }
                    items(list, key = { it.id }) { c ->
                        PickerRow(c.name, severityByCommunity[c.id], selectedId == c.id, hasData = c.id in severityByCommunity) { pick(c.id) }
                    }
                    if (list.isEmpty()) item("none") {
                        Text(stringResource(R.string.picker_none), Modifier.padding(24.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun PickerRow(name: String, severity: Severity?, selected: Boolean, hasData: Boolean = true, allRow: Boolean = false, onClick: () -> Unit) {
    val sevText = severity?.label
    val alertDesc = sevText?.let { stringResource(R.string.picker_alert_desc, it) }.orEmpty()
    val selDesc = if (selected) stringResource(R.string.picker_selected) else ""
    Row(
        Modifier.fillMaxWidth().heightIn(min = 52.dp).clickable(onClick = onClick).padding(horizontal = 20.dp)
            .semantics { contentDescription = name + alertDesc + selDesc },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        val dot = Modifier.size(14.dp).clip(CircleShape)
        when {
            severity != null -> Box(dot.background(Color(severityColor(severity))))
            hasData && !allRow -> Box(dot.border(1.5.dp, MaterialTheme.colorScheme.outline, CircleShape))
            else -> Box(Modifier.size(14.dp))
        }
        Text(name, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (sevText != null) Text(sevText, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (selected) Icon(Icons.Filled.Check, null, tint = MaterialTheme.colorScheme.primary)
    }
}
