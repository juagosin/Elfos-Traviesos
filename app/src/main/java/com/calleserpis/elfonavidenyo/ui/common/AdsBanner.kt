package com.calleserpis.elfonavidenyo.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.calleserpis.elfonavidenyo.R
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView

/**
 * Banner de AdMob mostrado en la parte inferior de la pantalla.
 * Usado en la parte inferior de cada pantalla, justo encima de la bottom bar.
 */
@Composable
fun ElfBottomBannerAd(
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    AndroidView(
        modifier = modifier,
        factory = {
            AdView(context).apply {
                // Banner estándar (320x50) adaptado al ancho
                setAdSize(AdSize.BANNER)
                adUnitId = context.getString(R.string.admob_banner_id)
                loadAd(AdRequest.Builder().build())
            }
        }
    )
}

