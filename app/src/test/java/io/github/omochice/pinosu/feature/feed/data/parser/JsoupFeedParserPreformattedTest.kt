package io.github.omochice.pinosu.feature.feed.data.parser

import kotlin.test.Test
import kotlin.test.assertEquals

class JsoupFeedParserPreformattedTest {

  private val parser = JsoupFeedParser()

  @Test
  fun `RSS content encoded in CDATA keeps the line breaks and indentation of preformatted text`() {
    val body = rssBodyOf("<content:encoded><![CDATA[$PRE]]></content:encoded>")

    assertEquals(PRE, body)
  }

  @Test
  fun `RSS description written as escaped HTML keeps the line breaks and indentation of preformatted text`() {
    val body = rssBodyOf("<description>${escapeXml(PRE)}</description>")

    assertEquals(PRE, body)
  }

  @Test
  fun `RSS content encoded written as markup keeps the line breaks and indentation of preformatted text`() {
    val body = rssBodyOf("<content:encoded>$PRE</content:encoded>")

    assertEquals(PRE, body)
  }

  @Test
  fun `Atom html content keeps the line breaks and indentation of preformatted text`() {
    val body = atomBodyOf("""<content type="html">${escapeXml(PRE)}</content>""")

    assertEquals(PRE, body)
  }

  @Test
  fun `Atom xhtml content keeps the line breaks and indentation of preformatted text`() {
    val body =
        atomBodyOf(
            """<content type="xhtml"><div xmlns="http://www.w3.org/1999/xhtml">$PRE</div></content>"""
        )

    assertEquals("<div>$PRE</div>", body)
  }

  @Test
  fun `a line break right after the opening pre tag is dropped as HTML does`() {
    val body = rssBodyOf("<content:encoded><![CDATA[<pre>\n  first\n</pre>]]></content:encoded>")

    assertEquals("<pre>  first\n</pre>", body)
  }

  private fun rssBodyOf(itemContent: String): String? =
      bodyOf(
          """<rss version="2.0" xmlns:content="http://purl.org/rss/1.0/modules/content/">""" +
              "<channel><title>T</title><item>$itemContent</item></channel></rss>"
      )

  private fun atomBodyOf(entryContent: String): String? =
      bodyOf(
          """<feed xmlns="http://www.w3.org/2005/Atom"><entry><id>1</id>$entryContent</entry></feed>"""
      )

  private fun bodyOf(xml: String): String? {
    val feed = parser.parse(xml.byteInputStream(), FEED_URL).getOrThrow()
    return feed.items.single().contentHtml
  }

  private fun escapeXml(html: String): String =
      html.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")

  companion object {
    private const val FEED_URL = "https://example.com/feed.xml"

    private val CODE =
        listOf(
                "#include &lt;windows.h&gt;",
                "int main(void) {",
                "    if (1) {",
                "\treturn 0;",
                "    }",
                "}",
            )
            .joinToString("\n")

    private val PRE = "<pre><code>$CODE</code></pre>"
  }
}
