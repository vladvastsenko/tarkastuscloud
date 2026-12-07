package fi.vladi.tarkastuspoytakirja.pdf

import fi.vladi.tarkastuspoytakirja.model.PhotoCategories
import fi.vladi.tarkastuspoytakirja.model.MeasurementLabels
import fi.vladi.tarkastuspoytakirja.model.ChecklistLabels
import fi.vladi.tarkastuspoytakirja.model.FollowUpLabels
import fi.vladi.tarkastuspoytakirja.plans.selectedPlanPages

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import fi.vladi.tarkastuspoytakirja.model.AppSettings
import fi.vladi.tarkastuspoytakirja.model.InspectionObservation
import fi.vladi.tarkastuspoytakirja.model.InspectionReport
import fi.vladi.tarkastuspoytakirja.model.ReportPhoto
import fi.vladi.tarkastuspoytakirja.model.SignatureStroke
import java.io.File
import java.io.FileOutputStream

/** Bound bitmap allocation for camera images; never modify the original attachment. */
private fun decodePdfBitmap(path: String, maxSide: Int): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(path, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    val options = BitmapFactory.Options().apply {
        inSampleSize = pdfImageSampleSize(bounds.outWidth, bounds.outHeight, maxSide)
    }
    return BitmapFactory.decodeFile(path, options)
}

fun pdfImageSampleSize(width: Int, height: Int, maxSide: Int): Int {
    require(width > 0 && height > 0 && maxSide > 0)
    var sample = 1
    while ((maxOf(width, height).toLong() + sample - 1) / sample > maxSide) sample *= 2
    return sample
}

object ReportPdfGenerator {
    fun generate(context: Context, report: InspectionReport, settings: AppSettings = AppSettings(),
        photoQuality: PdfPhotoQuality = PdfPhotoQuality.STANDARD): File {
        val selectedLanguage = report.pdfLanguage.ifBlank { fi.vladi.tarkastuspoytakirja.AppLanguage.selected(context) }
        val firstPass = render(context, report, settings, totalPages = null, language = selectedLanguage, photoQuality = photoQuality)
        val totalPages = firstPass.second
        firstPass.first.close()

        val finalPass = render(context, report, settings, totalPages, language = selectedLanguage, photoQuality = photoQuality)
        val exportDirectory = File(context.cacheDir, "exports").apply { mkdirs() }
        val output = File(exportDirectory, PdfFileNames.name(selectedLanguage, fi.vladi.tarkastuspoytakirja.model.ReportTypes.title(report, selectedLanguage), report.siteAddress))
        try {
            check(output.createNewFile())
            try {
                FileOutputStream(output).use { finalPass.first.writeTo(it) }
                check(output.length() > 0)
            } catch (error: Throwable) {
                output.delete()
                throw error
            }
        } finally {
            finalPass.first.close()
        }
        return output
    }

    /** Regenerate selected reports as vector PDF pages without altering saved reports or prior exports. */
    fun generateCollection(context: Context, reports: List<InspectionReport>, settings: AppSettings,
        language: String, available: List<InspectionReport>? = null,
        photoQuality: PdfPhotoQuality = PdfPhotoQuality.STANDARD): File {
        val collection = fi.vladi.tarkastuspoytakirja.model.ReportCollection
        require(collection.canCombine(reports, available)) { "Select distinct reports from a single site" }
        val labels = fi.vladi.tarkastuspoytakirja.reportCollectionLabels(language)
        val reportLanguages = reports.map { it.pdfLanguage.ifBlank { language } }
        val counts = reports.mapIndexed { i, report ->
            val pass = render(context, report, settings, null, reportLanguages[i], photoQuality)
            pass.first.close()
            pass.second
        }
        val starts = collection.startPages(counts)
        val front = collection.frontPages(reports.size)
        val total = front + counts.sum()
        val document = PdfDocument()
        val first = reports.first()
        val site = listOf(first.siteName, first.siteAddress).filter { it.isNotBlank() }.distinct().joinToString(" · ")
        val exportDirectory = File(context.cacheDir, "exports").apply { mkdirs() }
        val output = File(exportDirectory, PdfFileNames.name(language, labels.bundle, site))
        var ownsOutput = false
        try {
            val writer = PdfWriter(document, "", "", "", total, language,
                fi.vladi.tarkastuspoytakirja.model.PdfPhotoLayout.forCount(4))
            writer.title(labels.bundle)
            writer.collectionLine(labels.customer + ": " + first.customerName)
            writer.collectionLine(labels.site + ": " + site)
            writer.collectionLine(labels.date + ": " + java.time.LocalDate.now())
            writer.collectionLine(labels.selectReports + ": " + reports.size)
            reports.indices.chunked(collection.CONTENTS_ROWS).forEach { indices ->
                writer.collectionNewPage()
                writer.title(labels.contents)
                indices.forEach { i ->
                    writer.collectionEntry(i + 1,
                        fi.vladi.tarkastuspoytakirja.model.ReportTypes.title(reports[i], reportLanguages[i]),
                        reports[i].inspectionDate, starts[i])
                }
            }
            writer.finish()
            check(writer.pageCount == front)
            var offset = front
            reports.forEachIndexed { i, report ->
                offset = appendReport(document, context, report, settings, total, reportLanguages[i], offset, photoQuality)
                check(offset == starts[i] + counts[i] - 1)
            }
            check(offset == total)
            check(output.createNewFile())
            ownsOutput = true
            FileOutputStream(output).use { document.writeTo(it) }
            check(output.length() > 0)
            return output
        } catch (error: Throwable) {
            if (ownsOutput) output.delete()
            throw error
        } finally {
            document.close()
        }
    }

    private fun render(context: Context, report: InspectionReport, settings: AppSettings, totalPages: Int?, language: String, photoQuality: PdfPhotoQuality): Pair<PdfDocument, Int> {
        val document = PdfDocument()
        return document to appendReport(document, context, report, settings, totalPages, language, 0, photoQuality)
    }

    private fun appendReport(document: PdfDocument, context: Context, report: InspectionReport,
        settings: AppSettings, totalPages: Int?, language: String, pageOffset: Int, photoQuality: PdfPhotoQuality): Int {
        val freeform = report.reportType == "freeform"
        val logoPath = if (report.reportType == "freeform" && !report.useSharedSettings) "" else if (report.settingsSnapshotCreated) report.logoPath else report.logoPath.ifBlank { settings.logoPath }
        val headerText = if (report.reportType == "freeform" && !report.useSharedSettings) "" else if (report.settingsSnapshotCreated) report.headerText else report.headerText.ifBlank { settings.headerText }
        val footerText = if (report.reportType == "freeform" && !report.useSharedSettings) "" else if (report.settingsSnapshotCreated) report.footerText else report.footerText.ifBlank { settings.footerText }
        val writer = PdfWriter(document, logoPath, headerText, footerText, totalPages, language,
            fi.vladi.tarkastuspoytakirja.model.PdfPhotoLayout.forCount(report.photosPerPdfPage), pageOffset, photoQuality)
        writer.title(fi.vladi.tarkastuspoytakirja.model.ReportTypes.title(report, language))
        if (report.reportType != "freeform" || report.useSharedSettings) {
        if (report.customerName.isNotBlank()) writer.labeledField("Tilaaja", report.customerName)
        if (report.customerBusinessId.isNotBlank()) writer.labeledField("Y-tunnus", report.customerBusinessId)
        if (report.customerAddress.isNotBlank() || report.customerPostalCode.isNotBlank() || report.customerCity.isNotBlank()) {
            writer.labeledField("Tilaajan osoite", listOf(report.customerAddress, report.customerPostalCode, report.customerCity).filter { it.isNotBlank() }.joinToString(", "))
        }
        writer.labeledField("Kohde", listOf(report.siteName, report.siteAddress).filter { it.isNotBlank() }.joinToString(" – "))
        writer.labeledField("Yhteyshenkilö", report.clientOrRepresentative)
        writer.labeledField("Tilaajan puhelinnumero", report.clientPhone)
        writer.labeledField("Tilaajan sähköposti", report.clientEmail)

        }
        if (!freeform && report.purposeAndScope.isNotBlank()) {
            writer.section("TARKASTUKSEN TARKOITUS JA LAAJUUS")
            writer.field("Tarkastuksen tarkoitus ja laajuus", report.purposeAndScope)
        }
        if (!freeform && report.generalObservations.isNotBlank()) {
            writer.section("YLEISET HUOMIOT")
            writer.field("Yleiset huomiot", report.generalObservations)
        }
        val filledCustomFields = report.customFields.filter { it.label.isNotBlank() && it.value.isNotBlank() }
        if (filledCustomFields.isNotEmpty()) {
            if (report.customFieldsTitle.isNotBlank()) writer.section(if (report.customFieldsTitle.trim() == "OMAT LISÄKENTÄT") PdfLabels(language).text("OMAT LISÄKENTÄT") else report.customFieldsTitle.trim())
            filledCustomFields.forEach { field -> writer.field(field.label, field.value) }
        }
        val checklist = report.checklist.filter { it.label.isNotBlank() }
        if (!freeform && checklist.isNotEmpty()) {
            writer.section(ChecklistLabels.text("heading", language))
            checklist.forEach { item ->
                val result = item.result.takeIf { it.isNotBlank() && it in ChecklistLabels.results }
                writer.checklistItem(item.label.trim(), result?.let { ChecklistLabels.text(it, language) }.orEmpty())
            }
        }
        val measurements = report.measurements.filter { it.hasContent() }
        if (!freeform && measurements.isNotEmpty()) {
            writer.section(MeasurementLabels.text("heading", language))
            measurements.forEach { item ->
                writer.labeledField(MeasurementLabels.text("parameter", language), item.parameter)
                writer.labeledField(MeasurementLabels.text("value", language), item.value)
                writer.labeledField(MeasurementLabels.text("unit", language), item.unit)
                writer.labeledField(MeasurementLabels.text("limit", language), item.permittedValue)
                if (item.result.isNotBlank() && item.result in ChecklistLabels.results) {
                    writer.labeledField(ChecklistLabels.text("result", language), ChecklistLabels.text(item.result, language))
                }
                writer.spacer(8f)
            }
        }
        val selectedPages = report.selectedPlanPages()
        val selectedNames = selectedPages.map { it.snapshotName }.toSet()
        val filledObservations = report.observations.filter {
            it.location.isNotBlank() || it.description.isNotBlank() || it.recommendedAction.isNotBlank() || it.photos.isNotEmpty() ||
                it.status.isNotBlank() || it.priority.isNotBlank() || it.responsiblePerson.isNotBlank() ||
                it.remediationDeadline.isNotBlank() || it.reinspectionDate.isNotBlank() || it.planPin?.let { pin -> pin.valid() && pin.snapshotName in selectedNames } == true
        }
        if (filledObservations.isNotEmpty()) {
            if (!freeform) writer.section("TARKASTUSKOHTEET")
            filledObservations.forEach { observation ->
                val markerNumber = if (observation.planPin?.let { it.valid() && it.snapshotName in selectedNames } == true) report.observations.indexOfFirst { it.id == observation.id } + 1 else null
                writer.observation(observation, freeform, markerNumber)
            }
        }
        if (!freeform && report.summary.isNotBlank()) {
            writer.section("YHTEENVETO")
            writer.field("Johtopäätökset ja tarvittavat toimenpiteet", report.summary)
        }

        val inspectorName = if (report.reportType == "freeform" && !report.useSharedSettings) "" else if (report.settingsSnapshotCreated) report.inspectorName else report.inspectorName.ifBlank { settings.inspectorName }
        val inspectorCertificate = if (report.reportType == "freeform" && !report.useSharedSettings) "" else if (report.settingsSnapshotCreated) report.inspectorCertificateNumber else report.inspectorCertificateNumber.ifBlank { settings.inspectorCertificateNumber }
        val inspectorPhone = if (report.reportType == "freeform" && !report.useSharedSettings) "" else if (report.settingsSnapshotCreated) report.inspectorPhone else report.inspectorPhone.ifBlank { settings.inspectorPhone }
        val inspectorEmail = if (report.reportType == "freeform" && !report.useSharedSettings) "" else if (report.settingsSnapshotCreated) report.inspectorEmail else report.inspectorEmail.ifBlank { settings.inspectorEmail }
        val signature = if (report.reportType == "freeform" && !report.useSharedSettings) emptyList() else if (report.settingsSnapshotCreated) report.signatureStrokes else report.signatureStrokes.ifEmpty { settings.signatureStrokes }
        val signatureImagePath = if (report.reportType == "freeform" && !report.useSharedSettings) "" else if (report.settingsSnapshotCreated) report.signatureImagePath else report.signatureImagePath.ifBlank { settings.signatureImagePath }
        if ((!freeform || report.useSharedSettings) && (inspectorName.isNotBlank() || inspectorCertificate.isNotBlank() || inspectorPhone.isNotBlank() || inspectorEmail.isNotBlank() || (!freeform && report.inspectionDate.isNotBlank()) || signature.isNotEmpty() || signatureImagePath.isNotBlank())) {
            writer.spacer(18f)
            writer.section("TARKASTAJA")
            writer.labeledField("Nimi", inspectorName)
            writer.labeledField("Sertifikaattinumero", inspectorCertificate)
            writer.labeledField("Puhelin", inspectorPhone)
            writer.labeledField("Sähköposti", inspectorEmail)
            if (!freeform) writer.labeledField("Tarkastuspäivä", report.inspectionDate)
            writer.signature(signature, signatureImagePath)
        }
        val markers = report.observations.mapIndexedNotNull { index, observation ->
            observation.planPin?.takeIf { it.valid() && it.snapshotName in selectedNames }?.let {
                fi.vladi.tarkastuspoytakirja.plans.NumberedPlanPin(index + 1, it, observation.status, observation.description)
            }
        }
        val byPage = markers.groupBy { it.pin.snapshotName }
        selectedPages.forEach { attachment ->
            val bitmap = fi.vladi.tarkastuspoytakirja.plans.PlanPinStore.loadDisplay(context, report.id, attachment)
            try { writer.planPage(attachment.title, attachment.page, bitmap, byPage[attachment.snapshotName].orEmpty(), attachment.comment) }
            finally { bitmap?.recycle() }
        }
        writer.finish()
        return writer.pageCount
    }
    private class PdfWriter(
        private val document: PdfDocument,
        private val logoPath: String,
        private val headerText: String,
        private val footerText: String,
        private val totalPages: Int?,
        private val language: String,
        private val photoLayout: fi.vladi.tarkastuspoytakirja.model.PdfPhotoLayout,
        private val pageOffset: Int = 0,
        private val photoQuality: PdfPhotoQuality = PdfPhotoQuality.STANDARD
    ) {
        private val labels = PdfLabels(language)
        val pageCount: Int get() = pageNumber
        private val pageWidth = 595
        private val pageHeight = 842
        private val margin = 42f
        private val photoMargin = fi.vladi.tarkastuspoytakirja.model.PdfPhotoLayout.PHOTO_MARGIN
        private val photoGap = fi.vladi.tarkastuspoytakirja.model.PdfPhotoLayout.GAP
        // Reserve the existing footer and the ten-point grid / eight-point observation spacing.
        private val photoBottom = pageHeight - 45f - 18f
        private val fullPhotoHeight = photoBottom - if (headerText.isBlank()) 42f else 48f
        private val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(40, 45, 50)
            textSize = 10.5f
        }
        private val boldPaint = Paint(bodyPaint).apply {
            typeface = android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.BOLD)
        }
        private val titlePaint = Paint(boldPaint).apply {
            textSize = 20f
            color = Color.rgb(20, 35, 48)
        }
        private val sectionPaint = Paint(boldPaint).apply {
            textSize = 13f
            color = Color.rgb(35, 75, 95)
        }
        private val imagePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { isFilterBitmap = true }
        private val pageScaledImages = mutableListOf<Bitmap>()
        private var photosOnPage = 0
        private var pageNumber = pageOffset
        private var page: PdfDocument.Page
        private var y = 0f

        init {
            page = startPage()
            drawFirstPageLogo()
        }

        private fun startPage(): PdfDocument.Page {
            pageNumber++
            photosOnPage = 0
            val info = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
            val newPage = document.startPage(info)
            y = 42f
            if (headerText.isNotBlank()) {
                val headerPaint = Paint(bodyPaint).apply { textSize = 8.5f; color = Color.DKGRAY }
                val headerWidth = if (logoPath.isNotBlank() && pageNumber == pageOffset + 1) pageWidth / 2f - margin else pageWidth - margin * 2
                val lines = wrapCaption(headerText, headerPaint, headerWidth).take(1)
                lines.forEach { line ->
                    val x = if (logoPath.isNotBlank() && pageNumber == pageOffset + 1) pageWidth - margin - headerPaint.measureText(line)
                        else margin
                    newPage.canvas.drawText(line, x, 27f, headerPaint)
                }
                y = 48f
            }
            return newPage
        }

        private fun drawFirstPageLogo() {
            if (logoPath.isBlank()) return
            val bitmap = decodePdfBitmap(logoPath, 1200) ?: return
            val maxWidth = 170f
            val maxHeight = 58f
            val scale = minOf(maxWidth / bitmap.width, maxHeight / bitmap.height)
            val width = bitmap.width * scale
            val height = bitmap.height * scale
            val destination = RectF(margin, 22f, margin + width, 22f + height)
            page.canvas.drawBitmap(bitmap, null, destination, imagePaint)
            y = maxOf(y, 92f)
            bitmap.recycle()
        }

        private fun finishCurrentPage() {
            val footerPaint = Paint(bodyPaint).apply {
                textSize = 8.5f
                color = Color.DKGRAY
            }
            page.canvas.drawLine(
                margin, pageHeight - 34f, pageWidth - margin, pageHeight - 34f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.LTGRAY
                    strokeWidth = 0.6f
                }
            )
            if (footerText.isNotBlank()) {
                val lines = wrapCaption(footerText, footerPaint, pageWidth - margin * 2 - 70f).take(2)
                lines.forEachIndexed { index, line ->
                    page.canvas.drawText(line, margin, pageHeight - 18f + index * 10f, footerPaint)
                }
            }
            val pageLabel = "$pageNumber/${totalPages ?: pageNumber}"
            page.canvas.drawText(
                pageLabel,
                pageWidth - margin - footerPaint.measureText(pageLabel),
                pageHeight - 18f,
                footerPaint
            )
            try { document.finishPage(page) }
            finally {
                pageScaledImages.forEach(Bitmap::recycle)
                pageScaledImages.clear()
            }
        }

        private fun nextPage() {
            finishCurrentPage()
            page = startPage()
        }

        private fun ensureSpace(height: Float) {
            if (y + height > pageHeight - 45f) nextPage()
        }

        fun title(value: String) {
            ensureSpace(38f)
            drawWrapped(value, titlePaint, 22f)
            y += 10f
            page.canvas.drawLine(margin, y, pageWidth - margin, y, Paint().apply {
                color = Color.rgb(170, 185, 195)
                strokeWidth = 1f
            })
            y += 13f
        }

        fun spacer(height: Float) {
            ensureSpace(height)
            y += height
        }

        fun section(value: String) {
            // Reserve the heading and the first content line together.
            // Add vertical breathing room only within the current page.
            ensureSpace(48f)
            y += 18f
            page.canvas.drawText(labels.text(value), margin, y + 12f, sectionPaint)
            y += 22f
        }

        fun field(label: String, value: String) {
            if (value.isBlank()) return
            drawWrapped(value, bodyPaint, 14f)
        }

        fun labeledField(label: String, value: String) {
            if (value.isBlank()) return
            drawWrapped("${labels.text(label)}: $value", bodyPaint, 14f)
        }

        private fun highlightedField(label: String, value: String) {
            if (value.isBlank()) return
            val emphasisPaint = Paint(sectionPaint).apply { textSize = 13f }
            drawWrapped(value, emphasisPaint, 16f)
        }

        fun checklistItem(label: String, result: String) {
            ensureSpace(32f)
            drawWrapped(label, bodyPaint, 14f)
            if (result.isNotBlank()) drawWrapped(result, sectionPaint, 16f)
            spacer(8f)
        }

        fun observation(observation: InspectionObservation, freeform: Boolean = false, markerNumber: Int? = null) {
            if (markerNumber != null) {
                ensureSpace(40f)
                drawWrapped("#$markerNumber · ${observation.planPin?.title.orEmpty()} (${(observation.planPin?.page ?: 0) + 1})", boldPaint, 14f)
            }
            highlightedField("Tila / sijainti", observation.location)
            if (freeform) {
                if (observation.description.isNotBlank()) drawWrapped(observation.description, bodyPaint, 14f)
                if (observation.recommendedAction.isNotBlank()) drawWrapped(observation.recommendedAction, bodyPaint, 14f)
            } else {
            field("Kuvaus / tilanne", observation.description)
            field("Toimenpiteet / lisätiedot", observation.recommendedAction)
            labeledField(FollowUpLabels.text("status", language), FollowUpLabels.value(observation.status, language))
            labeledField(FollowUpLabels.text("priority", language), FollowUpLabels.value(observation.priority, language))
            labeledField(FollowUpLabels.text("responsible", language), observation.responsiblePerson)
            labeledField(FollowUpLabels.text("due", language), FollowUpLabels.date(observation.remediationDeadline))
            labeledField(FollowUpLabels.text("recheck", language), FollowUpLabels.date(observation.reinspectionDate))
            }
            if (observation.photos.isNotEmpty()) {
                // Keep a clear three-line separation between the location/details and photos.
                spacer(42f)
                val grouped = observation.photos.groupBy { PhotoCategories.normalize(it.category) }
                val categorized = grouped.keys.any { it.isNotEmpty() }
                for (category in PhotoCategories.ids) {
                    val photos = grouped[category].orEmpty()
                    if (photos.isEmpty()) continue
                    if (categorized && !freeform) {
                        if (photosOnPage >= photoLayout.capacity) nextPage()
                        ensureSpace(photoLayout.minimumCellHeight(fullPhotoHeight) + 40f + 18f)
                        section(PhotoCategories.text(category, language))
                    }
                var photoIndex = 0
                while (photoIndex < photos.size) {
                    val remaining = photos.size - photoIndex
                    val batch = photoLayout.nextBatch(remaining, photosOnPage, photoBottom - y, fullPhotoHeight)
                    if (batch == null) {
                        nextPage()
                        continue
                    }
                    val pagePhotos = photos.subList(photoIndex, photoIndex + batch.count)
                    drawPhotoGrid(pagePhotos, batch.cellHeight, photoLayout.columns)
                    photosOnPage += batch.count
                    photoIndex += batch.count
                    if (photoIndex < photos.size) nextPage()
                }
                }
            }
            spacer(8f)
        }

        private fun drawPhotoGrid(photos: List<ReportPhoto>, cellHeight: Float, columns: Int) {
            val rows = (photos.size + columns - 1) / columns
            val horizontalGap = photoGap
            val verticalGap = photoGap
            val cellWidth = (pageWidth - photoMargin * 2 - horizontalGap * (columns - 1)) / columns.toFloat()
            photos.forEachIndexed { index, photo ->
                val row = index / columns
                val column = index % columns
                val left = photoMargin + column * (cellWidth + horizontalGap)
                val top = y + row * (cellHeight + verticalGap)
                drawObservationPhoto(photo, left, top, cellWidth, cellHeight)
            }
            y += rows * cellHeight + (rows - 1).coerceAtLeast(0) * verticalGap + 10f
        }

        private fun drawObservationPhoto(photo: ReportPhoto, left: Float, top: Float, width: Float, height: Float) {
            val captionHeight = if (photo.caption.isBlank()) 0f else 22f
            val imageRect = RectF(left, top, left + width, top + height - captionHeight)
            val annotatedPath = photo.annotatedPath.takeIf { it.isNotBlank() && File(it).exists() }
            val displayPath = annotatedPath ?: photo.filePath
            val bitmap = decodePdfBitmap(displayPath, 2200)
            if (bitmap != null) {
                try {
                val scale = minOf(imageRect.width() / bitmap.width, imageRect.height() / bitmap.height)
                val drawWidth = bitmap.width * scale
                val drawHeight = bitmap.height * scale
                val destination = RectF(
                    imageRect.centerX() - drawWidth / 2f,
                    imageRect.centerY() - drawHeight / 2f,
                    imageRect.centerX() + drawWidth / 2f,
                    imageRect.centerY() + drawHeight / 2f
                )
                page.canvas.drawPdfPhoto(bitmap, destination, imagePaint, photoQuality, pageScaledImages,
                    preserveDetail = annotatedPath != null)
                } finally { bitmap.recycle() }
            }
            if (photo.caption.isNotBlank()) {
                val captionPaint = Paint(bodyPaint).apply { textSize = 8.5f }
                wrapCaption(photo.caption, captionPaint, width).take(2).forEachIndexed { index, line ->
                    page.canvas.drawText(line, left, top + height - 12f + index * 9f, captionPaint)
                }
            }
        }

        private fun drawWrapped(value: String, paint: Paint, lineHeight: Float) {
            val maxWidth = pageWidth - margin * 2
            val words = value.replace("\n", " ").split(Regex("\\s+"))
            val lines = mutableListOf<String>()
            var line = ""
            for (word in words) {
                val candidate = if (line.isEmpty()) word else "$line $word"
                if (paint.measureText(candidate) > maxWidth && line.isNotEmpty()) {
                    lines += line
                    line = word
                } else {
                    line = candidate
                }
            }
            if (line.isNotEmpty()) lines += line
            lines.forEach { lineText ->
                ensureSpace(lineHeight + 2f)
                page.canvas.drawText(lineText, margin, y + lineHeight, paint)
                y += lineHeight
            }
        }

        fun signature(strokes: List<SignatureStroke>, imagePath: String) {
            if (strokes.isEmpty() && imagePath.isBlank()) return
            ensureSpace(125f)
            page.canvas.drawText(labels.text("Allekirjoitus"), margin, y + 12f, boldPaint)
            if (imagePath.isNotBlank()) {
                val signatureImage = SignatureImage.prepare(imagePath)
                if (signatureImage != null) {
                    val sourceWidth = signatureImage.width.toFloat().coerceAtLeast(1f)
                    val sourceHeight = signatureImage.height.toFloat().coerceAtLeast(1f)
                    val scale = minOf(320f / sourceWidth, 95f / sourceHeight)
                    val width = sourceWidth * scale
                    val height = sourceHeight * scale
                    page.canvas.drawBitmap(
                        signatureImage, null,
                        RectF(margin, y + 18f, margin + width, y + 18f + height),
                        imagePaint
                    )
                    signatureImage.recycle()
                    y += 125f
                    return
                }
            }
            if (strokes.isEmpty()) return
            val bitmap = Bitmap.createBitmap(1800, 540, Bitmap.Config.ARGB_8888)
            val signatureCanvas = Canvas(bitmap)
            val signaturePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                style = Paint.Style.STROKE
                strokeWidth = 15f
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
            }
            strokes.forEach { stroke ->
                if (stroke.points.isNotEmpty()) {
                    val path = Path()
                    stroke.points.forEachIndexed { index, point ->
                        val px = point.x.coerceIn(0f, 1f) * bitmap.width
                        val py = point.y.coerceIn(0f, 1f) * bitmap.height
                        if (index == 0) path.moveTo(px, py) else path.lineTo(px, py)
                    }
                    if (stroke.points.size == 1) {
                        val point = stroke.points.first()
                        signatureCanvas.drawCircle(
                            point.x.coerceIn(0f, 1f) * bitmap.width,
                            point.y.coerceIn(0f, 1f) * bitmap.height,
                            8f,
                            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK }
                        )
                    } else {
                        signatureCanvas.drawPath(path, signaturePaint)
                    }
                }
            }
            page.canvas.drawBitmap(
                bitmap, null,
                RectF(margin, y + 18f, margin + 230f, y + 87f),
                imagePaint
            )
            y += 96f
            bitmap.recycle()
        }

        private fun wrapCaption(value: String, paint: Paint, maxWidth: Float): List<String> {
            val lines = mutableListOf<String>()
            var line = ""
            value.replace("\n", " ").split(Regex("\\s+")).forEach { word ->
                val candidate = if (line.isEmpty()) word else "$line $word"
                if (paint.measureText(candidate) > maxWidth && line.isNotEmpty()) {
                    lines += line
                    line = word
                } else {
                    line = candidate
                }
            }
            if (line.isNotEmpty()) lines += line
            return lines
        }

        fun planPage(name: String, index: Int, bitmap: Bitmap?, pins: List<fi.vladi.tarkastuspoytakirja.plans.NumberedPlanPin>, comment: String) {
            nextPage()
            val planLabels = fi.vladi.tarkastuspoytakirja.plans.planLabels(language)
            title(planLabels.plans)
            drawWrapped("$name · ${index + 1}", boldPaint, 14f)
            y += 14f
            if (bitmap == null) {
                drawWrapped(planLabels.error, bodyPaint, 14f)
            } else {
                val availableWidth = pageWidth - 2 * margin
                val availableHeight = (pageHeight - 125f - y).coerceAtLeast(100f)
                val scale = minOf(availableWidth / bitmap.width, availableHeight / bitmap.height)
                val width = bitmap.width * scale
                val height = bitmap.height * scale
                val left = (pageWidth - width) / 2f
                val rect = RectF(left, y, left + width, y + height)
                page.canvas.drawBitmap(bitmap, null, rect, imagePaint)
                val dot = Paint(Paint.ANTI_ALIAS_FLAG)
                val text = Paint(boldPaint).apply { textSize = 9f; textAlign = Paint.Align.CENTER; color = Color.WHITE }
                pins.forEach { marker ->
                    val x = rect.left + rect.width() * marker.pin.x
                    val yy = rect.top + rect.height() * marker.pin.y
                    dot.color = Color.WHITE
                    page.canvas.drawCircle(x, yy, 10.5f, dot)
                    dot.color = fi.vladi.tarkastuspoytakirja.plans.PlanPinStore.color(marker.status)
                    page.canvas.drawCircle(x, yy, 9f, dot)
                    page.canvas.drawText(marker.number.toString(), x, yy - (text.ascent() + text.descent()) / 2f, text)
                }
                y += height + 12f
            }
            if (comment.isNotBlank()) {
                drawWrapped(fi.vladi.tarkastuspoytakirja.plans.planCardLabels(language).comment + ": " + comment, bodyPaint, 14f)
            }
            pins.forEach { marker ->
                val status = FollowUpLabels.value(marker.status, language)
                drawWrapped(listOf("#${marker.number}", status, marker.description).filter { it.isNotBlank() }.joinToString(" · "), bodyPaint, 14f)
            }
        }

        fun collectionNewPage() = nextPage()

        private fun fitLine(value: String, paint: Paint, width: Float): String {
            val clean = value.replace(Regex("\\s+"), " ").trim()
            if (paint.measureText(clean) <= width) return clean
            val count = paint.breakText(clean, true, width - paint.measureText("…"), null)
            return clean.take(count) + "…"
        }

        fun collectionLine(value: String) {
            drawWrapped(fitLine(value, bodyPaint, pageWidth - 2 * margin), bodyPaint, 18f)
        }

        fun collectionEntry(index: Int, title: String, date: String, start: Int) {
            ensureSpace(32f)
            val pageText = start.toString()
            val right = pageWidth - margin
            val titleWidth = right - margin - boldPaint.measureText(pageText) - 18f
            page.canvas.drawText(fitLine("$index. $title", boldPaint, titleWidth), margin, y + 12f, boldPaint)
            page.canvas.drawText(pageText, right - boldPaint.measureText(pageText), y + 12f, boldPaint)
            page.canvas.drawText(fitLine(date, bodyPaint, titleWidth), margin + 15f, y + 25f, bodyPaint)
            y += 32f
        }

        fun finish() {
            finishCurrentPage()
        }
    }
}
