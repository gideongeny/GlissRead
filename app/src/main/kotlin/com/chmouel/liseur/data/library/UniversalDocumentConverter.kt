package com.chmouel.liseur.data.library

import org.jsoup.Jsoup
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.nio.charset.StandardCharsets
import java.util.UUID
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Unified multi-format document engine inspired by Fourpage & Readest.
 *
 * - Native EPUB: passed through directly.
 * - Native PDF & CBZ: handled natively by dedicated high-performance viewers.
 * - Documents (TXT, Markdown, HTML, DOCX): cleanly converted on-device into
 *   structured EPUB 3 publications with auto-detected chapters and Table of Contents,
 *   allowing highlights, notes, dictionary, spaced repetition, and TTS to work seamlessly.
 */
object UniversalDocumentConverter {

    enum class BookFormat(val extension: String, val badge: String) {
        EPUB("epub", "EPUB"),
        PDF("pdf", "PDF"),
        CBZ("cbz", "CBZ"),
        TXT("txt", "TXT"),
        MARKDOWN("md", "MD"),
        HTML("html", "HTML"),
        DOCX("docx", "DOCX"),
        ;

        val isConvertedToEpub: Boolean
            get() = this == TXT || this == MARKDOWN || this == HTML || this == DOCX
    }

    val supportedExtensions: Set<String> = setOf(
        "epub", "pdf", "cbz", "txt", "md", "markdown", "html", "htm", "xhtml", "docx",
    )

    val supportedMimeTypes: Array<String> = arrayOf(
        "application/epub+zip",
        "application/pdf",
        "application/vnd.comicbook+zip",
        "application/x-cbz",
        "text/plain",
        "text/markdown",
        "text/html",
        "application/xhtml+xml",
        "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
    )

    fun detectFormat(fileName: String?, mimeType: String?): BookFormat? {
        val ext = fileName?.substringAfterLast('.', "")?.lowercase()?.trim().orEmpty()
        when (ext) {
            "epub" -> return BookFormat.EPUB
            "pdf" -> return BookFormat.PDF
            "cbz" -> return BookFormat.CBZ
            "txt" -> return BookFormat.TXT
            "md", "markdown" -> return BookFormat.MARKDOWN
            "html", "htm", "xhtml" -> return BookFormat.HTML
            "docx" -> return BookFormat.DOCX
        }
        return when (mimeType?.lowercase()?.substringBefore(';')?.trim()) {
            "application/epub+zip" -> BookFormat.EPUB
            "application/pdf" -> BookFormat.PDF
            "application/vnd.comicbook+zip", "application/x-cbz" -> BookFormat.CBZ
            "text/plain" -> BookFormat.TXT
            "text/markdown", "text/x-markdown" -> BookFormat.MARKDOWN
            "text/html", "application/xhtml+xml" -> BookFormat.HTML
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document" -> BookFormat.DOCX
            else -> null
        }
    }

    data class Chapter(val title: String, val htmlBody: String)
    data class ParsedDocument(val title: String, val author: String?, val chapters: List<Chapter>)

    /**
     * Converts [input] of [format] into a valid EPUB 3 archive at [outputFile].
     */
    fun convertToEpub(
        format: BookFormat,
        fallbackTitle: String,
        input: InputStream,
        outputFile: File,
    ): ParsedDocument {
        val rawBytes = input.readBytes()
        val cleanTitle = fallbackTitle
            .substringBeforeLast('.')
            .replace('_', ' ')
            .trim()
            .ifBlank { "Untitled Document" }

        val parsed = when (format) {
            BookFormat.TXT -> ParsedDocument(
                title = cleanTitle,
                author = null,
                chapters = parsePlainText(decodeUtf8(rawBytes)),
            )
            BookFormat.MARKDOWN -> parseMarkdown(cleanTitle, decodeUtf8(rawBytes))
            BookFormat.HTML -> parseHtml(cleanTitle, decodeUtf8(rawBytes))
            BookFormat.DOCX -> parseDocx(cleanTitle, rawBytes)
            else -> error("Format $format does not need EPUB conversion")
        }

        val finalChapters = parsed.chapters.ifEmpty {
            listOf(Chapter(parsed.title, "<p>(Empty document)</p>"))
        }
        val normalized = parsed.copy(chapters = finalChapters)
        outputFile.parentFile?.mkdirs()
        writeEpub3Archive(normalized, outputFile)
        return normalized
    }

    private fun decodeUtf8(bytes: ByteArray): String {
        val offset = if (bytes.size >= 3 &&
            bytes[0] == 0xEF.toByte() &&
            bytes[1] == 0xBB.toByte() &&
            bytes[2] == 0xBF.toByte()
        ) 3 else 0
        return String(bytes, offset, bytes.size - offset, StandardCharsets.UTF_8)
            .replace("\r\n", "\n")
            .replace("\r", "\n")
    }

    private val chapterHeadingRegex = Regex(
        """^\s*(chapter|part|book|section|prologue|epilogue)\b.{0,70}$""",
        RegexOption.IGNORE_CASE,
    )

    private fun parsePlainText(text: String): List<Chapter> {
        val chapters = mutableListOf<Pair<String, StringBuilder>>()
        fun currentBuffer(): StringBuilder {
            if (chapters.isEmpty()) chapters += "Beginning" to StringBuilder()
            return chapters.last().second
        }

        for (block in text.split(Regex("""\n\s*\n+"""))) {
            val para = block.trim()
            if (para.isEmpty()) continue
            if (!para.contains('\n') && chapterHeadingRegex.matches(para)) {
                chapters += para to StringBuilder("<h1>${escapeXml(para)}</h1>\n")
            } else {
                val htmlLines = para.lines().joinToString("<br/>") { escapeXml(it.trim()) }
                currentBuffer().append("<p>$htmlLines</p>\n")
            }
        }
        return chapters.map { (title, buf) -> Chapter(title, buf.toString()) }
    }

    private fun parseMarkdown(fallbackTitle: String, md: String): ParsedDocument {
        var docTitle = fallbackTitle
        val chapters = mutableListOf<Pair<String, StringBuilder>>()
        fun currentBuffer(): StringBuilder {
            if (chapters.isEmpty()) chapters += docTitle to StringBuilder()
            return chapters.last().second
        }

        var inCodeBlock = false
        val codeBuf = StringBuilder()
        var inList = false

        fun closeListIfNeeded() {
            if (inList) {
                currentBuffer().append("</ul>\n")
                inList = false
            }
        }

        for (rawLine in md.lines()) {
            val line = rawLine.trimEnd()
            if (line.startsWith("```")) {
                closeListIfNeeded()
                if (!inCodeBlock) {
                    inCodeBlock = true
                    codeBuf.clear()
                } else {
                    inCodeBlock = false
                    currentBuffer().append("<pre><code>${escapeXml(codeBuf.toString())}</code></pre>\n")
                }
                continue
            }
            if (inCodeBlock) {
                codeBuf.append(rawLine).append('\n')
                continue
            }

            when {
                line.startsWith("# ") -> {
                    closeListIfNeeded()
                    val title = line.removePrefix("# ").trim()
                    if (chapters.isEmpty() && docTitle == fallbackTitle) docTitle = title
                    chapters += title to StringBuilder("<h1>${inlineMarkdown(title)}</h1>\n")
                }
                line.startsWith("## ") -> {
                    closeListIfNeeded()
                    val heading = line.removePrefix("## ").trim()
                    chapters += heading to StringBuilder("<h2>${inlineMarkdown(heading)}</h2>\n")
                }
                line.startsWith("### ") -> {
                    closeListIfNeeded()
                    val heading = line.removePrefix("### ").trim()
                    currentBuffer().append("<h3>${inlineMarkdown(heading)}</h3>\n")
                }
                line.startsWith("> ") -> {
                    closeListIfNeeded()
                    currentBuffer().append("<blockquote><p>${inlineMarkdown(line.removePrefix("> ").trim())}</p></blockquote>\n")
                }
                line.startsWith("- ") || line.startsWith("* ") -> {
                    if (!inList) {
                        currentBuffer().append("<ul>\n")
                        inList = true
                    }
                    currentBuffer().append("<li>${inlineMarkdown(line.drop(2).trim())}</li>\n")
                }
                line.isBlank() -> closeListIfNeeded()
                else -> {
                    closeListIfNeeded()
                    currentBuffer().append("<p>${inlineMarkdown(line)}</p>\n")
                }
            }
        }
        closeListIfNeeded()
        return ParsedDocument(
            title = docTitle,
            author = null,
            chapters = chapters.map { (t, b) -> Chapter(t, b.toString()) },
        )
    }

    private fun inlineMarkdown(raw: String): String {
        var escaped = escapeXml(raw)
        escaped = escaped.replace(Regex("""`([^`]+)`""")) { "<code>${it.groupValues[1]}</code>" }
        escaped = escaped.replace(Regex("""\*\*([^*]+)\*\*""")) { "<strong>${it.groupValues[1]}</strong>" }
        escaped = escaped.replace(Regex("""\*([^*]+)\*""")) { "<em>${it.groupValues[1]}</em>" }
        return escaped
    }

    private fun parseHtml(fallbackTitle: String, html: String): ParsedDocument {
        val doc = Jsoup.parse(html)
        doc.outputSettings().syntax(org.jsoup.nodes.Document.OutputSettings.Syntax.xml)
        val title = doc.title().trim().ifBlank { fallbackTitle }
        val body = doc.body()
        body.select("script, style, noscript, iframe").remove()

        val chapters = mutableListOf<Chapter>()
        val headings = body.select("h1, h2")
        if (headings.size >= 2) {
            var currentTitle = title
            var currentHtml = StringBuilder()
            for (child in body.children()) {
                val tag = child.tagName().lowercase()
                if ((tag == "h1" || tag == "h2") && currentHtml.isNotEmpty()) {
                    chapters += Chapter(currentTitle, currentHtml.toString())
                    currentTitle = child.text().trim().ifBlank { "Section ${chapters.size + 1}" }
                    currentHtml = StringBuilder(child.outerHtml())
                } else {
                    if (tag == "h1" || tag == "h2") {
                        currentTitle = child.text().trim().ifBlank { currentTitle }
                    }
                    currentHtml.append(child.outerHtml()).append('\n')
                }
            }
            if (currentHtml.isNotEmpty()) {
                chapters += Chapter(currentTitle, currentHtml.toString())
            }
        } else {
            chapters += Chapter(title, body.html())
        }
        return ParsedDocument(title = title, author = null, chapters = chapters)
    }

    private fun parseDocx(fallbackTitle: String, bytes: ByteArray): ParsedDocument {
        var documentXml: ByteArray? = null
        var coreXml: ByteArray? = null
        ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                when (entry.name) {
                    "word/document.xml" -> documentXml = zis.readBytes()
                    "docProps/core.xml" -> coreXml = zis.readBytes()
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
        val docBytes = documentXml ?: return ParsedDocument(fallbackTitle, null, emptyList())
        var title = fallbackTitle
        var author: String? = null

        coreXml?.let { core ->
            runCatching {
                val parser = XmlPullParserFactory.newInstance().newPullParser()
                parser.setInput(ByteArrayInputStream(core), "UTF-8")
                var event = parser.eventType
                var tag = ""
                while (event != XmlPullParser.END_DOCUMENT) {
                    when (event) {
                        XmlPullParser.START_TAG -> tag = parser.name.substringAfterLast(':')
                        XmlPullParser.TEXT -> {
                            val text = parser.text?.trim().orEmpty()
                            if (text.isNotEmpty()) {
                                if (tag == "title") title = text
                                if (tag == "creator") author = text
                            }
                        }
                        XmlPullParser.END_TAG -> tag = ""
                    }
                    event = parser.next()
                }
            }
        }

        val chapters = mutableListOf<Pair<String, StringBuilder>>()
        fun currentBuffer(): StringBuilder {
            if (chapters.isEmpty()) chapters += title to StringBuilder()
            return chapters.last().second
        }

        val parser = XmlPullParserFactory.newInstance().apply { isNamespaceAware = true }.newPullParser()
        parser.setInput(ByteArrayInputStream(docBytes), "UTF-8")

        var event = parser.eventType
        var inParagraph = false
        var isHeading1 = false
        var isHeading2 = false
        var inRun = false
        var isBold = false
        var isItalic = false
        val paraText = StringBuilder()
        val paraHtml = StringBuilder()

        while (event != XmlPullParser.END_DOCUMENT) {
            val name = parser.name.orEmpty()
            when (event) {
                XmlPullParser.START_TAG -> when (name) {
                    "p" -> {
                        inParagraph = true
                        isHeading1 = false
                        isHeading2 = false
                        paraText.clear()
                        paraHtml.clear()
                    }
                    "pStyle" -> if (inParagraph) {
                        val styleVal = parser.getAttributeValue(null, "val")
                            ?: parser.getAttributeValue("http://schemas.openxmlformats.org/wordprocessingml/2006/main", "val")
                            ?: ""
                        if (styleVal.contains("Heading1", ignoreCase = true) || styleVal == "Title") isHeading1 = true
                        if (styleVal.contains("Heading2", ignoreCase = true)) isHeading2 = true
                    }
                    "r" -> {
                        inRun = true
                        isBold = false
                        isItalic = false
                    }
                    "b" -> if (inRun) isBold = true
                    "i" -> if (inRun) isItalic = true
                    "t" -> if (inRun) {
                        val text = parser.nextText()
                        paraText.append(text)
                        var span = escapeXml(text)
                        if (isBold) span = "<strong>$span</strong>"
                        if (isItalic) span = "<em>$span</em>"
                        paraHtml.append(span)
                    }
                    "br" -> if (inRun) paraHtml.append("<br/>")
                }
                XmlPullParser.END_TAG -> when (name) {
                    "r" -> inRun = false
                    "p" -> if (inParagraph) {
                        inParagraph = false
                        val plain = paraText.toString().trim()
                        if (plain.isNotEmpty()) {
                            when {
                                isHeading1 -> {
                                    chapters += plain to StringBuilder("<h1>$paraHtml</h1>\n")
                                }
                                isHeading2 -> {
                                    chapters += plain to StringBuilder("<h2>$paraHtml</h2>\n")
                                }
                                else -> {
                                    currentBuffer().append("<p>$paraHtml</p>\n")
                                }
                            }
                        }
                    }
                }
            }
            event = parser.next()
        }

        return ParsedDocument(
            title = title,
            author = author,
            chapters = chapters.map { (t, b) -> Chapter(t, b.toString()) },
        )
    }

    private fun writeEpub3Archive(doc: ParsedDocument, outputFile: File) {
        val bookUuid = "urn:uuid:${UUID.randomUUID()}"
        ZipOutputStream(FileOutputStream(outputFile)).use { zos ->
            // 1. mimetype must be first and STORED (uncompressed) per EPUB OCF specification
            val mimeBytes = "application/epub+zip".toByteArray(StandardCharsets.US_ASCII)
            val mimeEntry = ZipEntry("mimetype").apply {
                method = ZipEntry.STORED
                size = mimeBytes.size.toLong()
                compressedSize = mimeBytes.size.toLong()
                crc = CRC32().apply { update(mimeBytes) }.value
            }
            zos.putNextEntry(mimeEntry)
            zos.write(mimeBytes)
            zos.closeEntry()

            // 2. container.xml
            writeTextEntry(
                zos,
                "META-INF/container.xml",
                """<?xml version="1.0" encoding="UTF-8"?>
<container version="1.0" xmlns="urn:oasis:names:tc:opendocument:xmlns:container">
  <rootfiles>
    <rootfile full-path="OEBPS/content.opf" media-type="application/oebps-package+xml"/>
  </rootfiles>
</container>""",
            )

            // 3. styles.css
            writeTextEntry(
                zos,
                "OEBPS/styles.css",
                """body { line-height: 1.6; margin: 1.2em; }
h1, h2, h3 { line-height: 1.25; margin-top: 1.2em; margin-bottom: 0.6em; }
p { margin-top: 0; margin-bottom: 0.85em; }
pre { padding: 0.8em; border-radius: 6px; overflow-x: auto; }
blockquote { margin: 1em 1.2em; padding-left: 0.9em; border-left: 3px solid #64748b; }""",
            )

            // 4. Chapters
            val manifestItems = StringBuilder()
            val spineItems = StringBuilder()
            val navItems = StringBuilder()

            doc.chapters.forEachIndexed { index, chapter ->
                val id = "chap_${(index + 1).toString().padStart(3, '0')}"
                val fileName = "$id.xhtml"
                manifestItems.append("""    <item id="$id" href="$fileName" media-type="application/xhtml+xml"/>""").append('\n')
                spineItems.append("""    <itemref idref="$id"/>""").append('\n')
                navItems.append("""      <li><a href="$fileName">${escapeXml(chapter.title)}</a></li>""").append('\n')

                val xhtml = """<?xml version="1.0" encoding="UTF-8"?>
<!DOCTYPE html>
<html xmlns="http://www.w3.org/1999/xhtml" xml:lang="en">
<head>
  <title>${escapeXml(chapter.title)}</title>
  <link rel="stylesheet" type="text/css" href="styles.css"/>
</head>
<body>
${chapter.htmlBody}
</body>
</html>"""
                writeTextEntry(zos, "OEBPS/$fileName", xhtml)
            }

            // 5. nav.xhtml
            val navXhtml = """<?xml version="1.0" encoding="UTF-8"?>
<!DOCTYPE html>
<html xmlns="http://www.w3.org/1999/xhtml" xmlns:epub="http://www.idpf.org/2007/ops" xml:lang="en">
<head>
  <title>${escapeXml(doc.title)}</title>
</head>
<body>
  <nav epub:type="toc" id="toc">
    <h1>Contents</h1>
    <ol>
$navItems
    </ol>
  </nav>
</body>
</html>"""
            writeTextEntry(zos, "OEBPS/nav.xhtml", navXhtml)

            // 6. content.opf
            val authorTag = doc.author?.let { "<dc:creator>${escapeXml(it)}</dc:creator>" } ?: ""
            val opf = """<?xml version="1.0" encoding="UTF-8"?>
<package xmlns="http://www.idpf.org/2007/opf" version="3.0" unique-identifier="uid">
  <metadata xmlns:dc="http://purl.org/dc/elements/1.1/">
    <dc:identifier id="uid">$bookUuid</dc:identifier>
    <dc:title>${escapeXml(doc.title)}</dc:title>
    $authorTag
    <dc:language>en</dc:language>
  </metadata>
  <manifest>
    <item id="nav" href="nav.xhtml" media-type="application/xhtml+xml" properties="nav"/>
    <item id="css" href="styles.css" media-type="text/css"/>
$manifestItems
  </manifest>
  <spine>
$spineItems
  </spine>
</package>"""
            writeTextEntry(zos, "OEBPS/content.opf", opf)
        }
    }

    private fun writeTextEntry(zos: ZipOutputStream, path: String, content: String) {
        zos.putNextEntry(ZipEntry(path))
        zos.write(content.toByteArray(StandardCharsets.UTF_8))
        zos.closeEntry()
    }

    private fun escapeXml(input: String): String = buildString(input.length) {
        for (ch in input) {
            when (ch) {
                '&' -> append("&amp;")
                '<' -> append("&lt;")
                '>' -> append("&gt;")
                '"' -> append("&quot;")
                '\'' -> append("&apos;")
                else -> append(ch)
            }
        }
    }
}
