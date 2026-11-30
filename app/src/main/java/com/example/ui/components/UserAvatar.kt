package com.example.ui.components

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.InputSurface
import com.example.ui.theme.StageEmerald
import com.example.ui.theme.StageIndigo
import com.example.ui.theme.StageIndigoTint
import com.example.ui.theme.TextHint
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.VelvetSurface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun rememberDecodedDataUriImage(source: String?): ImageBitmap? {
    val clean = source?.trim().orEmpty()
    val isDataUri = clean.startsWith("data:image/")
    val decoded by produceState<ImageBitmap?>(initialValue = null, key1 = clean) {
        value = if (!isDataUri) {
            null
        } else {
            withContext(Dispatchers.IO) {
                runCatching {
                    val commaIdx = clean.indexOf(',')
                    if (commaIdx <= 0) return@runCatching null
                    val b64 = clean.substring(commaIdx + 1)
                    val bytes = Base64.decode(b64, Base64.DEFAULT)
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                }.getOrNull()
            }
        }
    }
    return decoded
}

@Composable
fun TheaterRemoteOrDataImage(
    source: String,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop
) {
    val clean = source.trim()
    if (clean.startsWith("data:image/")) {
        val bitmap = rememberDecodedDataUriImage(clean)
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = contentDescription,
                contentScale = contentScale,
                modifier = modifier
            )
        } else {
            Box(modifier = modifier.background(InputSurface))
        }
    } else {
        AsyncImage(
            model = clean,
            contentDescription = contentDescription,
            contentScale = contentScale,
            modifier = modifier
        )
    }
}

@Composable
fun UserAvatar(
    name: String,
    photoUrl: String?,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    accentFallback: Boolean = false,
    showOnlineDot: Boolean = false,
    online: Boolean = false,
    dotBorderColor: Color = VelvetSurface
) {
    val cleanPhoto = photoUrl?.trim().orEmpty()
    val initial = (name.trim().firstOrNull() ?: '?').uppercaseChar().toString()
    val dotSize = when {
        size >= 60.dp -> 14.dp
        size >= 44.dp -> 11.dp
        else -> 9.dp
    }

    Box(modifier = modifier.size(size)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .background(if (accentFallback) StageIndigoTint else InputSurface)
                .border(
                    width = 1.dp,
                    color = if (accentFallback) StageIndigo.copy(alpha = 0.45f) else HairlineBorder,
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            if (cleanPhoto.isNotEmpty()) {
                TheaterRemoteOrDataImage(
                    source = cleanPhoto,
                    contentDescription = stringResource(R.string.cd_app_emblem),
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
            } else {
                Text(
                    text = initial,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = (size.value * 0.38f).sp,
                        fontWeight = FontWeight.SemiBold,
                        color = TextPrimary
                    )
                )
            }
        }

        if (showOnlineDot) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = 1.dp, y = 1.dp)
                    .size(dotSize)
                    .clip(CircleShape)
                    .background(if (online) StageEmerald else TextHint)
                    .border(2.dp, dotBorderColor, CircleShape)
            )
        }
    }
}
