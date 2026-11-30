package com.example.data.remote

import android.util.Xml
import com.example.data.local.EpgProgramEntity
import org.xmlpull.v1.XmlPullParser
import java.io.BufferedInputStream
import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.zip.GZIPInputStream

object XmltvParser {

    fun parse(sourceId: Long, rawStream: InputStream, maxPrograms: Int = 25000): List<EpgProgramEntity> {
        val buffered = BufferedInputStream(rawStream)
        buffered.mark(4)
        val header = ByteArray(2)
        val read = buffered.read(header)
        buffered.reset()

        val streamToParse: InputStream = if (read == 2 && header[0] == 0x1f.toByte() && header[1] == 0x8b.toByte()) {
            GZIPInputStream(buffered)
        } else {
            buffered
        }

        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(streamToParse, "UTF-8")

        val programs = ArrayList<EpgProgramEntity>(1024)
        var eventType = parser.eventType

        var currentChannel = ""
        var currentStartMs = 0L
        var currentStopMs = 0L
        var currentTitle = ""
        var currentDesc = ""
        var currentCategory = ""
        var inProgramme = false

        val now = System.currentTimeMillis()
        val windowMin = now - 6 * 3600_000L
        val windowMax = now + 48 * 3600_000L

        while (eventType != XmlPullParser.END_DOCUMENT && programs.size < maxPrograms) {
            when (eventType) {
                XmlPullParser.START_TAG -> {
                    when (parser.name.lowercase()) {
                        "programme" -> {
                            inProgramme = true
                            currentChannel = parser.getAttributeValue(null, "channel").orEmpty().trim()
                            currentStartMs = parseXmltvTime(parser.getAttributeValue(null, "start"))
                            currentStopMs = parseXmltvTime(parser.getAttributeValue(null, "stop"))
                            currentTitle = ""
                            currentDesc = ""
                            currentCategory = ""
                        }
                        "title" -> if (inProgramme) {
                            currentTitle = parser.nextText().trim()
                        }
                        "desc" -> if (inProgramme) {
                            currentDesc = parser.nextText().trim()
                        }
                        "category" -> if (inProgramme && currentCategory.isBlank()) {
                            currentCategory = parser.nextText().trim()
                        }
                    }
                }

                XmlPullParser.END_TAG -> {
                    if (parser.name.equals("programme", ignoreCase = true) && inProgramme) {
                        inProgramme = false
                        if (currentChannel.isNotBlank() &&
                            currentTitle.isNotBlank() &&
                            currentStartMs > 0L &&
                            currentStopMs > currentStartMs &&
                            currentStopMs >= windowMin &&
                            currentStartMs <= windowMax
                        ) {
                            programs.add(
                                EpgProgramEntity(
                                    sourceId = sourceId,
                                    channelEpgId = currentChannel,
                                    title = currentTitle,
                                    description = currentDesc,
                                    category = currentCategory,
                                    startEpochMs = currentStartMs,
                                    endEpochMs = currentStopMs
                                )
                            )
                        }
                    }
                }
            }
            eventType = parser.next()
        }

        return programs
    }

    private fun parseXmltvTime(raw: String?): Long {
        if (raw.isNullOrBlank()) return 0L
        val cleaned = raw.trim()
        val formats = listOf(
            "yyyyMMddHHmmss Z",
            "yyyyMMddHHmmssZ",
            "yyyyMMddHHmmss"
        )
        for (pattern in formats) {
            try {
                val sdf = SimpleDateFormat(pattern, Locale.US).apply {
                    if (!pattern.contains("Z")) {
                        timeZone = TimeZone.getTimeZone("UTC")
                    }
                }
                val date = sdf.parse(cleaned)
                if (date != null) return date.time
            } catch (_: Exception) {
                // try next
            }
        }
        return 0L
    }
}
