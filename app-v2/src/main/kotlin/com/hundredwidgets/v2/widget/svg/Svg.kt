package com.hundredwidgets.v2.widget.svg

import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.util.Xml
import androidx.core.graphics.PathParser
import androidx.core.graphics.toColorInt
import androidx.core.graphics.withSave
import java.io.StringReader
import kotlin.math.max
import kotlin.math.min
import org.xmlpull.v1.XmlPullParser

/*
 * A small SVG renderer for the widget templates (tools/v2/make_widget_templates.py). It covers
 * exactly what the 50 motion widgets use: g, rect, circle, ellipse, path, text, clipPath,
 * linear/radial gradients and one Gaussian blur, with transforms and opacity. Widgets draw
 * their face with it at the real widget size, so every widget is crisp on any launcher grid.
 */

/** One parsed template. Parse once per process; drawing never mutates it. */
class SvgDocument internal constructor(
    val width: Float,
    val height: Float,
    internal val root: SvgGroup,
    internal val clips: Map<String, List<SvgShape>>,
    internal val gradients: Map<String, SvgGradient>,
    internal val blurs: Map<String, Float>,
)

internal sealed class SvgNode(val attrs: Map<String, String>) {
    val id: String? get() = attrs["id"]
}

internal class SvgGroup(attrs: Map<String, String>) : SvgNode(attrs) {
    val children = mutableListOf<SvgNode>()
}

internal class SvgShape(val tag: String, attrs: Map<String, String>) : SvgNode(attrs) {
    /** In the template's own units; built once. */
    val path: Path by lazy { buildPath() }

    private fun buildPath(): Path = when (tag) {
        "rect" -> Path().apply {
            val x = num("x")
            val y = num("y")
            val w = num("width")
            val h = num("height")
            var rx = attrs["rx"]?.toFloatOrNull()
            var ry = attrs["ry"]?.toFloatOrNull()
            if (rx == null) rx = ry ?: 0f
            if (ry == null) ry = rx
            addRoundRect(RectF(x, y, x + w, y + h), min(rx, w / 2), min(ry, h / 2), Path.Direction.CW)
        }
        "circle" -> Path().apply { addCircle(num("cx"), num("cy"), num("r"), Path.Direction.CW) }
        "ellipse" -> Path().apply {
            val cx = num("cx")
            val cy = num("cy")
            val rx = num("rx")
            val ry = num("ry")
            addOval(RectF(cx - rx, cy - ry, cx + rx, cy + ry), Path.Direction.CW)
        }
        "line" -> Path().apply {
            moveTo(num("x1"), num("y1"))
            lineTo(num("x2"), num("y2"))
        }
        else -> attrs["d"]?.let { runCatching { PathParser.createPathFromPathData(it) }.getOrNull() } ?: Path()
    }

    private fun num(name: String): Float = attrs[name]?.toFloatOrNull() ?: 0f
}

internal class SvgText(attrs: Map<String, String>, val text: String) : SvgNode(attrs)

internal class SvgGradient(
    val linear: Boolean,
    val attrs: Map<String, String>,
    val offsets: FloatArray,
    val colors: IntArray,
)

/**
 * What a widget changes in its template before drawing, by element `id`. Transforms are applied
 * after the element's own, in template units.
 */
data class SvgOverrides(
    val texts: Map<String, String> = emptyMap(),
    val hidden: Set<String> = emptySet(),
    val transforms: Map<String, Matrix> = emptyMap(),
    val fills: Map<String, Int> = emptyMap(),
    val opacity: Map<String, Float> = emptyMap(),
    val dashOffsets: Map<String, Float> = emptyMap(),
    /** Applied before the element's own transform, in its parent's units (orbits around a point). */
    val pre: Map<String, Matrix> = emptyMap(),
    /** Replaces a path's `d` (a progress arc, a smile). */
    val paths: Map<String, String> = emptyMap(),
    /** Replaces a gradient's stop colours, by gradient id. */
    val gradients: Map<String, IntArray> = emptyMap(),
    /** When set, only these elements (and what they contain) are drawn: used for loop frames. */
    val only: Set<String>? = null,
)

/** Sets a Paint's typeface for an SVG font-family, weight and size (in template units). */
fun interface SvgFonts {
    fun apply(paint: Paint, family: String, weight: Int, italic: Boolean, size: Float)
}

object SvgParser {

    fun parse(xml: String): SvgDocument {
        val p = Xml.newPullParser()
        p.setInput(StringReader(xml))
        val clips = HashMap<String, MutableList<SvgShape>>()
        val gradients = HashMap<String, SvgGradient>()
        val blurs = HashMap<String, Float>()
        val stack = ArrayDeque<SvgGroup>()
        var root: SvgGroup? = null
        var width = 0f
        var height = 0f
        var clipTarget: MutableList<SvgShape>? = null
        var gradAttrs: Map<String, String>? = null
        var gradLinear = true
        val stops = mutableListOf<Pair<Float, Int>>()
        var filterId: String? = null
        var textAttrs: Map<String, String>? = null
        val text = StringBuilder()

        var event = p.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    val a = HashMap<String, String>(p.attributeCount)
                    for (i in 0 until p.attributeCount) a[p.getAttributeName(i)] = p.getAttributeValue(i)
                    when (val tag = p.name) {
                        "svg" -> {
                            val box = a["viewBox"]?.trim()?.split(Regex("[\\s,]+"))?.mapNotNull { it.toFloatOrNull() }
                            width = box?.getOrNull(2) ?: a["width"]?.toFloatOrNull() ?: 0f
                            height = box?.getOrNull(3) ?: a["height"]?.toFloatOrNull() ?: 0f
                            root = SvgGroup(a).also { stack.addLast(it) }
                        }
                        "g" -> SvgGroup(a).also { stack.last().children += it; stack.addLast(it) }
                        "clipPath" -> clipTarget = mutableListOf<SvgShape>().also { clips[a["id"].orEmpty()] = it }
                        "rect", "circle", "ellipse", "path", "line" -> {
                            val shape = SvgShape(tag, a)
                            when {
                                clipTarget != null -> clipTarget.add(shape)
                                gradAttrs == null && filterId == null -> stack.last().children += shape
                            }
                        }
                        "linearGradient", "radialGradient" -> {
                            gradAttrs = a
                            gradLinear = tag == "linearGradient"
                            stops.clear()
                        }
                        "stop" -> {
                            val offset = a["offset"]?.let { if (it.endsWith("%")) it.dropLast(1).toFloat() / 100f else it.toFloat() } ?: 0f
                            val alpha = a["stop-opacity"]?.toFloatOrNull() ?: 1f
                            stops += offset to withAlpha(parseColor(a["stop-color"]) ?: Color.BLACK, alpha)
                        }
                        "filter" -> filterId = a["id"]
                        "feGaussianBlur" -> filterId?.let { id -> a["stdDeviation"]?.toFloatOrNull()?.let { blurs[id] = it } }
                        "text" -> {
                            textAttrs = a
                            text.clear()
                        }
                    }
                }
                XmlPullParser.TEXT -> if (textAttrs != null) text.append(p.text)
                XmlPullParser.END_TAG -> when (p.name) {
                    "svg", "g" -> stack.removeLast()
                    "clipPath" -> clipTarget = null
                    "filter" -> filterId = null
                    "linearGradient", "radialGradient" -> {
                        gradAttrs?.get("id")?.let { id ->
                            gradients[id] = SvgGradient(gradLinear, gradAttrs!!, stops.map { it.first }.toFloatArray(), stops.map { it.second }.toIntArray())
                        }
                        gradAttrs = null
                    }
                    "text" -> {
                        textAttrs?.let { stack.last().children += SvgText(it, text.toString().trim()) }
                        textAttrs = null
                    }
                }
            }
            event = p.next()
        }
        return SvgDocument(width, height, requireNotNull(root) { "no <svg>" }, clips, gradients, blurs)
    }
}

/** Draws a document onto a canvas already scaled to template units. */
class SvgRenderer(
    private val doc: SvgDocument,
    private val fonts: SvgFonts,
    private val overrides: SvgOverrides = SvgOverrides(),
) {
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG)
    private val clearOutside = Paint(Paint.ANTI_ALIAS_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT) }

    fun draw(canvas: Canvas) = drawNode(canvas, doc.root, Style(), overrides.only == null)

    private fun drawNode(canvas: Canvas, node: SvgNode, parent: Style, visible: Boolean) {
        val id = node.id
        if (id != null && id in overrides.hidden) return
        val shown = visible || (id != null && overrides.only?.contains(id) == true)
        // In "only" mode, invisible branches still matter if a wanted element is inside them.
        if (!shown && (node !is SvgGroup || !containsWanted(node))) return

        val style = parent.with(node.attrs)
        val opacity = (node.attrs["opacity"]?.toFloatOrNull() ?: 1f) * (id?.let { overrides.opacity[it] } ?: 1f)
        val clip = node.attrs["clip-path"]?.let(::urlId)?.let { doc.clips[it] }
        canvas.withSave { drawTransformed(canvas, node, style, opacity, clip, shown, id) }
    }

    private fun drawTransformed(canvas: Canvas, node: SvgNode, style: Style, opacity: Float, clip: List<SvgShape>?, shown: Boolean, id: String?) {
        id?.let { overrides.pre[it] }?.let { canvas.concat(it) }
        node.attrs["transform"]?.let { canvas.concat(parseTransform(it)) }
        id?.let { overrides.transforms[it] }?.let { canvas.concat(it) }

        val layered = node is SvgGroup && (opacity < 1f || clip != null) || (node !is SvgGroup && clip != null)
        if (layered) canvas.saveLayerAlpha(null, (opacity.coerceIn(0f, 1f) * 255).toInt())
        when (node) {
            is SvgGroup -> node.children.forEach { drawNode(canvas, it, style, shown) }
            is SvgShape -> if (shown) drawShape(canvas, node, style, if (layered) 1f else opacity)
            is SvgText -> if (shown) drawText(canvas, node, style, opacity)
        }
        if (layered && clip != null) {
            // Antialiased clip: clear everything outside the clip shapes (Canvas.clipPath is aliased).
            val outside = Path()
            clip.forEach { shape ->
                val p = Path(shape.path)
                shape.attrs["transform"]?.let { p.transform(parseTransform(it)) }
                outside.addPath(p)
            }
            outside.fillType = Path.FillType.INVERSE_WINDING
            canvas.drawPath(outside, clearOutside)
        }
    }

    private fun containsWanted(group: SvgGroup): Boolean = group.children.any { child ->
        (child.id != null && overrides.only?.contains(child.id) == true) || (child is SvgGroup && containsWanted(child))
    }

    private fun drawShape(canvas: Canvas, shape: SvgShape, style: Style, opacity: Float) {
        val path = shape.id?.let { overrides.paths[it] }
            ?.let { d -> runCatching { PathParser.createPathFromPathData(d) }.getOrNull() } ?: shape.path
        val blur = (shape.attrs["filter"] ?: style.filter)?.let(::urlId)?.let { doc.blurs[it] }
        val mask = blur?.let { BlurMaskFilter(max(0.1f, (it - 0.5f) / 0.57735f), BlurMaskFilter.Blur.NORMAL) }
        val fillColor = shape.id?.let { overrides.fills[it] }
        if (style.fill != "none") {
            fill.reset()
            fill.isAntiAlias = true
            fill.style = Paint.Style.FILL
            fill.maskFilter = mask
            if (fillColor == null && style.fill.startsWith("url(")) {
                fill.shader = shader(urlId(style.fill), path)
                fill.alpha = (255 * style.fillOpacity * opacity).toInt()
            } else {
                fill.color = withAlpha(fillColor ?: parseColor(style.fill) ?: Color.BLACK, style.fillOpacity * opacity)
            }
            canvas.drawPath(path, fill)
        }
        if (style.stroke != "none") {
            stroke.reset()
            stroke.isAntiAlias = true
            stroke.style = Paint.Style.STROKE
            stroke.maskFilter = mask
            stroke.strokeWidth = style.strokeWidth
            stroke.strokeCap = when (style.lineCap) { "round" -> Paint.Cap.ROUND; "square" -> Paint.Cap.SQUARE; else -> Paint.Cap.BUTT }
            stroke.strokeJoin = when (style.lineJoin) { "round" -> Paint.Join.ROUND; "bevel" -> Paint.Join.BEVEL; else -> Paint.Join.MITER }
            style.dashArray?.let { stroke.pathEffect = DashPathEffect(it, shape.id?.let { id -> overrides.dashOffsets[id] } ?: style.dashOffset) }
            if (style.stroke.startsWith("url(")) {
                stroke.shader = shader(urlId(style.stroke), path)
                stroke.alpha = (255 * style.strokeOpacity * opacity).toInt()
            } else {
                stroke.color = withAlpha(parseColor(style.stroke) ?: Color.BLACK, style.strokeOpacity * opacity)
            }
            canvas.drawPath(path, stroke)
        }
    }

    private fun drawText(canvas: Canvas, node: SvgText, style: Style, opacity: Float) {
        val content = node.id?.let { overrides.texts[it] } ?: node.text
        if (content.isEmpty()) return
        text.reset()
        text.isAntiAlias = true
        text.isSubpixelText = true
        fonts.apply(text, style.fontFamily, style.fontWeight, style.italic, style.fontSize)
        text.textSize = style.fontSize
        if (style.letterSpacing != 0f) text.letterSpacing = style.letterSpacing / style.fontSize
        text.textAlign = when (style.anchor) { "middle" -> Paint.Align.CENTER; "end" -> Paint.Align.RIGHT; else -> Paint.Align.LEFT }
        val color = node.id?.let { overrides.fills[it] } ?: parseColor(style.fill) ?: Color.BLACK
        text.color = withAlpha(color, style.fillOpacity * opacity)
        val x = node.attrs["x"]?.toFloatOrNull() ?: 0f
        val y = node.attrs["y"]?.toFloatOrNull() ?: 0f
        canvas.drawText(content, x, y, text)
    }

    private fun shader(id: String, path: Path): Shader? {
        val g = doc.gradients[id] ?: return null
        val userSpace = g.attrs["gradientUnits"] == "userSpaceOnUse"
        val box = RectF().also { path.computeBounds(it, true) }
        fun x(name: String, default: Float): Float {
            val v = g.attrs[name]?.let { if (it.endsWith("%")) it.dropLast(1).toFloat() / 100f else it.toFloatOrNull() } ?: default
            return if (userSpace) v else box.left + v * box.width()
        }
        fun y(name: String, default: Float): Float {
            val v = g.attrs[name]?.let { if (it.endsWith("%")) it.dropLast(1).toFloat() / 100f else it.toFloatOrNull() } ?: default
            return if (userSpace) v else box.top + v * box.height()
        }
        val colors = overrides.gradients[id] ?: g.colors
        if (colors.size < 2) return null
        val offsets = if (colors.size == g.offsets.size) g.offsets else FloatArray(colors.size) { it / (colors.size - 1f) }
        return if (g.linear) {
            LinearGradient(x("x1", 0f), y("y1", 0f), x("x2", 1f), y("y2", 0f), colors, offsets, Shader.TileMode.CLAMP)
        } else {
            val r = (g.attrs["r"]?.let { if (it.endsWith("%")) it.dropLast(1).toFloat() / 100f else it.toFloatOrNull() } ?: 0.5f)
                .let { if (userSpace) it else it * max(box.width(), box.height()) }
            RadialGradient(x("cx", 0.5f), y("cy", 0.5f), max(r, 0.01f), colors, offsets, Shader.TileMode.CLAMP)
        }
    }

    /** Presentation attributes, inherited down the tree like CSS. */
    private data class Style(
        val fill: String = "#000000",
        val fillOpacity: Float = 1f,
        val stroke: String = "none",
        val strokeOpacity: Float = 1f,
        val strokeWidth: Float = 1f,
        val lineCap: String = "butt",
        val lineJoin: String = "miter",
        val dashArray: FloatArray? = null,
        val dashOffset: Float = 0f,
        val fontFamily: String = "Inter",
        val fontSize: Float = 16f,
        val fontWeight: Int = 400,
        val italic: Boolean = false,
        val anchor: String = "start",
        val letterSpacing: Float = 0f,
        /** A group's filter, applied to each shape inside it (the aurora's blur). */
        val filter: String? = null,
    ) {
        fun with(a: Map<String, String>): Style {
            if (a.isEmpty()) return this
            return copy(
                fill = a["fill"] ?: fill,
                fillOpacity = a["fill-opacity"]?.toFloatOrNull() ?: fillOpacity,
                stroke = a["stroke"] ?: stroke,
                strokeOpacity = a["stroke-opacity"]?.toFloatOrNull() ?: strokeOpacity,
                strokeWidth = a["stroke-width"]?.toFloatOrNull() ?: strokeWidth,
                lineCap = a["stroke-linecap"] ?: lineCap,
                lineJoin = a["stroke-linejoin"] ?: lineJoin,
                dashArray = a["stroke-dasharray"]?.let { d ->
                    d.split(Regex("[\\s,]+")).mapNotNull { it.toFloatOrNull() }.takeIf { it.isNotEmpty() }
                        ?.let { if (it.size % 2 == 1) it + it else it }?.toFloatArray()
                } ?: dashArray,
                dashOffset = a["stroke-dashoffset"]?.toFloatOrNull() ?: dashOffset,
                fontFamily = a["font-family"]?.substringBefore(',')?.trim('\'', '"', ' ') ?: fontFamily,
                fontSize = a["font-size"]?.removeSuffix("px")?.toFloatOrNull() ?: fontSize,
                fontWeight = a["font-weight"]?.let { if (it == "bold") 700 else it.toIntOrNull() } ?: fontWeight,
                italic = a["font-style"]?.let { it == "italic" } ?: italic,
                anchor = a["text-anchor"] ?: anchor,
                letterSpacing = a["letter-spacing"]?.removeSuffix("px")?.toFloatOrNull() ?: letterSpacing,
                filter = a["filter"] ?: filter,
            )
        }
    }
}

internal fun urlId(value: String): String = value.substringAfter("#").substringBefore(")")

internal fun withAlpha(color: Int, alpha: Float): Int =
    (color and 0x00FFFFFF) or ((Color.alpha(color) * alpha.coerceIn(0f, 1f)).toInt() shl 24)

internal fun parseColor(value: String?): Int? {
    val v = value?.trim() ?: return null
    if (v == "none" || v.startsWith("url(")) return null
    if (v.length == 4 && v.startsWith("#")) {
        val r = v[1]
        val g = v[2]
        val b = v[3]
        return "#$r$r$g$g$b$b".toColorInt()
    }
    return runCatching { v.toColorInt() }.getOrNull()
}

private val transformPart = Regex("(matrix|translate|scale|rotate|skewX|skewY)\\s*\\(([^)]*)\\)")

/** `matrix(...)`, `translate(...)`, `scale(...)`, `rotate(a [cx cy])`, in order, as one matrix. */
fun parseTransform(value: String): Matrix {
    val m = Matrix()
    transformPart.findAll(value).forEach { match ->
        val n = match.groupValues[2].trim().split(Regex("[\\s,]+")).mapNotNull { it.toFloatOrNull() }
        val step = Matrix()
        when (match.groupValues[1]) {
            "matrix" -> if (n.size == 6) step.setValues(floatArrayOf(n[0], n[2], n[4], n[1], n[3], n[5], 0f, 0f, 1f))
            "translate" -> step.setTranslate(n.getOrElse(0) { 0f }, n.getOrElse(1) { 0f })
            "scale" -> step.setScale(n.getOrElse(0) { 1f }, n.getOrElse(1) { n.getOrElse(0) { 1f } })
            "rotate" -> if (n.size >= 3) step.setRotate(n[0], n[1], n[2]) else step.setRotate(n.getOrElse(0) { 0f })
            "skewX" -> step.setSkew(kotlin.math.tan(Math.toRadians(n.getOrElse(0) { 0f }.toDouble())).toFloat(), 0f)
            "skewY" -> step.setSkew(0f, kotlin.math.tan(Math.toRadians(n.getOrElse(0) { 0f }.toDouble())).toFloat())
        }
        m.preConcat(step)
    }
    return m
}
