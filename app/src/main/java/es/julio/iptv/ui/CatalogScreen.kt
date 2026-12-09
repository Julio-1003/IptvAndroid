package es.julio.iptv.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import es.julio.iptv.R
import es.julio.iptv.data.Channel
import es.julio.iptv.data.ChannelFilter
import es.julio.iptv.data.PlaylistException
import es.julio.iptv.data.flagEmoji

private val FavoriteColor = Color(0xFFFFC107)

@Composable
fun CatalogScreen(viewModel: CatalogViewModel, listState: LazyListState) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val query by viewModel.query.collectAsStateWithLifecycle()
    val sourceUrl by viewModel.sourceUrl.collectAsStateWithLifecycle()
    var showSourceDialog by rememberSaveable { mutableStateOf(false) }
    var showCountrySheet by rememberSaveable { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        Header(
            count = state.visible.size,
            isLoading = state.isLoading,
            onRefresh = { viewModel.refresh(force = true) },
            onChangeSource = { showSourceDialog = true },
        )
        SearchField(query = query, onQueryChange = viewModel::onQueryChange)
        FilterRow(
            state = state,
            onFilterChange = viewModel::onFilterChange,
            onOpenCountries = { showCountrySheet = true },
            onClearCountry = { viewModel.onCountryChange(null) },
        )

        if (state.isLoading && state.hasData) {
            LinearProgressIndicator(Modifier.fillMaxWidth())
        }
        val error = state.error
        if (state.hasData && error != null) {
            StaleBanner(error = error, onRetry = { viewModel.refresh(force = true) })
        }

        Box(Modifier.weight(1f).fillMaxWidth()) {
            when {
                !state.hasData && error != null && !state.isLoading -> CenteredMessage(
                    text = stringResource(R.string.err_list_title, playlistErrorText(error)),
                    action = stringResource(R.string.action_retry),
                    onAction = { viewModel.refresh(force = true) },
                )

                !state.hasData -> CenteredLoading()

                state.visible.isEmpty() -> CenteredMessage(text = emptyText(state))

                else -> LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
                    items(state.visible, key = { it.id }) { channel ->
                        ChannelRow(
                            channel = channel,
                            isFavorite = channel.id in state.favorites,
                            onOpen = { viewModel.openChannel(channel) },
                            onToggleFavorite = { viewModel.toggleFavorite(channel.id) },
                        )
                    }
                }
            }
        }
    }

    if (showCountrySheet) {
        CountrySheet(
            countries = state.countries,
            selected = state.country,
            totalCount = state.totalCount,
            onSelect = viewModel::onCountryChange,
            onDismiss = { showCountrySheet = false },
        )
    }

    if (showSourceDialog) {
        SourceDialog(
            current = sourceUrl,
            onDismiss = { showSourceDialog = false },
            onSave = {
                showSourceDialog = false
                viewModel.changeSource(it)
            },
        )
    }
}

@Composable
private fun Header(count: Int, isLoading: Boolean, onRefresh: () -> Unit, onChangeSource: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.catalog_title, count),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.weight(1f),
        )
        val refreshLabel = stringResource(R.string.action_refresh)
        TextButton(
            onClick = onRefresh,
            enabled = !isLoading,
            modifier = Modifier.semantics { contentDescription = refreshLabel },
        ) {
            Text("↻", style = MaterialTheme.typography.titleLarge, modifier = Modifier.clearAndSetSemantics { })
        }
        TextButton(onClick = onChangeSource) {
            Text(stringResource(R.string.action_change_source))
        }
    }
}

@Composable
private fun SearchField(query: String, onQueryChange: (String) -> Unit) {
    val focusManager = LocalFocusManager.current
    val clearLabel = stringResource(R.string.search_clear)
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        singleLine = true,
        label = { Text(stringResource(R.string.search_label)) },
        trailingIcon = if (query.isNotEmpty()) {
            {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .clickable(role = Role.Button) { onQueryChange("") }
                        .semantics { contentDescription = clearLabel },
                    contentAlignment = Alignment.Center,
                ) {
                    Text("✕", modifier = Modifier.clearAndSetSemantics { })
                }
            }
        } else {
            null
        },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
    )
}

@Composable
private fun FilterRow(
    state: CatalogUiState,
    onFilterChange: (ChannelFilter) -> Unit,
    onOpenCountries: () -> Unit,
    onClearCountry: () -> Unit,
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (state.countries.isNotEmpty()) {
            item(key = "country") {
                CountryChip(country = state.country, onOpen = onOpenCountries, onClear = onClearCountry)
            }
            item(key = "divider") {
                Box(
                    Modifier
                        .width(1.dp)
                        .height(24.dp)
                        .background(MaterialTheme.colorScheme.outlineVariant),
                )
            }
        }
        item(key = "all") {
            FilterChip(
                selected = state.filter == ChannelFilter.All,
                onClick = { onFilterChange(ChannelFilter.All) },
                label = { Text(stringResource(R.string.filter_all)) },
            )
        }
        item(key = "fav") {
            FilterChip(
                selected = state.filter == ChannelFilter.Favorites,
                onClick = { onFilterChange(ChannelFilter.Favorites) },
                label = { Text("★ " + stringResource(R.string.filter_favorites)) },
            )
        }
        if (state.hasUngrouped) {
            item(key = "none") {
                FilterChip(
                    selected = state.filter == ChannelFilter.Ungrouped,
                    onClick = { onFilterChange(ChannelFilter.Ungrouped) },
                    label = { Text(stringResource(R.string.filter_ungrouped)) },
                )
            }
        }
        items(state.groups, key = { "group:$it" }) { group ->
            val filter = ChannelFilter.Group(group)
            FilterChip(
                selected = state.filter == filter,
                onClick = { onFilterChange(filter) },
                label = { Text(group) },
            )
        }
    }
}

/** Chip del filtro de país: abre el selector; con un país elegido, ✕ lo quita. */
@Composable
private fun CountryChip(country: String?, onOpen: () -> Unit, onClear: () -> Unit) {
    val clearLabel = stringResource(R.string.country_clear)
    FilterChip(
        selected = country != null,
        onClick = onOpen,
        label = {
            Text(
                if (country == null) {
                    "🌍 " + stringResource(R.string.country_chip_all)
                } else {
                    flagEmoji(country) + " " + countryLabel(country)
                },
            )
        },
        trailingIcon = {
            if (country == null) {
                Text("▾", modifier = Modifier.clearAndSetSemantics { })
            } else {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .clickable(role = Role.Button, onClick = onClear)
                        .semantics { contentDescription = clearLabel },
                    contentAlignment = Alignment.Center,
                ) {
                    Text("✕", modifier = Modifier.clearAndSetSemantics { })
                }
            }
        },
    )
}

/** Banderas de los países de emisión (máx. 3) para la línea secundaria de cada canal. */
private fun countryFlags(countries: List<String>): String = when {
    countries.isEmpty() -> ""
    countries.size <= MAX_FLAGS -> countries.joinToString(" ") { flagEmoji(it) }
    else -> countries.take(MAX_FLAGS).joinToString(" ") { flagEmoji(it) } + " +${countries.size - MAX_FLAGS}"
}

private const val MAX_FLAGS = 3

@Composable
private fun ChannelRow(
    channel: Channel,
    isFavorite: Boolean,
    onOpen: () -> Unit,
    onToggleFavorite: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen)
            .padding(start = 16.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ChannelLogo(channel = channel, modifier = Modifier.size(44.dp))
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(
                text = channel.name,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val groupText = channel.groups.joinToString(" · ").ifEmpty { stringResource(R.string.filter_ungrouped) }
            val flags = countryFlags(channel.countries)
            Text(
                text = if (flags.isEmpty()) groupText else "$flags  ·  $groupText",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        FavoriteToggle(isFavorite = isFavorite, channelName = channel.name, onToggle = onToggleFavorite)
    }
}

@Composable
private fun ChannelLogo(channel: Channel, modifier: Modifier) {
    var logoLoaded by remember(channel.logo) { mutableStateOf(false) }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center,
    ) {
        if (!logoLoaded) {
            Text(
                text = channel.name.firstOrNull()?.uppercase() ?: "?",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (channel.logo != null) {
            AsyncImage(
                model = channel.logo,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                onSuccess = { logoLoaded = true },
                onError = { logoLoaded = false },
                modifier = Modifier.fillMaxSize().padding(2.dp),
            )
        }
    }
}

/** Estrella de favorito accesible: TalkBack anuncia la acción y el estado. */
@Composable
fun FavoriteToggle(
    isFavorite: Boolean,
    channelName: String,
    onToggle: () -> Unit,
    inactiveColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    val label = stringResource(
        if (isFavorite) R.string.favorite_remove else R.string.favorite_add,
        channelName,
    )
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .toggleable(value = isFavorite, role = Role.Checkbox, onValueChange = { onToggle() })
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = if (isFavorite) "★" else "☆",
            style = MaterialTheme.typography.titleLarge,
            color = if (isFavorite) FavoriteColor else inactiveColor,
            modifier = Modifier.clearAndSetSemantics { },
        )
    }
}

@Composable
private fun StaleBanner(error: PlaylistException, onRetry: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.errorContainer)
            .padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.stale_banner, playlistErrorText(error)),
            color = MaterialTheme.colorScheme.onErrorContainer,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.weight(1f),
        )
        TextButton(onClick = onRetry) { Text(stringResource(R.string.action_retry)) }
    }
}

@Composable
private fun CenteredLoading() {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        CircularProgressIndicator()
        Text(stringResource(R.string.loading_playlist), modifier = Modifier.padding(top = 12.dp))
    }
}

@Composable
private fun CenteredMessage(text: String, action: String? = null, onAction: () -> Unit = {}) {
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(text, textAlign = TextAlign.Center)
        if (action != null) {
            Button(onClick = onAction, modifier = Modifier.padding(top = 12.dp)) { Text(action) }
        }
    }
}

@Composable
private fun emptyText(state: CatalogUiState): String = when {
    state.totalCount == 0 -> stringResource(R.string.empty_playlist)
    state.appliedQuery.isNotBlank() -> stringResource(R.string.empty_search, state.appliedQuery)
    state.filter == ChannelFilter.Favorites && state.favorites.isNotEmpty() && state.country != null ->
        stringResource(R.string.empty_favorites_country, countryLabel(state.country))
    state.filter == ChannelFilter.Favorites -> stringResource(R.string.empty_favorites)
    else -> stringResource(R.string.empty_group)
}

@Composable
private fun playlistErrorText(error: PlaylistException): String = when (error.kind) {
    PlaylistException.Kind.NETWORK -> stringResource(R.string.err_list_network)
    PlaylistException.Kind.HTTP -> stringResource(R.string.err_list_http, error.httpCode)
    PlaylistException.Kind.INVALID -> stringResource(R.string.err_list_invalid)
    PlaylistException.Kind.TOO_LARGE -> stringResource(R.string.err_list_too_large)
    PlaylistException.Kind.UNKNOWN -> stringResource(R.string.err_list_unknown)
}

@Composable
private fun SourceDialog(current: String, onDismiss: () -> Unit, onSave: (String?) -> Unit) {
    var text by rememberSaveable { mutableStateOf(current) }
    val trimmed = text.trim()
    val isValid = trimmed.startsWith("http://", ignoreCase = true) || trimmed.startsWith("https://", ignoreCase = true)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.source_dialog_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    singleLine = true,
                    isError = !isValid,
                    label = { Text(stringResource(R.string.source_dialog_hint)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (!isValid) {
                    Text(
                        stringResource(R.string.source_dialog_invalid),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                TextButton(onClick = { onSave(null) }) {
                    Text(stringResource(R.string.source_dialog_default))
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(trimmed) }, enabled = isValid) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}
