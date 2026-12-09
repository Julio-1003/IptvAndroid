package es.julio.iptv.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import es.julio.iptv.R
import es.julio.iptv.data.CountryCount
import es.julio.iptv.data.INTERNATIONAL
import es.julio.iptv.data.countryDisplayName
import es.julio.iptv.data.flagEmoji
import es.julio.iptv.data.normalizeForSearch
import java.text.Collator
import java.util.Locale

/** Un país preparado para mostrar y buscar (nombre localizado y clave de búsqueda). */
private data class CountryItem(
    val code: String,
    val count: Int,
    val name: String,
    val searchKey: String,
)

/** Nombre visible de un país: «Internacional» para INT y el nombre localizado para el resto. */
@Composable
fun countryLabel(code: String): String =
    if (code == INTERNATIONAL) {
        stringResource(R.string.country_international)
    } else {
        countryDisplayName(code, LocalConfiguration.current.locales[0])
    }

/**
 * Hoja inferior para elegir país: buscador (por nombre en el idioma del móvil, en inglés o
 * por código), sugeridos arriba (tu país y los que más canales tienen) y lista A–Z.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CountrySheet(
    countries: List<CountryCount>,
    selected: String?,
    totalCount: Int,
    onSelect: (String?) -> Unit,
    onDismiss: () -> Unit,
) {
    // Oculta → expandida, sin estado intermedio (equivale a skipPartiallyExpanded).
    val sheetState = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded))
    val locale = LocalConfiguration.current.locales[0]
    val international = stringResource(R.string.country_international)
    var query by rememberSaveable { mutableStateOf("") }

    val items = remember(countries, locale, international) {
        countries.map { (code, count) ->
            val name = if (code == INTERNATIONAL) international else countryDisplayName(code, locale)
            val english = if (code == INTERNATIONAL) "international" else countryDisplayName(code, Locale.ENGLISH)
            CountryItem(code, count, name, normalizeForSearch("$name $english $code"))
        }
    }
    val alphabetical = remember(items, locale) {
        val collator = Collator.getInstance(locale).apply { strength = Collator.PRIMARY }
        items.sortedWith { a, b -> collator.compare(a.name, b.name) }
    }
    val suggested = remember(items, locale) {
        val own = items.firstOrNull { it.code.equals(locale.country, ignoreCase = true) }
        (listOfNotNull(own) + items.filter { it != own }.take(SUGGESTED_COUNT)).distinct()
    }
    val needle = normalizeForSearch(query)
    val results = if (needle.isEmpty()) alphabetical else alphabetical.filter { needle in it.searchKey }

    val choose: (String?) -> Unit = { code ->
        onSelect(code)
        onDismiss()
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Text(
            text = stringResource(R.string.country_sheet_title),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            singleLine = true,
            label = { Text(stringResource(R.string.country_search)) },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
        )
        LazyColumn(Modifier.fillMaxWidth()) {
            if (needle.isEmpty()) {
                item(key = "all") {
                    CountryRow(
                        flag = "🌍",
                        name = stringResource(R.string.country_all),
                        count = totalCount,
                        isSelected = selected == null,
                        onClick = { choose(null) },
                    )
                }
                item(key = "h-suggested") { SectionHeader(stringResource(R.string.country_suggested)) }
                items(suggested, key = { "s-" + it.code }) { item ->
                    CountryRow(flagEmoji(item.code), item.name, item.count, item.code == selected) { choose(item.code) }
                }
                item(key = "h-az") { SectionHeader(stringResource(R.string.country_az)) }
            } else if (results.isEmpty()) {
                item(key = "none") {
                    Text(
                        text = stringResource(R.string.country_none_found, query.trim()),
                        modifier = Modifier.padding(16.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            items(results, key = { "a-" + it.code }) { item ->
                CountryRow(flagEmoji(item.code), item.name, item.count, item.code == selected) { choose(item.code) }
            }
        }
    }
}

@Composable
private fun SectionHeader(text: String) {
    Column {
        HorizontalDivider(Modifier.padding(top = 8.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 16.dp, top = 12.dp, bottom = 4.dp),
        )
    }
}

@Composable
private fun CountryRow(
    flag: String,
    name: String,
    count: Int,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { selected = isSelected }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(flag, style = MaterialTheme.typography.titleLarge)
        Text(
            text = name,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = if (isSelected) FontWeight.Bold else null,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = pluralStringResource(R.plurals.channel_count, count, count),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Box(Modifier.width(20.dp), contentAlignment = Alignment.Center) {
            if (isSelected) Text("✓", color = MaterialTheme.colorScheme.primary)
        }
    }
}

private const val SUGGESTED_COUNT = 6
