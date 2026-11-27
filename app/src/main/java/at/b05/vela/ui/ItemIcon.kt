package at.b05.vela.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Cake
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.LocalCafe
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LocalFlorist
import androidx.compose.material.icons.filled.Mail
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Newspaper
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Photo
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.lerp
import at.b05.vela.data.ItemType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import at.b05.vela.data.Apps
import at.b05.vela.data.HomeItem
import at.b05.vela.data.IconMode
import at.b05.vela.data.Images

object Symbols {
    val all: List<Pair<String, ImageVector>> = listOf(
        "tv" to Icons.Filled.Tv,
        "movie" to Icons.Filled.Movie,
        "radio" to Icons.Filled.Radio,
        "music" to Icons.Filled.MusicNote,
        "news" to Icons.Filled.Newspaper,
        "phone" to Icons.Filled.Phone,
        "chat" to Icons.AutoMirrored.Filled.Chat,
        "mail" to Icons.Filled.Mail,
        "person" to Icons.Filled.Person,
        "family" to Icons.Filled.Groups,
        "photo" to Icons.Filled.Photo,
        "camera" to Icons.Filled.CameraAlt,
        "video" to Icons.Filled.Videocam,
        "weather" to Icons.Filled.WbSunny,
        "calendar" to Icons.Filled.Event,
        "book" to Icons.AutoMirrored.Filled.MenuBook,
        "food" to Icons.Filled.Restaurant,
        "shop" to Icons.Filled.ShoppingCart,
        "health" to Icons.Filled.MedicalServices,
        "sport" to Icons.Filled.SportsSoccer,
        "game" to Icons.Filled.SportsEsports,
        "garden" to Icons.Filled.LocalFlorist,
        "pets" to Icons.Filled.Pets,
        "coffee" to Icons.Filled.LocalCafe,
        "heart" to Icons.Filled.Favorite,
        "star" to Icons.Filled.Star,
        "home" to Icons.Filled.Home,
        "cake" to Icons.Filled.Cake,
        "web" to Icons.Filled.Language,
    )

    fun get(key: String): ImageVector = all.firstOrNull { it.first == key }?.second ?: Icons.Filled.Star

    /** Kachelfarben ohne Rot (Rot-Grün-Schwäche). */
    val colors: List<Long> = listOf(
        0xFF1565C0, 0xFF283593, 0xFF00838F, 0xFF00796B, 0xFF2E7D32,
        0xFF6A1B9A, 0xFFEF6C00, 0xFF6D4C41, 0xFF546E7A, 0xFF263238,
    )
}

@Composable
fun SymbolIcon(key: String, color: Color, size: Dp, modifier: Modifier = Modifier) {
    // Leichter Verlauf + Glanz oben, wirkt hochwertiger als eine flache Fläche
    val top = lerp(color, Color.White, 0.22f)
    val bottom = lerp(color, Color.Black, 0.12f)
    Box(
        modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.26f))
            .background(Brush.linearGradient(listOf(top, bottom))),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .matchParentSize()
                .background(Brush.verticalGradient(0f to Color.White.copy(alpha = 0.18f), 0.5f to Color.Transparent))
        )
        Icon(Symbols.get(key), contentDescription = null, tint = Color.White, modifier = Modifier.size(size * 0.58f))
    }
}

@Composable
fun BitmapIcon(bmp: ImageBitmap, size: Dp, rounded: Boolean, modifier: Modifier = Modifier) {
    Image(
        bitmap = bmp,
        contentDescription = null,
        contentScale = if (rounded) ContentScale.Crop else ContentScale.Fit,
        modifier = modifier.size(size).let { if (rounded) it.clip(RoundedCornerShape(size * 0.26f)) else it },
    )
}

/** Akzentfarbe eines Eintrags (für farbige Kacheln): Symbolfarbe, Bildfarbe oder Farbe des App-Symbols. */
@Composable
fun rememberAccent(item: HomeItem): Color? {
    val ctx = LocalContext.current
    val accent by produceState<Int?>(initialValue = null, item.iconMode, item.color, item.imagePath, item.packageName, item.className, item.uri) {
        value = when (item.iconMode) {
            IconMode.SYMBOL -> item.color.toInt()
            IconMode.IMAGE -> withContext(Dispatchers.IO) { Images.load(item.imagePath)?.let { Apps.accentOf(it.asAndroidBitmap()) } }
            IconMode.DEFAULT -> withContext(Dispatchers.IO) { Apps.defaultIcon(ctx, item)?.accent }
        }
    }
    return accent?.let { Color(it) }
}

/** Zeichnet das Symbol eines Eintrags – einheitliches App-Symbol, eingebautes Symbol oder Bild. */
@Composable
fun ItemIcon(item: HomeItem, size: Dp, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    when (item.iconMode) {
        IconMode.SYMBOL -> SymbolIcon(item.symbol, Color(item.color), size, modifier)
        IconMode.IMAGE -> {
            val bmp = remember(item.imagePath) { Images.load(item.imagePath) }
            if (bmp != null) BitmapIcon(bmp, size, rounded = true, modifier = modifier)
            else SymbolIcon("star", Color(item.color), size, modifier)
        }
        IconMode.DEFAULT -> {
            val icon by produceState(
                initialValue = Apps.peekIcon(Apps.iconPackage(ctx, item), if (item.type == ItemType.APP) item.className else ""),
                item.type, item.packageName, item.className, item.uri,
            ) {
                value = withContext(Dispatchers.IO) { Apps.defaultIcon(ctx, item) }
            }
            val img = icon?.image
            if (img != null) BitmapIcon(img, size, rounded = false, modifier = modifier)
            else SymbolIcon("web", Color(item.color), size, modifier)
        }
    }
}
