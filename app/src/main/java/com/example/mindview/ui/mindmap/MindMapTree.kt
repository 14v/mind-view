package com.example.mindview.ui.mindmap

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.mindview.R
import com.example.mindview.ui.theme.MindMapBranchColors
import kotlin.math.max

private val MAX_NODE_TEXT_WIDTH = 180.dp
private val NODE_PADDING_HORIZONTAL = 12.dp
private val NODE_PADDING_VERTICAL = 8.dp
private val NODE_CORNER = 10.dp
private val COLUMN_GAP = 56.dp
private val SIBLING_GAP = 14.dp
private val HANDLE_RADIUS = 9.dp
private val CONTENT_MARGIN = 24.dp
private const val MIN_SCALE = 0.3f
/** Below this, node text stops being readable, so a huge map is centred rather than shrunk. */
private const val MIN_FIT_SCALE = 0.5f
private const val MAX_SCALE = 2.5f

/**
 * Draws the map as a colourful left-to-right tree on a pannable, zoomable canvas.
 *
 * Tapping a node selects it; tapping the handle on its right edge folds or unfolds the branch.
 * The canvas centres itself on the current selection when it first appears, which is what makes a
 * node picked in text mode the one you are looking at after switching back here.
 */
@Composable
fun MindMapTree(
    rows: List<MindMapRow>,
    selectedKey: Long?,
    onSelect: (MindMapRow) -> Unit,
    onToggleFold: (MindMapRow) -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()
    val colorScheme = MaterialTheme.colorScheme
    val branchStyle = MaterialTheme.typography.bodyMedium
    val rootStyle = MaterialTheme.typography.titleSmall
    val untitled = stringResource(R.string.mindmap_untitled_node)

    val maxTextWidthPx = with(density) { MAX_NODE_TEXT_WIDTH.roundToPx() }
    val paddingX = with(density) { NODE_PADDING_HORIZONTAL.toPx() }
    val paddingY = with(density) { NODE_PADDING_VERTICAL.toPx() }
    val handleRadius = with(density) { HANDLE_RADIUS.toPx() }
    val cornerPx = with(density) { NODE_CORNER.toPx() }
    val metrics = with(density) { TreeLayoutMetrics(COLUMN_GAP.toPx(), SIBLING_GAP.toPx()) }
    val marginPx = with(density) { CONTENT_MARGIN.toPx() }

    val labels: Map<Long, TextLayoutResult> = remember(rows, branchStyle, rootStyle, maxTextWidthPx) {
        rows.associate { row ->
            row.node.key to textMeasurer.measure(
                text = AnnotatedString(row.node.text.ifBlank { untitled }),
                style = if (row.depth == 0) rootStyle else branchStyle,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                constraints = Constraints(maxWidth = maxTextWidthPx),
            )
        }
    }

    val layout = remember(labels, metrics) {
        layoutMindMapTree(rows, metrics) { row ->
            val label = labels.getValue(row.node.key)
            NodeSize(
                width = label.size.width + paddingX * 2,
                height = label.size.height + paddingY * 2,
            )
        }
    }

    var viewport by remember { mutableStateOf(IntSize.Zero) }
    var scale by remember { mutableFloatStateOf(1f) }
    var pan by remember { mutableStateOf(Offset.Zero) }
    var centred by remember { mutableStateOf(false) }

    // This composable is created fresh on every switch back into tree mode, so centring once on
    // first layout lands the view on whatever the user selected elsewhere — the root by default.
    LaunchedEffect(viewport, layout) {
        if (centred || viewport == IntSize.Zero || layout.boxes.isEmpty()) return@LaunchedEffect
        // Open showing the whole map when it can be shown legibly; otherwise stay at a readable
        // zoom and centre on the selection instead.
        scale = fitScale(layout, viewport, marginPx)
        val target = layout.boxFor(selectedKey) ?: layout.boxes.first()
        val focus = Offset(target.x + target.width / 2, target.centerY)
        pan = clampPan(
            pan = Offset(
                viewport.width / 2f - focus.x * scale,
                viewport.height / 2f - focus.y * scale,
            ),
            scale = scale,
            layout = layout,
            viewport = viewport,
            margin = marginPx,
        )
        centred = true
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .clipToBounds()
            .onSizeChanged { viewport = it }
            .pointerInput(layout) {
                detectTransformGestures { centroid, drag, zoom, _ ->
                    val next = (scale * zoom).coerceIn(MIN_SCALE, MAX_SCALE)
                    val applied = next / scale
                    scale = next
                    // Keep the point under the fingers fixed while zooming.
                    pan = clampPan(
                        pan = centroid - (centroid - pan) * applied + drag,
                        scale = scale,
                        layout = layout,
                        viewport = viewport,
                        margin = marginPx,
                    )
                }
            }
            .pointerInput(layout, scale) {
                detectTapGestures { tap ->
                    val point = (tap - pan) / scale
                    val handled = layout.boxes.firstOrNull { box ->
                        box.row.node.hasChildren &&
                            (point - Offset(box.right, box.centerY)).getDistance() <= handleRadius * 2
                    }
                    when {
                        handled != null -> onToggleFold(handled.row)
                        else -> layout.boxAt(point.x, point.y)?.let { onSelect(it.row) }
                    }
                }
            },
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            withTransform({
                translate(pan.x, pan.y)
                scale(scale, scale, pivot = Offset.Zero)
            }) {
                layout.edges.forEach { edge ->
                    drawEdge(edge, branchColor(edge.branch, colorScheme.primary), density.density)
                }
                layout.boxes.forEach { box ->
                    drawNode(
                        box = box,
                        label = labels.getValue(box.row.node.key),
                        color = branchColor(box.branch, colorScheme.primary),
                        surface = colorScheme.surface,
                        onSurface = colorScheme.onSurface,
                        isSelected = box.row.node.key == selectedKey,
                        cornerPx = cornerPx,
                        paddingX = paddingX,
                        paddingY = paddingY,
                        handleRadius = handleRadius,
                        density = density.density,
                    )
                }
            }
        }
    }
}

/** The zoom at which the whole map fits, never magnifying and never shrinking past legibility. */
private fun fitScale(layout: MindMapTreeLayout, viewport: IntSize, margin: Float): Float {
    if (layout.width <= 0f || layout.height <= 0f) return 1f
    val horizontal = (viewport.width - margin * 2) / layout.width
    val vertical = (viewport.height - margin * 2) / layout.height
    return minOf(1f, horizontal, vertical).coerceAtLeast(MIN_FIT_SCALE)
}

/**
 * Keeps the map in view: centred on the axis where it is smaller than the viewport, and otherwise
 * held so an edge never drifts further than [margin] inside it. Without this, centring on a deep
 * node would push the rest of the map off screen and leave most of the canvas empty.
 */
private fun clampPan(
    pan: Offset,
    scale: Float,
    layout: MindMapTreeLayout,
    viewport: IntSize,
    margin: Float,
): Offset {
    fun axis(offset: Float, contentLength: Float, viewportLength: Float): Float {
        val scaled = contentLength * scale
        return if (scaled + margin * 2 <= viewportLength) {
            (viewportLength - scaled) / 2
        } else {
            offset.coerceIn(viewportLength - scaled - margin, margin)
        }
    }
    return Offset(
        axis(pan.x, layout.width, viewport.width.toFloat()),
        axis(pan.y, layout.height, viewport.height.toFloat()),
    )
}

private fun branchColor(branch: Int, rootColor: Color): Color =
    if (branch == MindMapTreeLayout.ROOT_BRANCH) {
        rootColor
    } else {
        MindMapBranchColors[branch % MindMapBranchColors.size]
    }

private fun DrawScope.drawEdge(edge: TreeEdge, color: Color, density: Float) {
    val controlOffset = max((edge.toX - edge.fromX) / 2f, 1f)
    val path = Path().apply {
        moveTo(edge.fromX, edge.fromY)
        cubicTo(
            edge.fromX + controlOffset, edge.fromY,
            edge.toX - controlOffset, edge.toY,
            edge.toX, edge.toY,
        )
    }
    val width = max(3.5f - edge.depth * 0.6f, 1.4f) * density
    drawPath(path, color.copy(alpha = 0.75f), style = Stroke(width = width))
}

private fun DrawScope.drawNode(
    box: TreeBox,
    label: TextLayoutResult,
    color: Color,
    surface: Color,
    onSurface: Color,
    isSelected: Boolean,
    cornerPx: Float,
    paddingX: Float,
    paddingY: Float,
    handleRadius: Float,
    density: Float,
) {
    val topLeft = Offset(box.x, box.y)
    val size = Size(box.width, box.height)
    val corner = CornerRadius(cornerPx, cornerPx)

    if (isSelected) {
        drawRoundRect(
            color = color.copy(alpha = 0.22f),
            topLeft = topLeft - Offset(4f * density, 4f * density),
            size = Size(size.width + 8f * density, size.height + 8f * density),
            cornerRadius = CornerRadius(cornerPx + 4f * density, cornerPx + 4f * density),
        )
    }
    drawRoundRect(color = color.copy(alpha = 0.14f), topLeft = topLeft, size = size, cornerRadius = corner)
    drawRoundRect(
        color = color,
        topLeft = topLeft,
        size = size,
        cornerRadius = corner,
        style = Stroke(width = (if (isSelected) 2.5f else 1.5f) * density),
    )
    drawText(
        textLayoutResult = label,
        color = onSurface,
        topLeft = Offset(box.x + paddingX, box.y + paddingY),
    )

    if (!box.row.node.hasChildren) return

    val handleCenter = Offset(box.right, box.centerY)
    drawCircle(color = surface, radius = handleRadius, center = handleCenter)
    drawCircle(
        color = color,
        radius = handleRadius,
        center = handleCenter,
        style = Stroke(width = 1.5f * density),
    )
    val arm = handleRadius * 0.45f
    val strokeWidth = 1.6f * density
    drawLine(
        color = color,
        start = handleCenter - Offset(arm, 0f),
        end = handleCenter + Offset(arm, 0f),
        strokeWidth = strokeWidth,
    )
    if (!box.row.isExpanded) {
        drawLine(
            color = color,
            start = handleCenter - Offset(0f, arm),
            end = handleCenter + Offset(0f, arm),
            strokeWidth = strokeWidth,
        )
    }
}
