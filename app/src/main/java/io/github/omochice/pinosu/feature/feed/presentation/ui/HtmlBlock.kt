package io.github.omochice.pinosu.feature.feed.presentation.ui

import org.jsoup.Jsoup
import org.jsoup.nodes.Element
import org.jsoup.nodes.Node
import org.jsoup.nodes.TextNode

/**
 * One block of an HTML body, laid out apart from its neighbours
 *
 * @param T Type of the content of its text or table cells, such as HTML or styled text
 */
internal sealed interface HtmlBlock<out T> {

  /** Block at the same place whose text or table cells hold [transform] of their content */
  fun <R> map(transform: (T) -> R): HtmlBlock<R>
}

/** Block of an HTML body that is laid out as text */
internal data class TextBlock<out T>(val content: T, val isHeading: Boolean) : HtmlBlock<T> {
  override fun <R> map(transform: (T) -> R): TextBlock<R> = TextBlock(transform(content), isHeading)
}

/** Block of an HTML body that is laid out as a grid of cells */
internal data class TableBlock<T>(val table: Table<T>) : HtmlBlock<T> {
  override fun <R> map(transform: (T) -> R): TableBlock<R> = TableBlock(table.map(transform))
}

/**
 * Block of an HTML body that is laid out as an image
 *
 * @property url Absolute HTTP(S) URL of the image
 * @property alt Text describing the image, empty when it has none
 */
internal data class ImageBlock(val url: String, val alt: String) : HtmlBlock<Nothing> {
  override fun <R> map(transform: (Nothing) -> R): ImageBlock = this
}

/**
 * Block of an HTML body that is laid out as preformatted text, such as code
 *
 * @property text Plain text with its line breaks and indentation as written, and tabs expanded to
 *   spaces
 */
internal data class PreformattedBlock(val text: String) : HtmlBlock<Nothing> {
  override fun <R> map(transform: (Nothing) -> R): PreformattedBlock = this
}

private const val DIV = "div"
private const val TABLE = "table"
private const val IMAGE = "img"
private const val PRE = "pre"
private const val TAB_WIDTH = 4
private val HEADING_TAGS = setOf("h1", "h2", "h3", "h4", "h5", "h6")
private val BLOCK_TAGS = HEADING_TAGS + setOf("p", "ul", "ol", "dl", "blockquote", PRE, DIV, TABLE)

/**
 * Split HTML into its block-level parts
 *
 * An image outside a table cell becomes a block of its own, which splits the text around it out of
 * the element that held both, at the cost of that element, such as a heading or a link.
 *
 * Inline `code` outside `pre` is handed on as `tt`, because `AnnotatedString.fromHtml` sets only
 * the latter in a monospace font.
 *
 * @return The blocks with text or an image, in document order
 */
internal fun splitHtmlBlocks(html: String): List<HtmlBlock<String>> {
  val document = Jsoup.parseBodyFragment(html)
  document.outputSettings().prettyPrint(false)
  document.select("code").filter { it.closest(PRE) == null }.forEach { it.tagName("tt") }
  return buildList { collectBlocks(document.body(), this) }
}

private fun collectBlocks(parent: Element, blocks: MutableList<HtmlBlock<String>>) {
  val inlineRun = mutableListOf<Node>()
  fun flushInlineRun() {
    if (inlineRun.any { it.hasVisibleText() }) {
      blocks += TextBlock(inlineRun.joinToString("") { it.outerHtml() }, isHeading = false)
    }
    inlineRun.clear()
  }
  parent.childNodes().forEach { node ->
    val holdsImage = node is Element && node.selectFirst(IMAGE) != null
    if (node is Element && (node.normalName() in BLOCK_TAGS || holdsImage)) {
      flushInlineRun()
      addBlock(node, holdsImage, blocks)
    } else {
      inlineRun += node
    }
  }
  flushInlineRun()
}

private fun addBlock(
    element: Element,
    holdsImage: Boolean,
    blocks: MutableList<HtmlBlock<String>>,
) {
  when {
    element.normalName() == IMAGE -> blocks += ImageBlock(element.attr("src"), element.attr("alt"))
    element.normalName() == TABLE -> addTable(element, blocks)
    holdsImage -> collectBlocks(element, blocks)
    element.normalName() == PRE -> addPreformatted(element, blocks)
    element.normalName() == DIV && element.children().any { it.normalName() in BLOCK_TAGS } ->
        collectBlocks(element, blocks)
    element.hasText() ->
        blocks += TextBlock(element.outerHtml(), isHeading = element.normalName() in HEADING_TAGS)
  }
}

/** A table with a single cell is opened like a `div`, because it lays out the page around it. */
private fun addTable(table: Element, blocks: MutableList<HtmlBlock<String>>) {
  val soleCell = soleCellOf(table)
  when {
    soleCell != null -> collectBlocks(soleCell, blocks)
    table.hasText() -> blocks += TableBlock(parseHtmlTable(table))
  }
}

/**
 * Blank lines that `<pre>` is often written with around its text are dropped line by line rather
 * than trimmed off, because trimming would also take the indentation of the first line.
 */
private fun addPreformatted(pre: Element, blocks: MutableList<HtmlBlock<String>>) {
  val lines = pre.wholeText().lines().dropWhile { it.isBlank() }.dropLastWhile { it.isBlank() }
  if (lines.isNotEmpty()) {
    blocks += PreformattedBlock(lines.joinToString("\n") { it.expandTabs() })
  }
}

/**
 * Tabs are expanded here because Android lays out a tab as a fixed 20 pixels, narrower than one
 * character of a monospace font.
 *
 * Stops of four columns are used rather than the eight of browsers, so that indented code fits more
 * of a phone screen.
 */
private fun String.expandTabs(): String = buildString {
  this@expandTabs.forEach { char ->
    if (char == '\t') {
      repeat(TAB_WIDTH - length % TAB_WIDTH) { append(' ') }
    } else {
      append(char)
    }
  }
}

private fun Node.hasVisibleText(): Boolean =
    when (this) {
      is TextNode -> !isBlank
      is Element -> hasText()
      else -> false
    }
