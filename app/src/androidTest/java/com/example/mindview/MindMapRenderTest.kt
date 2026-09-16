package com.example.mindview

import android.graphics.Bitmap
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.mindview.domain.model.MindMapNode
import com.example.mindview.domain.model.NodeAddress
import com.example.mindview.ui.mindmap.MindMapRow
import com.example.mindview.ui.mindmap.MindMapScreen
import com.example.mindview.ui.mindmap.MindMapUiState
import com.example.mindview.ui.mindmap.MindMapViewMode
import com.example.mindview.ui.theme.MindViewTheme
import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Renders both view modes, guards against a canvas that silently draws nothing, and writes each
 * one to the app's files dir so the result can be pulled and looked at:
 *
 * `adb exec-out run-as com.example.mindview cat files/tree.png > tree.png`
 */
@RunWith(AndroidJUnit4::class)
class MindMapRenderTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun renderTreeMode() = capture(MindMapViewMode.TREE, "tree.png")

    @Test
    fun renderTextMode() = capture(MindMapViewMode.TEXT, "text.png")

    private fun capture(mode: MindMapViewMode, fileName: String) {
        composeRule.setContent {
            MindViewTheme {
                MindMapScreen(
                    uiState = MindMapUiState(
                        title = "Roadmap.mm",
                        isLoading = false,
                        rows = sampleRows(),
                        selectedKey = 5L,
                        viewMode = mode,
                    ),
                    onBack = {},
                    onNodeSelect = {},
                    onNodeToggle = {},
                    onViewModeSelect = {},
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        composeRule.waitForIdle()

        val bitmap = composeRule.onRoot().captureToImage().asAndroidBitmap()
        val dir = InstrumentationRegistry.getInstrumentation().targetContext.filesDir
        File(dir, fileName).outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }

        assertTrue("$mode drew a blank canvas", bitmap.distinctColorsBelowAppBar() > 20)
    }

    /** Samples the content area; a renderer that drew nothing leaves a near-uniform background. */
    private fun Bitmap.distinctColorsBelowAppBar(): Int {
        val colors = mutableSetOf<Int>()
        var y = APP_BAR_HEIGHT_PX
        while (y < height) {
            var x = 0
            while (x < width) {
                colors += getPixel(x, y)
                x += SAMPLE_STEP
            }
            y += SAMPLE_STEP
        }
        return colors.size
    }

    private companion object {
        const val APP_BAR_HEIGHT_PX = 300
        const val SAMPLE_STEP = 4
    }

    private fun sampleRows(): List<MindMapRow> {
        var offset = 0L
        fun row(text: String, depth: Int, hasChildren: Boolean, expanded: Boolean = true, loading: Boolean = false) =
            MindMapRow(
                node = MindMapNode(
                    id = "ID_${offset}",
                    text = text,
                    hasChildren = hasChildren,
                    isFolded = false,
                    link = null,
                    address = NodeAddress("content://doc", ++offset, offset + 50),
                ),
                depth = depth,
                isExpanded = expanded,
                isLoadingChildren = loading,
            )
        return listOf(
            row("Mind View", 0, true),
            row("Reader", 1, true),
            row("Lazy .mm scanning", 2, true),
            row("Byte offsets per node", 3, false),
            row("One generation per read", 3, false),
            row("SAF access", 2, false),
            row("Renderer", 1, true),
            row("Colourful branches", 2, false),
            row("Foldable limbs", 2, true, expanded = false),
            row("Pan and zoom", 2, false),
            row("Open questions", 1, true, expanded = false),
            row("Later", 1, true, expanded = false, loading = true),
        )
    }
}
