package com.bhc.displayboard

import org.jsoup.Jsoup

data class CourtRow(
    val crNo: String,
    val srNo: String,
    val caseNo: String,
    val judge: String,
    val keptBack: String = ""
)

object BhcScraper {
    const val BOARD_URL = "https://bombayhighcourt.gov.in/bhc/displayboard"

    fun fetchBoard(pinnedCourts: Set<String> = emptySet()): List<CourtRow> {
        val doc = Jsoup.connect(BOARD_URL)
            .userAgent("Mozilla/5.0 (Linux; Android 15; Mobile) AppleWebKit/537.36")
            .header("Cache-Control", "no-cache")
            .timeout(15_000)
            .get()

        val rows = mutableListOf<CourtRow>()
        for (tr in doc.select("tr")) {
            val tds = tr.select("td")
            if (tds.size < 4) continue

            val crNo = tds[0].text().trim()
            val srNo = tds[1].text().trim()
            val caseNo = tds[2].text().trim()
            val judge = tds[3].text().trim()
            val keptBack = if (tds.size >= 5) tds[4].text().trim() else ""

            if (crNo.isBlank() || srNo.isBlank() || judge.isBlank()) continue
            if (crNo.startsWith("Cr", ignoreCase = true) || crNo.length > 10) continue

            rows.add(
                CourtRow(
                    crNo = crNo,
                    srNo = srNo,
                    caseNo = caseNo,
                    judge = judge,
                    keptBack = keptBack
                )
            )
        }

        return if (pinnedCourts.isEmpty()) {
            rows
        } else {
            rows.filter { it.crNo.uppercase() in pinnedCourts }
        }
    }
}
