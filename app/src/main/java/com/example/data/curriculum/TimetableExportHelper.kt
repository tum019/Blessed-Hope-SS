package com.example.data.curriculum

import com.example.data.model.CloudTimetableSlot
import java.io.ByteArrayOutputStream
import java.io.OutputStream
import java.util.Locale

object TimetableExportHelper {

    private const val PAGE_WIDTH_PT = 842f // A4 Landscape width in PostScript points
    private const val PAGE_HEIGHT_PT = 595f // A4 Landscape height in PostScript points
    private const val MARGIN_H = 28f
    private const val MARGIN_BOTTOM = 34f

    fun suggestTimetableFileName(classLabel: String, extension: String): String {
        val cleanExt = extension.trim().trimStart('.').lowercase(Locale.ROOT).ifBlank { "pdf" }
        val slug = classLabel
            .trim()
            .replace(Regex("[^A-Za-z0-9]+"), "_")
            .trim('_')
            .ifBlank { "School" }
        return "BHSS_${slug}_Timetable.$cleanExt"
    }

    fun sortTimetableSlots(slots: List<CloudTimetableSlot>): List<CloudTimetableSlot> {
        return slots.sortedWith(
            compareBy<CloudTimetableSlot> {
                it.dayOrder.takeIf { d -> d in 1..7 } ?: UgandaCbcTimetableDraft.dayOrderFor(it.dayOfWeek)
            }
                .thenBy { it.startTime }
                .thenBy { it.grade }
                .thenBy { it.subject }
        )
    }

    fun buildTimetableCsv(slots: List<CloudTimetableSlot>, classLabel: String): String {
        val header = "Class,Day,Start Time,End Time,Period,Type,Subject / Activity,Teacher / Patron,Room / Venue"
        val sorted = sortTimetableSlots(slots)
        if (sorted.isEmpty()) {
            return "$header\n${csvCell(classLabel)},\"\",\"\",\"\",\"\",\"\",\"No periods scheduled yet\",\"\",\"\""
        }
        val rows = sorted.map { slot ->
            listOf(
                slot.grade.ifBlank { classLabel },
                slot.dayOfWeek,
                slot.startTime,
                slot.endTime,
                slot.periodLabel,
                slot.slotType,
                slot.subject,
                slot.teacherName,
                slot.room
            ).joinToString(",") { csvCell(it) }
        }
        return (listOf(header) + rows).joinToString("\n")
    }

    private fun csvCell(raw: String): String {
        val escaped = raw.replace("\"", "\"\"")
        return "\"$escaped\""
    }

    fun writeTimetablePdf(
        slots: List<CloudTimetableSlot>,
        classLabel: String,
        outputStream: OutputStream
    ) {
        val sorted = sortTimetableSlots(slots)
        val includeClassColumn = classLabel.contains("All", ignoreCase = true) ||
            sorted.map { it.grade }.distinct().size > 1
        val contentWidth = PAGE_WIDTH_PT - MARGIN_H * 2f

        val cols = if (includeClassColumn) {
            listOf(
                PdfColumn("Time", 0.13f),
                PdfColumn("Class", 0.11f),
                PdfColumn("Period", 0.15f),
                PdfColumn("Subject / Activity", 0.26f),
                PdfColumn("Teacher / Patron", 0.18f),
                PdfColumn("Venue / Room", 0.17f)
            )
        } else {
            listOf(
                PdfColumn("Time", 0.14f),
                PdfColumn("Period", 0.17f),
                PdfColumn("Subject / Activity", 0.30f),
                PdfColumn("Teacher / Patron", 0.20f),
                PdfColumn("Venue / Room", 0.19f)
            )
        }

        val pageStreams = mutableListOf<StringBuilder>()
        var currentStream = StringBuilder()
        var cursorY = 0f

        fun drawBanner(stream: StringBuilder, isContinuation: Boolean) {
            val bannerHeight = if (isContinuation) 36f else 52f
            fillRect(stream, MARGIN_H, 20f, contentWidth, bannerHeight, 0.106f, 0.212f, 0.365f)
            drawText(
                stream,
                bold = true,
                sizePt = 13.5f,
                r = 1f, g = 1f, b = 1f,
                x = MARGIN_H + 12f,
                baselineFromTop = 37f,
                text = "BLESSED HOPE S.S. NAKASEKE - UGANDA CBC TIMETABLE"
            )
            if (!isContinuation) {
                drawText(
                    stream,
                    bold = false,
                    sizePt = 9.5f,
                    r = 0.86f, g = 0.91f, b = 0.97f,
                    x = MARGIN_H + 12f,
                    baselineFromTop = 55f,
                    text = "Schedule: $classLabel  |  ${sorted.size} Period(s)  |  Mon-Fri (07:45-16:00, NCDC CBC & UACE)"
                )
            }
            cursorY = 20f + bannerHeight + 10f
        }

        fun drawTableHeader(stream: StringBuilder) {
            val h = 20f
            fillRect(stream, MARGIN_H, cursorY, contentWidth, h, 0.169f, 0.298f, 0.494f)
            var x = MARGIN_H
            cols.forEach { col ->
                val w = contentWidth * col.weight
                drawClippedText(
                    stream = stream,
                    bold = true,
                    sizePt = 9f,
                    r = 1f, g = 1f, b = 1f,
                    x = x + 5f,
                    baselineFromTop = cursorY + 13.5f,
                    maxWidthPt = w - 10f,
                    raw = col.title
                )
                x += w
            }
            cursorY += h
        }

        fun startPage(isContinuation: Boolean) {
            if (pageStreams.isNotEmpty() || currentStream.isNotEmpty()) {
                val pageNum = pageStreams.size + 1
                drawText(
                    currentStream,
                    bold = false,
                    sizePt = 8.2f,
                    r = 0.39f, g = 0.45f, b = 0.55f,
                    x = MARGIN_H,
                    baselineFromTop = PAGE_HEIGHT_PT - 14f,
                    text = "BHSS Smart by Blessed Hope SS Nakaseke  |  Uganda CBC School Timetable  |  Page $pageNum"
                )
                pageStreams.add(currentStream)
            }
            currentStream = StringBuilder()
            drawBanner(currentStream, isContinuation)
        }

        drawBanner(currentStream, isContinuation = false)

        if (sorted.isEmpty()) {
            fillRect(currentStream, MARGIN_H, cursorY, contentWidth, 32f, 0.902f, 0.933f, 0.973f)
            drawText(
                currentStream,
                bold = true,
                sizePt = 10.5f,
                r = 0.106f, g = 0.212f, b = 0.365f,
                x = MARGIN_H + 10f,
                baselineFromTop = cursorY + 20f,
                text = "No timetable periods scheduled for $classLabel yet."
            )
        } else {
            val grouped = sorted.groupBy { it.dayOfWeek.ifBlank { "Monday" } }
            grouped.forEach { (day, daySlots) ->
                val daySectionMinHeight = 22f + 20f + 22f
                if (cursorY + daySectionMinHeight > PAGE_HEIGHT_PT - MARGIN_BOTTOM) {
                    startPage(isContinuation = true)
                }

                fillRect(currentStream, MARGIN_H, cursorY, contentWidth, 21f, 0.902f, 0.933f, 0.973f)
                drawText(
                    currentStream,
                    bold = true,
                    sizePt = 10.2f,
                    r = 0.106f, g = 0.212f, b = 0.365f,
                    x = MARGIN_H + 8f,
                    baselineFromTop = cursorY + 14.5f,
                    text = "${day.uppercase(Locale.ROOT)} (${daySlots.size} sessions)"
                )
                cursorY += 21f
                drawTableHeader(currentStream)

                daySlots.forEachIndexed { idx, slot ->
                    val rowHeight = 19f
                    if (cursorY + rowHeight > PAGE_HEIGHT_PT - MARGIN_BOTTOM) {
                        startPage(isContinuation = true)
                        fillRect(currentStream, MARGIN_H, cursorY, contentWidth, 21f, 0.902f, 0.933f, 0.973f)
                        drawText(
                            currentStream,
                            bold = true,
                            sizePt = 10.2f,
                            r = 0.106f, g = 0.212f, b = 0.365f,
                            x = MARGIN_H + 8f,
                            baselineFromTop = cursorY + 14.5f,
                            text = "${day.uppercase(Locale.ROOT)} (continued)"
                        )
                        cursorY += 21f
                        drawTableHeader(currentStream)
                    }

                    val (rBg, gBg, bBg) = when {
                        slot.slotType == "BREAK" || slot.slotType == "LUNCH" -> Triple(0.945f, 0.961f, 0.980f)
                        slot.slotType == "PRACTICAL" -> Triple(1.0f, 0.973f, 0.918f)
                        idx % 2 == 1 -> Triple(0.969f, 0.980f, 0.992f)
                        else -> Triple(1f, 1f, 1f)
                    }
                    fillRect(currentStream, MARGIN_H, cursorY, contentWidth, rowHeight, rBg, gBg, bBg)
                    strokeRect(currentStream, MARGIN_H, cursorY, contentWidth, rowHeight, 0.835f, 0.875f, 0.925f)

                    val values = if (includeClassColumn) {
                        listOf(
                            "${slot.startTime}-${slot.endTime}",
                            slot.grade.ifBlank { classLabel },
                            slot.periodLabel,
                            slot.subject,
                            slot.teacherName.ifBlank { "-" },
                            slot.room.ifBlank { "-" }
                        )
                    } else {
                        listOf(
                            "${slot.startTime}-${slot.endTime}",
                            slot.periodLabel,
                            slot.subject,
                            slot.teacherName.ifBlank { "-" },
                            slot.room.ifBlank { "-" }
                        )
                    }

                    var x = MARGIN_H
                    val subjectColIdx = if (includeClassColumn) 3 else 2
                    cols.forEachIndexed { colIdx, col ->
                        val w = contentWidth * col.weight
                        val isBold = colIdx == 0 || colIdx == subjectColIdx
                        drawClippedText(
                            stream = currentStream,
                            bold = isBold,
                            sizePt = 8.8f,
                            r = 0.118f, g = 0.161f, b = 0.231f,
                            x = x + 5f,
                            baselineFromTop = cursorY + 13f,
                            maxWidthPt = w - 10f,
                            raw = values[colIdx]
                        )
                        x += w
                    }
                    cursorY += rowHeight
                }
                cursorY += 8f
            }
        }

        // Finalize last page footer
        val finalPageNum = pageStreams.size + 1
        drawText(
            currentStream,
            bold = false,
            sizePt = 8.2f,
            r = 0.39f, g = 0.45f, b = 0.55f,
            x = MARGIN_H,
            baselineFromTop = PAGE_HEIGHT_PT - 14f,
            text = "BHSS Smart by Blessed Hope SS Nakaseke  |  Uganda CBC School Timetable  |  Page $finalPageNum"
        )
        pageStreams.add(currentStream)

        val pdfBytes = assemblePdf14Document(pageStreams.map { it.toString() })
        outputStream.write(pdfBytes)
        outputStream.flush()
    }

    private fun fillRect(
        sb: StringBuilder,
        x: Float,
        topY: Float,
        w: Float,
        h: Float,
        r: Float,
        g: Float,
        b: Float
    ) {
        val bottomY = PAGE_HEIGHT_PT - (topY + h)
        sb.append(String.format(Locale.US, "%.3f %.3f %.3f rg %.2f %.2f %.2f %.2f re f\n", r, g, b, x, bottomY, w, h))
    }

    private fun strokeRect(
        sb: StringBuilder,
        x: Float,
        topY: Float,
        w: Float,
        h: Float,
        r: Float,
        g: Float,
        b: Float
    ) {
        val bottomY = PAGE_HEIGHT_PT - (topY + h)
        sb.append(String.format(Locale.US, "0.6 w %.3f %.3f %.3f RG %.2f %.2f %.2f %.2f re S\n", r, g, b, x, bottomY, w, h))
    }

    private fun drawClippedText(
        stream: StringBuilder,
        bold: Boolean,
        sizePt: Float,
        r: Float,
        g: Float,
        b: Float,
        x: Float,
        baselineFromTop: Float,
        maxWidthPt: Float,
        raw: String
    ) {
        val clean = sanitizePdfAscii(raw)
        val maxChars = (maxWidthPt / (sizePt * 0.54f)).toInt().coerceAtLeast(3)
        val clipped = if (clean.length <= maxChars) {
            clean
        } else {
            clean.take((maxChars - 3).coerceAtLeast(1)) + "..."
        }
        drawText(stream, bold, sizePt, r, g, b, x, baselineFromTop, clipped)
    }

    private fun drawText(
        sb: StringBuilder,
        bold: Boolean,
        sizePt: Float,
        r: Float,
        g: Float,
        b: Float,
        x: Float,
        baselineFromTop: Float,
        text: String
    ) {
        val fontRef = if (bold) "/F2" else "/F1"
        val y = PAGE_HEIGHT_PT - baselineFromTop
        val escaped = escapePdfLiteral(sanitizePdfAscii(text))
        sb.append(
            String.format(
                Locale.US,
                "BT %s %.1f Tf %.3f %.3f %.3f rg %.2f %.2f Td (%s) Tj ET\n",
                fontRef, sizePt, r, g, b, x, y, escaped
            )
        )
    }

    private fun sanitizePdfAscii(raw: String): String {
        return raw
            .replace("\u2013", "-")
            .replace("\u2014", "-")
            .replace("\u2022", "|")
            .replace("\u2018", "'")
            .replace("\u2019", "'")
            .replace("\u201C", "\"")
            .replace("\u201D", "\"")
            .replace(Regex("[\\r\\n\\t]+"), " ")
            .map { ch -> if (ch.code in 32..126) ch else ' ' }
            .joinToString("")
            .trim()
    }

    private fun escapePdfLiteral(text: String): String {
        return text
            .replace("\\", "\\\\")
            .replace("(", "\\(")
            .replace(")", "\\)")
    }

    private fun assemblePdf14Document(contentStreams: List<String>): ByteArray {
        val out = ByteArrayOutputStream()
        fun writeAscii(s: String) {
            out.write(s.toByteArray(Charsets.US_ASCII))
        }

        // Object layout:
        // 1 = Catalog
        // 2 = Pages
        // 3 = Regular Font (/Helvetica)
        // 4 = Bold Font (/Helvetica-Bold)
        // For page i (0..N-1):
        //   pageObj = 5 + 2*i
        //   contentObj = 6 + 2*i
        val pageCount = contentStreams.size
        val totalObjects = 4 + pageCount * 2
        val offsets = IntArray(totalObjects + 1)

        // Header + 4-byte binary marker
        writeAscii("%PDF-1.4\n%")
        out.write(byteArrayOf(0xE2.toByte(), 0xE3.toByte(), 0xCF.toByte(), 0xD3.toByte()))
        writeAscii("\n")

        val pageKids = (0 until pageCount).joinToString(" ") { "${5 + it * 2} 0 R" }

        // 1: Catalog
        offsets[1] = out.size()
        writeAscii("1 0 obj\n<< /Type /Catalog /Pages 2 0 R >>\nendobj\n")

        // 2: Pages
        offsets[2] = out.size()
        writeAscii("2 0 obj\n<< /Type /Pages /Kids [ $pageKids ] /Count $pageCount >>\nendobj\n")

        // 3: Helvetica Regular
        offsets[3] = out.size()
        writeAscii("3 0 obj\n<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica /Encoding /WinAnsiEncoding >>\nendobj\n")

        // 4: Helvetica Bold
        offsets[4] = out.size()
        writeAscii("4 0 obj\n<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica-Bold /Encoding /WinAnsiEncoding >>\nendobj\n")

        // Page + Content objects
        for (i in 0 until pageCount) {
            val pageObjId = 5 + i * 2
            val contentObjId = pageObjId + 1
            val streamBytes = contentStreams[i].toByteArray(Charsets.US_ASCII)

            offsets[pageObjId] = out.size()
            writeAscii(
                "$pageObjId 0 obj\n<< /Type /Page /Parent 2 0 R /MediaBox [0 0 842 595] " +
                    "/Resources << /Font << /F1 3 0 R /F2 4 0 R >> >> /Contents $contentObjId 0 R >>\nendobj\n"
            )

            offsets[contentObjId] = out.size()
            writeAscii("$contentObjId 0 obj\n<< /Length ${streamBytes.size} >>\nstream\n")
            out.write(streamBytes)
            writeAscii("\nendstream\nendobj\n")
        }

        // Cross-reference table
        val xrefOffset = out.size()
        writeAscii("xref\n0 ${totalObjects + 1}\n")
        writeAscii("0000000000 65535 f \n")
        for (objId in 1..totalObjects) {
            writeAscii(String.format(Locale.US, "%010d 00000 n \n", offsets[objId]))
        }
        writeAscii("trailer\n<< /Size ${totalObjects + 1} /Root 1 0 R >>\nstartxref\n$xrefOffset\n%%EOF\n")
        return out.toByteArray()
    }

    private data class PdfColumn(
        val title: String,
        val weight: Float
    )
}
