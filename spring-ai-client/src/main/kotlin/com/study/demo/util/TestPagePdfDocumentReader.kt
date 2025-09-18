package com.study.demo.util

import org.apache.pdfbox.io.RandomAccessReadBuffer
import org.apache.pdfbox.pdfparser.PDFParser
import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.pdmodel.PDPage
import org.slf4j.Logger
import org.slf4j.LoggerFactory
import org.springframework.ai.document.Document
import org.springframework.ai.document.DocumentReader
import org.springframework.ai.reader.pdf.PagePdfDocumentReader
import org.springframework.ai.reader.pdf.config.PdfDocumentReaderConfig
import org.springframework.ai.reader.pdf.layout.PDFLayoutTextStripperByArea
import org.springframework.core.io.FileSystemResource
import org.springframework.core.io.Resource
import org.springframework.util.CollectionUtils
import org.springframework.util.StringUtils
import java.awt.Rectangle
import java.io.IOException
import java.util.stream.Collectors

/**
 * 파싱된 PDF 페이지를 [Document]로 그룹화합니다. 하나 이상의 페이지를
 * 단일 출력 문서로 그룹화할 수 있습니다. 사용자 정의 옵션을 위해 [PdfDocumentReaderConfig]를 사용하세요.
 * 기본 설정은 다음과 같습니다: - pagesPerDocument = 1 - pageTopMargin = 0 -
 * pageBottomMargin = 0
 *
 * @author Christian Tzolov
 */
class TestPagePdfDocumentReader @JvmOverloads constructor(
    pdfResource: Resource,
    decryptPassword: String,
    config: PdfDocumentReaderConfig? = PdfDocumentReaderConfig.defaultConfig()
) :
    DocumentReader {
    protected var document: PDDocument? = null

    private val logger: Logger = LoggerFactory.getLogger(javaClass)

    protected var resourceFileName: String? = null

    private var config: PdfDocumentReaderConfig? = null

    constructor(filePath: String,decryptPassword: String, config: PdfDocumentReaderConfig?) : this(
        FileSystemResource(filePath), decryptPassword, config
    )

    init {
        try {
            val pdfParser = PDFParser(
                RandomAccessReadBuffer(pdfResource.inputStream),
                decryptPassword
            )
            this.document = pdfParser.parse()

            this.resourceFileName = pdfResource.filename
            this.config = config
        } catch (e: Exception) {
            throw RuntimeException(e)
        }
    }

    override fun get(): List<Document> {
        val readDocuments: MutableList<Document> = ArrayList()
        try {
            document?.let { document->
                val pdfTextStripper = PDFLayoutTextStripperByArea()

                var pageNumber = 0
                var pagesPerDocument = 0
                var startPageNumber = pageNumber

                val pageTextGroupList: MutableList<String?> = ArrayList()

                val totalPages = document.documentCatalog.pages.count
                val logFrequency = if (totalPages > 10) totalPages / 10 else 1 // 10페이지 미만인 경우
                // 각 반복마다
                // 출력
                var counter = 0

                var lastPage = document.documentCatalog.pages.iterator().next()
                for (page in document.documentCatalog.pages) {
                    lastPage = page
                    if (counter % logFrequency == 0 && counter / logFrequency < 10) {
                        logger.info("Processing PDF page: {}", (counter + 1))
                    }
                    counter++

                    pagesPerDocument++

                    if (config!!.pagesPerDocument != PdfDocumentReaderConfig.ALL_PAGES
                        && pagesPerDocument >= config!!.pagesPerDocument
                    ) {
                        pagesPerDocument = 0

                        val aggregatedPageTextGroup = pageTextGroupList.stream().collect(Collectors.joining())
                        if (StringUtils.hasText(aggregatedPageTextGroup)) {
                            readDocuments.add(toDocument(page, aggregatedPageTextGroup, startPageNumber, pageNumber))
                        }
                        pageTextGroupList.clear()

                        startPageNumber = pageNumber + 1
                    }
                    val x0 = page.mediaBox.lowerLeftX.toInt()
                    val xW = page.mediaBox.width.toInt()

                    val y0 = page.mediaBox.lowerLeftY.toInt() + config!!.pageTopMargin
                    val yW = page.mediaBox.height.toInt() - (config!!.pageTopMargin + config!!.pageBottomMargin)

                    pdfTextStripper.addRegion(PDF_PAGE_REGION, Rectangle(x0, y0, xW, yW))
                    pdfTextStripper.extractRegions(page)
                    var pageText = pdfTextStripper.getTextForRegion(PDF_PAGE_REGION)

                    if (StringUtils.hasText(pageText)) {
                        pageText = config!!.pageExtractedTextFormatter.format(pageText, pageNumber)

                        pageTextGroupList.add(pageText)
                    }
                    pageNumber++
                    pdfTextStripper.removeRegion(PDF_PAGE_REGION)
                }
                if (!CollectionUtils.isEmpty(pageTextGroupList)) {
                    readDocuments.add(
                        toDocument(
                            lastPage, pageTextGroupList.stream().collect(Collectors.joining()),
                            startPageNumber, pageNumber
                        )
                    )
                }
                logger.info("Processing {} pages", totalPages)
            }
            return readDocuments
        } catch (e: IOException) {
            throw RuntimeException(e)
        }
    }

    protected fun toDocument(page: PDPage?, docText: String, startPageNumber: Int, endPageNumber: Int): Document {
        val doc = Document(docText)
        doc.metadata[METADATA_START_PAGE_NUMBER] =
            startPageNumber
        if (startPageNumber != endPageNumber) {
            doc.metadata[METADATA_END_PAGE_NUMBER] =
                endPageNumber
        }
        doc.metadata[METADATA_FILE_NAME] =
            resourceFileName
        return doc
    }

    companion object {
        const val METADATA_START_PAGE_NUMBER: String = "page_number"

        const val METADATA_END_PAGE_NUMBER: String = "end_page_number"

        const val METADATA_FILE_NAME: String = "file_name"

        private const val PDF_PAGE_REGION = "pdfPageRegion"
    }
}
