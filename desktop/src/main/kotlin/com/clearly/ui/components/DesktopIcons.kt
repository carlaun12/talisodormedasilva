package com.clearly.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.loadImageBitmap
import androidx.compose.ui.res.loadXmlImageVector
import androidx.compose.ui.res.useResource
import org.xml.sax.InputSource
import java.io.StringReader

@Composable
internal fun rememberIconPainter(icon: ClearlyIcon): Painter {
    val density = LocalDensity.current
    val vector = remember(icon, density) {
        val xml = useResource("drawable/${icon.resourceName}.xml") { stream ->
            stream.bufferedReader().use { it.readText() }
        }
        // Compose Desktop's XML vector parser accepts hex colors only, while the shared Android
        // drawables reference @android:color/white. Resolve that reference in memory so the same
        // resource files can be reused without modifying the Android resource directory.
        val normalizedXml = xml.replace("@android:color/white", "#FFFFFFFF")
        loadXmlImageVector(InputSource(StringReader(normalizedXml)), density)
    }
    return rememberVectorPainter(vector)
}

@Composable
internal fun rememberSantanderPainter(): Painter {
    val bitmap = remember {
        useResource("drawable-nodpi/card_santander.png") { stream ->
            loadImageBitmap(stream)
        }
    }
    return remember(bitmap) { BitmapPainter(bitmap) }
}
