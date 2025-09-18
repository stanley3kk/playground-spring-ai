package com.study.demo.controller

import com.study.demo.component.IngestService
import org.springframework.http.MediaType
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.multipart.MultipartFile

data class IngestResponse(val text: String?, val chunks: Int)
data class UrlIngestResponse(val url: String, val chunks: Int)

@RestController
class CommandController(
    private val ingestService: IngestService
) {

    @PostMapping("/api/ingest/text", consumes = [MediaType.APPLICATION_JSON_VALUE])
    fun ingestText(
        @RequestParam("text") text: String,
        @RequestParam(value = "chunkSize", required = false, defaultValue = "800") chunkSize: Int,
        @RequestParam(value = "overlap", required = false, defaultValue = "80") overlap: Int,
    ): IngestResponse {
        val count = ingestService.ingestText(text, chunkSize, overlap)
        return IngestResponse(text, count)
    }

    @GetMapping("/api/ingest/url")
    fun ingestFromUrl(
        @RequestParam("url") url: String,
        @RequestParam(value = "chunkSize", required = false, defaultValue = "800") chunkSize: Int,
        @RequestParam(value = "overlap", required = false, defaultValue = "80") overlap: Int,
    ): UrlIngestResponse {
        val count = ingestService.ingestFromUrl(url, chunkSize, overlap)
        return UrlIngestResponse(url, count)
    }
}