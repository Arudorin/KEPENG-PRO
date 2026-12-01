package com.arudorin.kepengpro.core.export

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.arudorin.kepengpro.core.money.MoneyFormatter
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Laporan periode dalam bentuk PDF A4 (595 x 842 pt).
 *
 * Halaman 1: ringkasan periode, pola pengeluaran harian, komposisi kategori,
 * dan saldo per akun. Halaman 2 dan seterusnya: daftar seluruh transaksi
 * periode itu, dikelompokkan per tanggal.
 *
 * Semua angka berasal dari data periode yang sedang dilihat di layar Laporan,
 * jadi PDF tidak pernah menampilkan angka yang berbeda dari aplikasi.
 */
data class ReportPdfModel(
    val periodLabel: String,
    val periodStartLabel: String,
    val periodEndLabel: String,
    val totalIncome: Long,
    val totalExpense: Long,
    val netBalance: Long,
    val savingsRatioPercent: Int,
    val avgExpensePerDay: Long,
    val activeDays: Int,
    val elapsedDays: Int,
    val busiestDayLabel: String?,
    val busiestDayAmount: Long,
    val categories: List<CategoryLine>,
    val dailyExpenses: List<DayBar> = emptyList(),
    val balanceTotal: Long = 0L,
    val balances: List<AccountLine> = emptyList(),
    val transactions: List<TransactionLine> = emptyList()
) {
    data class DayBar(val dayOfMonth: Int, val amount: Long)
    data class CategoryLine(val name: String, val amount: Long, val percent: Int)
    data class AccountLine(val name: String, val amount: Long, val includeInTotal: Boolean)

    /** One ledger row. [isIncome] drives the sign and the colour. */
    data class TransactionLine(
        val dateLabel: String,
        val dateEpochDay: Int,
        val title: String,
        val subtitle: String,
        val amount: Long,
        val isIncome: Boolean,
        val isTransfer: Boolean
    )
}

object ReportPdfExporter {

    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN = 40f
    private const val FOOTER_TOP = PAGE_HEIGHT - 46f

    // Aurora Glass palette, so the document matches the app it came from.
    private val navy = Color.parseColor("#0B0E18")
    private val ink = Color.parseColor("#1A1C29")
    private val body = Color.parseColor("#2B2E3D")
    private val grey = Color.parseColor("#6B7A90")
    private val hairline = Color.parseColor("#E2E6EF")
    private val track = Color.parseColor("#EEF1F6")
    private val indigo = Color.parseColor("#6366F1")
    private val indigoDeep = Color.parseColor("#4F46E5")
    private val cyan = Color.parseColor("#0E7490")
    private val mint = Color.parseColor("#0F766E")
    private val rose = Color.parseColor("#B91C1C")
    private val amber = Color.parseColor("#B45309")

    fun export(context: Context, model: ReportPdfModel): File {
        val document = PdfDocument()

        val summaryInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 1).create()
        val summaryPage = document.startPage(summaryInfo)
        drawSummaryPage(summaryPage.canvas, model)
        document.finishPage(summaryPage)

        // Ledger pages, only when there is something to list.
        if (model.transactions.isNotEmpty()) {
            val rowsPerPage = 30
            val chunks = model.transactions
                .sortedWith(compareByDescending<ReportPdfModel.TransactionLine> { it.dateEpochDay }
                    .thenBy { it.title })
                .chunked(rowsPerPage)

            chunks.forEachIndexed { index, rows ->
                val info = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, index + 2).create()
                val page = document.startPage(info)
                drawLedgerPage(page.canvas, model, rows, index + 2, chunks.size + 1)
                document.finishPage(page)
            }
        }

        val dir = File(context.cacheDir, "laporan").apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale("id", "ID")).format(Date())
        val safePeriod = model.periodLabel.replace(Regex("[^A-Za-z0-9]+"), "_").trim('_')
        val file = File(dir, "KEPENG_Laporan_${safePeriod}_$stamp.pdf")
        file.outputStream().use { document.writeTo(it) }
        document.close()
        return file
    }

    // ── Page 1: summary ───────────────────────────────────────────────────────

    private fun drawSummaryPage(canvas: Canvas, model: ReportPdfModel) {
        val label = paint(grey, 8.5f).apply {
            letterSpacing = 0.12f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
        val bodyPaint = paint(body, 10f)
        val bodyBold = paint(ink, 10f).apply { typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL) }

        drawHeader(canvas, model)

        var y = 172f

        // Money summary — three cells on a tinted band.
        canvas.drawRoundRect(
            RectF(MARGIN, y - 26f, PAGE_WIDTH - MARGIN, y + 30f),
            10f, 10f, paint(Color.parseColor("#F4F5FA"), 1f)
        )
        val colW = (PAGE_WIDTH - MARGIN * 2) / 3f
        drawSummaryCell(canvas, "PEMASUKAN", MoneyFormatter.format(model.totalIncome), MARGIN + 12f, y, colW - 12f, mint, bodyBold, label)
        drawSummaryCell(canvas, "PENGELUARAN", MoneyFormatter.format(model.totalExpense), MARGIN + colW, y, colW, rose, bodyBold, label)
        drawSummaryCell(
            canvas, "SISA BERSIH", MoneyFormatter.format(model.netBalance),
            MARGIN + colW * 2, y, colW - 12f, if (model.netBalance < 0) rose else ink, bodyBold, label, alignRight = true
        )

        y += 54f

        // Period stats
        canvas.drawText("RINGKASAN PERIODE", MARGIN, y, label)
        y += 20f
        val stats = listOf(
            "Rata-rata pengeluaran / hari" to MoneyFormatter.format(model.avgExpensePerDay),
            "Hari ada pengeluaran" to "${model.activeDays} dari ${model.elapsedDays} hari",
            "Hari paling boros" to if (model.busiestDayLabel != null) {
                "${model.busiestDayLabel} · ${MoneyFormatter.format(model.busiestDayAmount)}"
            } else "Belum ada pengeluaran",
            "Rasio tabungan" to "${model.savingsRatioPercent}% dari pemasukan"
        )
        stats.forEach { (name, value) ->
            canvas.drawText(name, MARGIN, y, bodyPaint)
            drawRight(canvas, value, PAGE_WIDTH - MARGIN, y, bodyBold)
            y += 17f
        }

        // Daily rhythm
        if (model.dailyExpenses.isNotEmpty()) {
            y += 22f
            canvas.drawText("POLA PENGELUARAN HARIAN", MARGIN, y, label)
            y += 14f
            drawDailyChart(canvas, model.dailyExpenses, y, label)
            y += 128f
        }

        // Category composition
        if (model.categories.isNotEmpty()) {
            y += 10f
            canvas.drawText("KOMPOSISI PENGELUARAN", MARGIN, y, label)
            y += 18f
            val barLeft = MARGIN
            val barRight = PAGE_WIDTH - MARGIN
            model.categories.take(8).forEach { line ->
                canvas.drawText(line.name, barLeft, y, bodyPaint)
                drawRight(canvas, "${line.percent}% · ${MoneyFormatter.format(line.amount)}", barRight, y, bodyBold)
                y += 8f
                canvas.drawRoundRect(RectF(barLeft, y, barRight, y + 6f), 3f, 3f, paint(track, 1f))
                val width = (barRight - barLeft) * (line.percent.coerceIn(0, 100) / 100f)
                if (width > 0f) {
                    canvas.drawRoundRect(RectF(barLeft, y, barLeft + maxOf(width, 3f), y + 6f), 3f, 3f, paint(indigo, 1f))
                }
                y += 20f
            }
        }

        // Balances
        if (model.balances.isNotEmpty() || model.balanceTotal != 0L) {
            y += 10f
            canvas.drawText("SALDO PER AKUN", MARGIN, y, label)
            y += 14f
            canvas.drawLine(MARGIN, y, PAGE_WIDTH - MARGIN, y, paint(hairline, 0.8f))
            y += 20f

            canvas.drawText("Total di semua akun", MARGIN, y, bodyBold)
            drawRight(
                canvas,
                MoneyFormatter.format(model.balanceTotal),
                PAGE_WIDTH - MARGIN,
                y,
                Paint(bodyBold).apply {
                    textSize = 14f
                    color = if (model.balanceTotal < 0) rose else mint
                    typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                }
            )
            y += 20f

            model.balances.forEach { account ->
                if (y > FOOTER_TOP - 10f) return@forEach
                val name = ellipsize(account.name, bodyPaint, PAGE_WIDTH - MARGIN * 2 - 140f)
                canvas.drawText(name, MARGIN, y, bodyPaint)
                if (!account.includeInTotal) {
                    canvas.drawText("tidak dihitung", MARGIN + bodyPaint.measureText(name) + 6f, y, paint(grey, 7.5f))
                }
                drawRight(canvas, MoneyFormatter.format(account.amount), PAGE_WIDTH - MARGIN, y, bodyBold)
                y += 17f
            }
        }

        drawFooter(canvas, page = 1, totalPages = if (model.transactions.isEmpty()) 1 else 1 + (model.transactions.size + 29) / 30)
    }

    // ── Page 2+: transaction ledger ───────────────────────────────────────────

    private fun drawLedgerPage(
        canvas: Canvas,
        model: ReportPdfModel,
        rows: List<ReportPdfModel.TransactionLine>,
        pageNumber: Int,
        totalPages: Int
    ) {
        val label = paint(grey, 8.5f).apply {
            letterSpacing = 0.12f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
        val bodyPaint = paint(body, 9.5f)
        val bodyBold = paint(ink, 9.5f).apply { typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL) }

        // Slimmer header so the ledger gets the page.
        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 92f, paint(navy, 1f))
        canvas.drawRect(0f, 92f, PAGE_WIDTH.toFloat(), 95f, paint(indigo, 1f))
        canvas.drawText("KEPENG", MARGIN, 40f, paint(Color.WHITE, 16f).apply {
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            letterSpacing = 0.18f
        })
        canvas.drawText("Daftar Transaksi", MARGIN, 62f, paint(Color.parseColor("#C7D2FE"), 10f))
        drawRight(canvas, model.periodLabel, PAGE_WIDTH - MARGIN, 40f, paint(Color.WHITE, 11f).apply {
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        })
        drawRight(
            canvas,
            "${model.transactions.size} transaksi · ${MoneyFormatter.format(model.totalExpense)} keluar",
            PAGE_WIDTH - MARGIN, 62f, paint(Color.parseColor("#94A3B8"), 8.5f)
        )

        var y = 122f

        // Column captions
        canvas.drawText("TANGGAL", MARGIN, y, label)
        canvas.drawText("KETERANGAN", MARGIN + 74f, y, label)
        drawRight(canvas, "JUMLAH", PAGE_WIDTH - MARGIN, y, label)
        y += 8f
        canvas.drawLine(MARGIN, y, PAGE_WIDTH - MARGIN, y, paint(hairline, 0.8f))
        y += 18f

        var lastDate: String? = null
        rows.forEach { row ->
            if (row.dateLabel != lastDate) {
                lastDate = row.dateLabel
                y += 4f
                canvas.drawText(row.dateLabel.uppercase(Locale("id", "ID")), MARGIN, y, paint(grey, 8f).apply {
                    letterSpacing = 0.08f
                    typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                })
                y += 15f
            }

            val amountText = buildString {
                if (row.isTransfer) append("")
                else append(if (row.isIncome) "+" else "−")
                append(MoneyFormatter.format(row.amount))
            }
            val amountPaint = Paint(bodyBold).apply {
                textSize = 9.5f
                color = when {
                    row.isTransfer -> indigoDeep
                    row.isIncome -> mint
                    else -> rose
                }
                textAlign = Paint.Align.RIGHT
            }

            val titleWidth = PAGE_WIDTH - MARGIN * 2 - 74f - 130f
            canvas.drawText(
                ellipsize(row.title, bodyBold, titleWidth),
                MARGIN + 74f, y, bodyBold
            )
            canvas.drawText(amountText, PAGE_WIDTH - MARGIN, y, amountPaint)
            y += 12f
            if (row.subtitle.isNotBlank()) {
                canvas.drawText(ellipsize(row.subtitle, bodyPaint, titleWidth), MARGIN + 74f, y, paint(grey, 8f))
            }
            y += 14f
            canvas.drawLine(MARGIN, y - 5f, PAGE_WIDTH - MARGIN, y - 5f, paint(Color.parseColor("#F1F3F8"), 0.6f))
            y += 6f
        }

        drawFooter(canvas, pageNumber, totalPages)
    }

    // ── Shared pieces ─────────────────────────────────────────────────────────

    private fun drawHeader(canvas: Canvas, model: ReportPdfModel) {
        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 132f, paint(navy, 1f))
        canvas.drawRect(0f, 132f, PAGE_WIDTH.toFloat(), 136f, paint(indigo, 1f))

        canvas.drawText("KEPENG", MARGIN, 52f, paint(Color.WHITE, 22f).apply {
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            letterSpacing = 0.18f
        })
        canvas.drawText("Laporan Keuangan", MARGIN, 72f, paint(Color.parseColor("#94A3B8"), 10f))
        canvas.drawText(model.periodLabel, MARGIN, 102f, paint(Color.WHITE, 14f).apply {
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        })

        val printedAt = SimpleDateFormat("d MMM yyyy · HH:mm", Locale("id", "ID")).format(Date())
        drawRight(canvas, "Dicetak $printedAt", PAGE_WIDTH - MARGIN, 72f, paint(Color.parseColor("#94A3B8"), 8.5f))
        drawRight(
            canvas,
            "${model.periodStartLabel} – ${model.periodEndLabel}",
            PAGE_WIDTH - MARGIN, 102f,
            paint(Color.parseColor("#C7D2FE"), 9f)
        )
    }

    private fun drawFooter(canvas: Canvas, page: Int, totalPages: Int) {
        canvas.drawLine(MARGIN, FOOTER_TOP, PAGE_WIDTH - MARGIN, FOOTER_TOP, paint(hairline, 0.8f))
        canvas.drawText(
            "Dibuat otomatis oleh KEPENG · data tersimpan lokal di perangkat",
            MARGIN, FOOTER_TOP + 14f, paint(grey, 8f)
        )
        drawRight(canvas, "Halaman $page dari $totalPages", PAGE_WIDTH - MARGIN, FOOTER_TOP + 14f, paint(grey, 8f))
    }

    private fun drawSummaryCell(
        canvas: Canvas,
        title: String,
        value: String,
        left: Float,
        baseline: Float,
        width: Float,
        valueColor: Int,
        valuePaint: Paint,
        labelPaint: Paint,
        alignRight: Boolean = false
    ) {
        val big = Paint(valuePaint).apply {
            textSize = 15f
            color = valueColor
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        }
        val text = ellipsize(value, big, width - 8f)
        if (alignRight) {
            canvas.drawText(title, left + width - 8f - labelPaint.measureText(title), baseline, labelPaint)
            drawRight(canvas, text, left + width - 8f, baseline + 22f, big)
        } else {
            canvas.drawText(title, left, baseline, labelPaint)
            canvas.drawText(text, left, baseline + 22f, big)
        }
    }

    private fun drawDailyChart(
        canvas: Canvas,
        days: List<ReportPdfModel.DayBar>,
        top: Float,
        labelPaint: Paint
    ) {
        val left = MARGIN
        val right = PAGE_WIDTH - MARGIN
        val baseline = top + 96f
        val maxAmount = maxOf(1L, days.maxOfOrNull { it.amount } ?: 0L)

        canvas.drawLine(left, baseline, right, baseline, paint(hairline, 0.8f))

        val slot = (right - left) / days.size.coerceAtLeast(1)
        val barWidth = (slot * 0.62f).coerceAtLeast(2.5f)
        days.forEachIndexed { index, day ->
            if (day.amount <= 0L) return@forEachIndexed
            val ratio = day.amount.toFloat() / maxAmount.toFloat()
            val height = maxOf(3f, ratio * 88f)
            val x = left + slot * index + (slot - barWidth) / 2f
            val isPeak = day.amount == maxAmount
            canvas.drawRoundRect(
                RectF(x, baseline - height, x + barWidth, baseline),
                barWidth / 2f,
                barWidth / 2f,
                paint(if (isPeak) rose else Color.parseColor("#F0A9A9"), 1f)
            )
        }

        val first = days.first().dayOfMonth
        val last = days.last().dayOfMonth
        val mid = days[days.size / 2].dayOfMonth
        canvas.drawText("$first", left, baseline + 14f, labelPaint)
        canvas.drawText("$mid", (left + right) / 2f - labelPaint.measureText("$mid") / 2f, baseline + 14f, labelPaint)
        drawRight(canvas, "$last", right, baseline + 14f, labelPaint)

        val peak = days.maxByOrNull { it.amount }
        if (peak != null && peak.amount > 0) {
            drawRight(
                canvas,
                "Puncak ${peak.dayOfMonth} · ${MoneyFormatter.format(peak.amount)}",
                right, top + 6f, paint(grey, 8.5f)
            )
        }
    }

    private fun paint(color: Int, size: Float): Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        textSize = size
        typeface = Typeface.create("sans-serif", Typeface.NORMAL)
    }

    private fun drawRight(canvas: Canvas, text: String, right: Float, baseline: Float, p: Paint) {
        canvas.drawText(text, right - p.measureText(text), baseline, p)
    }

    private fun ellipsize(text: String, p: Paint, maxWidth: Float): String {
        if (p.measureText(text) <= maxWidth) return text
        var cut = text
        while (cut.isNotEmpty() && p.measureText("$cut…") > maxWidth) {
            cut = cut.dropLast(1)
        }
        return if (cut.isEmpty()) "…" else "$cut…"
    }
}
