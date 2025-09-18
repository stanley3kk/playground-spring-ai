package com.study.demo.component
import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.text.PDFTextStripper
import org.jsoup.Jsoup
import org.springframework.ai.document.Document
import org.springframework.ai.vectorstore.VectorStore
import org.springframework.stereotype.Service
import org.springframework.web.multipart.MultipartFile
import java.io.InputStream
import java.net.URL
import javax.net.ssl.SSLContext
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager
import java.security.cert.X509Certificate

@Service
class IngestService(
    private val vectorStore: VectorStore
) {

    fun ingestText(text: String, chunkSize: Int = 800, overlap: Int = 80): Int {
        if (text.isBlank()) return 0

        val chunks = splitIntoChunks(text, chunkSize, overlap)
        if (chunks.isEmpty()) return 0

        val documents = chunks.mapIndexed { index, chunk ->
            val metadata = mapOf<String, Any>(
                "chunk_index" to index,
            )
            Document(chunk, metadata)
        }

        vectorStore.add(documents)
        return documents.size
    }

    fun ingestFromUrl(url: String, chunkSize: Int = 800, overlap: Int = 80): Int {
        try {
            val text = fetchWebPageContent(url)
            if (text.isBlank()) return 0
            
            val chunks = splitIntoChunks(text, chunkSize, overlap)
            if (chunks.isEmpty()) return 0

            val documents = chunks.mapIndexed { index, chunk ->
                val metadata = mapOf<String, Any>(
                    "chunk_index" to index,
                    "source_url" to url,
                    "source_type" to "web_page"
                )
                Document(chunk, metadata)
            }

            vectorStore.add(documents)
            return documents.size
        } catch (e: Exception) {
            throw RuntimeException("웹 페이지 내용을 가져오는 중 오류가 발생했습니다: ${e.message}", e)
        }
    }

    private fun fetchWebPageContent(url: String): String {
        return try {
            // SSL 인증서 검증 비활성화
            disableSSLVerification()
            
            val doc = Jsoup.connect(url)
                .userAgent("Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/91.0.4472.124 Safari/537.36")
                .timeout(10000)
                .ignoreHttpErrors(true)
                .followRedirects(true)
                .get()
            
            // 스크립트, 스타일, 메타 태그 등 제거
            doc.select("script, style, meta, link").remove()
            
            // 본문 텍스트 추출
            val title = doc.title()
            val bodyText = doc.body()?.text() ?: ""
            
            // 제목과 본문을 결합
            if (title.isNotBlank() && bodyText.isNotBlank()) {
                "$title\n\n$bodyText"
            } else {
                bodyText.ifBlank { title }
            }
        } catch (e: Exception) {
            throw RuntimeException("URL에서 내용을 가져올 수 없습니다: $url", e)
        }
    }

    private fun disableSSLVerification() {
        try {
            // 모든 인증서를 신뢰하는 TrustManager 생성
            val trustAllCerts = arrayOf<TrustManager>(object : X509TrustManager {
                override fun getAcceptedIssuers(): Array<X509Certificate>? = null
                override fun checkClientTrusted(certs: Array<X509Certificate>, authType: String) {}
                override fun checkServerTrusted(certs: Array<X509Certificate>, authType: String) {}
            })

            // SSL 컨텍스트 초기화
            val sc = SSLContext.getInstance("SSL")
            sc.init(null, trustAllCerts, java.security.SecureRandom())
            
            // 기본 SSL 소켓 팩토리 설정
            javax.net.ssl.HttpsURLConnection.setDefaultSSLSocketFactory(sc.socketFactory)
            
            // 호스트명 검증 비활성화
            javax.net.ssl.HttpsURLConnection.setDefaultHostnameVerifier { _, _ -> true }
        } catch (e: Exception) {
            // SSL 설정 실패 시 로그만 출력하고 계속 진행
            println("SSL 검증 비활성화 실패: ${e.message}")
        }
    }

    private fun splitIntoChunks(text: String, chunkSize: Int, overlap: Int): List<String> {
        if (text.length <= chunkSize) return listOf(text)
        val result = mutableListOf<String>()
        var start = 0
        val step = (chunkSize - overlap).coerceAtLeast(1)
        while (start < text.length) {
            val end = (start + chunkSize).coerceAtMost(text.length)
            result.add(text.substring(start, end))
            if (end == text.length) break
            start += step
        }
        return result
    }
}


