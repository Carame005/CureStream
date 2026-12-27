package com.curestream.mobile.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.curestream.mobile.domain.model.MediaItem
import com.curestream.mobile.domain.model.ThemePreference
import com.curestream.mobile.ui.durationLabel
import com.curestream.mobile.ui.itemTypeLabel
import com.curestream.mobile.ui.progressRatio
import com.curestream.mobile.ui.releaseLabel
import com.curestream.mobile.ui.theme.PlaceholderGray
import com.curestream.mobile.ui.theme.PlaceholderText

@Composable
fun CoverImage(
    name: String,
    url: String?,
    authHeader: String,
    modifier: Modifier = Modifier,
    aspect: Float = 2f / 3f,
    applyAspect: Boolean = true,
) {
    val context = LocalContext.current
    var failed by remember(url) { mutableStateOf(false) }
    val sized = if (applyAspect) modifier.aspectRatio(aspect) else modifier
    if (!url.isNullOrBlank() && !failed) {
        AsyncImage(
            model = ImageRequest.Builder(context).data(url).addHeader("Authorization", authHeader).build(),
            contentDescription = name,
            modifier = sized,
            contentScale = ContentScale.Crop,
            onError = { failed = true },
        )
    } else {
        Box(
            modifier = sized.background(PlaceholderGray).padding(8.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(name, color = PlaceholderText, textAlign = TextAlign.Center)
        }
    }
}

@Composable
fun MediaCard(
    item: MediaItem,
    imageUrl: String,
    authHeader: String,
    onClick: () -> Unit,
    wide: Boolean = false,
    modifier: Modifier = Modifier,
    width: Dp? = if (wide) 220.dp else 132.dp,
) {
    val progress = progressRatio(item)
    Column(
        modifier
            .then(if (width != null) Modifier.width(width) else Modifier)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .background(MaterialTheme.colorScheme.surface),
    ) {
        CoverImage(
            name = item.name,
            url = if (item.hasPrimaryImage) imageUrl else null,
            authHeader = authHeader,
            modifier = Modifier.fillMaxWidth(),
            aspect = if (wide) 16f / 9f else 2f / 3f,
        )
        if (progress > 0f) {
            LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
        }
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(item.name, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(
                listOfNotNull(releaseLabel(item), itemTypeLabel(item), if (item.played) "Visto" else null).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
fun MediaCarousel(
    title: String,
    items: List<MediaItem>,
    imageUrl: (MediaItem) -> String,
    authHeader: String,
    onOpen: (MediaItem) -> Unit,
    continueWatching: Boolean = false,
) {
    if (items.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(bottom = 18.dp)) {
        Text(title, style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(horizontal = 16.dp))
        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(items, key = { it.id }) { item ->
                MediaCard(
                    item = item,
                    imageUrl = imageUrl(item),
                    authHeader = authHeader,
                    onClick = { onOpen(item) },
                    wide = continueWatching,
                )
            }
        }
    }
}

@Composable
fun HeroBanner(
    item: MediaItem,
    imageUrl: String?,
    authHeader: String,
    onPlay: (() -> Unit)?,
    onInfo: () -> Unit,
) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(280.dp)
            .padding(horizontal = 16.dp)
            .clip(RoundedCornerShape(20.dp)),
    ) {
        CoverImage(item.name, imageUrl, authHeader, Modifier.fillMaxSize(), applyAspect = false)
        Box(
            Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xCC171521)))),
        )
        Column(
            Modifier.align(Alignment.BottomStart).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(item.name, style = MaterialTheme.typography.headlineLarge, color = Color.White)
            val meta = listOfNotNull(item.year?.toString(), item.officialRating, durationLabel(item.runTimeTicks))
            if (meta.isNotEmpty()) Text(meta.joinToString(" · "), color = Color.White)
            item.overview?.let { Text(it, color = Color.White, maxLines = 3, overflow = TextOverflow.Ellipsis) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (onPlay != null) Button(onClick = onPlay) { Text("Reproducir") }
                Button(onClick = onInfo) { Text("Más información") }
            }
        }
    }
}

@Composable
fun EpisodeCard(
    episode: MediaItem,
    seasonCoverUrl: String?,
    authHeader: String,
    onOpen: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onOpen).padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (seasonCoverUrl != null) {
            CoverImage(episode.name, seasonCoverUrl, authHeader, Modifier.width(96.dp), aspect = 16f / 9f)
        }
        Column(Modifier.weight(1f)) {
            Text(
                listOfNotNull(episode.indexNumber?.toString(), episode.name).joinToString(". "),
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                listOfNotNull(durationLabel(episode.runTimeTicks), if (episode.played) "Visto" else null).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            val progress = progressRatio(episode)
            if (progress > 0f) LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth().padding(top = 6.dp))
        }
    }
}

@Composable
fun SearchBar(value: String, onValue: (String) -> Unit, modifier: Modifier = Modifier) {
    OutlinedTextField(
        value = value,
        onValueChange = onValue,
        modifier = modifier.fillMaxWidth(),
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Buscar") },
        placeholder = { Text("Buscar películas y series") },
        singleLine = true,
    )
}

@Composable
fun ThemeSelector(preference: ThemePreference, onChange: (ThemePreference) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(selected = preference == ThemePreference.Light, onClick = { onChange(ThemePreference.Light) }, label = { Text("Claro") })
        FilterChip(selected = preference == ThemePreference.Dark, onClick = { onChange(ThemePreference.Dark) }, label = { Text("Oscuro") })
        FilterChip(selected = preference == ThemePreference.System, onClick = { onChange(ThemePreference.System) }, label = { Text("Automático") })
    }
}

@Composable
fun EmptyState(message: String, actionLabel: String? = null, onAction: (() -> Unit)? = null) {
    Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Nada que mostrar", style = MaterialTheme.typography.headlineMedium)
        Text(message, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (actionLabel != null && onAction != null) Button(onClick = onAction) { Text(actionLabel) }
    }
}

@Composable
fun LoadingState(label: String = "Cargando...") {
    Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        CircularProgressIndicator()
        Text(label, modifier = Modifier.padding(top = 12.dp))
    }
}

@Composable
fun ErrorState(message: String, onRetry: (() -> Unit)? = null) {
    val connection = message.contains("conectar", true) || message.contains("Jellyfin", true)
    Column(Modifier.fillMaxWidth().padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(if (connection) "Sin conexión" else "No se pudo cargar el contenido", color = MaterialTheme.colorScheme.error)
        Text(message)
        if (onRetry != null) Button(onClick = onRetry) { Text("Reintentar") }
    }
}

@Composable
fun AppHeader(title: String, onProfile: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = MaterialTheme.typography.headlineLarge)
        IconButton(onClick = onProfile) {
            Icon(Icons.Default.Person, contentDescription = "Perfil y configuración")
        }
    }
}

@Composable
fun CureStreamBottomBar(route: String?, onNavigate: (String) -> Unit) {
    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
        val items = listOf(
            Triple("home", "Inicio", Icons.Default.Home),
            Triple("search", "Buscar", Icons.Default.Search),
            Triple("movies", "Películas", Icons.Default.Movie),
            Triple("series", "Series", Icons.Default.Tv),
            Triple("favorites", "Mi lista", Icons.Default.Favorite),
        )
        items.forEach { (path, label, icon) ->
            NavigationBarItem(
                selected = route == path,
                onClick = { onNavigate(path) },
                icon = { Icon(icon, contentDescription = label) },
                label = { Text(label) },
            )
        }
    }
}
