package ocorrencias.grupo2.pda.estga.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.launch
import ocorrencias.grupo2.pda.estga.api.PhotoSource
import ocorrencias.grupo2.pda.estga.theme.cor_fundo_feed
import ocorrencias.grupo2.pda.estga.theme.cor_preto
import org.jetbrains.compose.resources.DrawableResource
import pdaocorrencias.app.shared.generated.resources.Res
import pdaocorrencias.app.shared.generated.resources.photo_default_fallback

@Composable
fun IncidentPhotoGallery(
    photoRefs: List<String>,
    photoSource: PhotoSource,
    modifier: Modifier = Modifier,
    singlePhotoHeight: Dp = 230.dp,
    carouselItemWidth: Dp = 300.dp,
    carouselItemHeight: Dp = 220.dp,
    cornerRadius: Dp = 16.dp,
    fallbackDrawable: DrawableResource = Res.drawable.photo_default_fallback,
) {
    if (photoRefs.isEmpty()) return

    var selectedPhotoIndex by remember(photoRefs) { mutableStateOf<Int?>(null) }

    selectedPhotoIndex?.let { initialIndex ->
        PhotoPreviewDialog(
            photoRefs = photoRefs,
            initialIndex = initialIndex.coerceIn(0, photoRefs.lastIndex),
            photoSource = photoSource,
            onDismiss = { selectedPhotoIndex = null },
            fallbackDrawable = fallbackDrawable,
        )
    }

    if (photoRefs.size == 1) {
        Card(
            onClick = { selectedPhotoIndex = 0 },
            modifier = modifier
                .fillMaxWidth()
                .height(singlePhotoHeight),
            shape = RoundedCornerShape(cornerRadius),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        ) {
            RemoteImageComponent(
                ref = photoRefs.first(),
                api = photoSource,
                contentDescription = "Foto da ocorrência",
                contentScale = ContentScale.Crop,
                fallbackDrawable = fallbackDrawable,
            ).Render(Modifier.fillMaxSize())
        }
    } else {
        LazyRow(
            modifier = modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            itemsIndexed(photoRefs) { index, photoRef ->
                Card(
                    onClick = { selectedPhotoIndex = index },
                    modifier = Modifier.size(width = carouselItemWidth, height = carouselItemHeight),
                    shape = RoundedCornerShape(cornerRadius),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        RemoteImageComponent(
                            ref = photoRef,
                            api = photoSource,
                            contentDescription = "Foto ${index + 1} da ocorrência",
                            contentScale = ContentScale.Crop,
                            fallbackDrawable = fallbackDrawable,
                        ).Render(Modifier.fillMaxSize())

                        Surface(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(10.dp),
                            shape = RoundedCornerShape(50),
                            color = Color.Black.copy(alpha = 0.62f),
                        ) {
                            Text(
                                text = "${index + 1}/${photoRefs.size}",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PhotoPreviewDialog(
    photoRefs: List<String>,
    initialIndex: Int,
    photoSource: PhotoSource,
    onDismiss: () -> Unit,
    fallbackDrawable: DrawableResource = Res.drawable.photo_default_fallback,
) {
    if (photoRefs.isEmpty()) return

    val safeInitialIndex = initialIndex.coerceIn(0, photoRefs.lastIndex)
    val pagerState = rememberPagerState(initialPage = safeInitialIndex) { photoRefs.size }
    val coroutineScope = rememberCoroutineScope()

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .padding(horizontal = 20.dp)
                .widthIn(max = 680.dp)
                .fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            color = Color.White,
            shadowElevation = 10.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (photoRefs.size > 1) {
                            "Foto ${pagerState.currentPage + 1} de ${photoRefs.size}"
                        } else {
                            "Foto da ocorrência"
                        },
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = cor_preto,
                    )

                    Surface(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(50))
                            .clickable(onClick = onDismiss),
                        shape = RoundedCornerShape(50),
                        color = cor_fundo_feed,
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Fechar imagem",
                                tint = cor_preto,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(380.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFFF4F5F2)),
                    contentAlignment = Alignment.Center,
                ) {
                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier.fillMaxSize(),
                    ) { page ->
                        RemoteImageComponent(
                            ref = photoRefs[page],
                            api = photoSource,
                            contentDescription = "Foto ${page + 1} da ocorrência",
                            contentScale = ContentScale.Fit,
                            fallbackDrawable = fallbackDrawable,
                        ).Render(Modifier.fillMaxSize())
                    }

                    if (photoRefs.size > 1) {
                        if (pagerState.currentPage > 0) {
                            Surface(
                                modifier = Modifier
                                    .align(Alignment.CenterStart)
                                    .padding(start = 8.dp)
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(50))
                                    .clickable {
                                        coroutineScope.launch {
                                            pagerState.animateScrollToPage(pagerState.currentPage - 1)
                                        }
                                    },
                                shape = RoundedCornerShape(50),
                                color = Color.Black.copy(alpha = 0.55f),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.ChevronLeft,
                                        contentDescription = "Foto anterior",
                                        tint = Color.White,
                                        modifier = Modifier.size(22.dp),
                                    )
                                }
                            }
                        }

                        if (pagerState.currentPage < photoRefs.lastIndex) {
                            Surface(
                                modifier = Modifier
                                    .align(Alignment.CenterEnd)
                                    .padding(end = 8.dp)
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(50))
                                    .clickable {
                                        coroutineScope.launch {
                                            pagerState.animateScrollToPage(pagerState.currentPage + 1)
                                        }
                                    },
                                shape = RoundedCornerShape(50),
                                color = Color.Black.copy(alpha = 0.55f),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.ChevronRight,
                                        contentDescription = "Foto seguinte",
                                        tint = Color.White,
                                        modifier = Modifier.size(22.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
