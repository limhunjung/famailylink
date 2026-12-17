package kr.sunb.anbu.core

import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

data class AvailableUpdate(val version: String, val apkUrl: String, val notes: String?)

/** 공개 GitHub 저장소의 최신 릴리스를 보고 새 버전이 있는지 확인합니다. */
class UpdateChecker(
    private val http: HttpClient,
    private val repo: String,          // "owner/name"
    private val assetName: String,     // 예: "anbu-parent.apk"
) {
    @Serializable
    private data class Release(
        @SerialName("tag_name") val tagName: String,
        val body: String? = null,
        val draft: Boolean = false,
        val prerelease: Boolean = false,
        val assets: List<Asset> = emptyList(),
    )

    @Serializable
    private data class Asset(val name: String, @SerialName("browser_download_url") val url: String)

    private val json = Json { ignoreUnknownKeys = true }

    suspend fun check(currentVersion: String): AvailableUpdate? {
        if (repo.startsWith("OWNER/")) return null // 저장소가 아직 설정되지 않음
        val resp = http.get("https://api.github.com/repos/$repo/releases/latest") {
            header("Accept", "application/vnd.github+json")
        }
        if (!resp.status.isSuccess()) return null
        val release = json.decodeFromString<Release>(resp.bodyAsText())
        if (release.draft || release.prerelease) return null
        val latest = release.tagName.removePrefix("v")
        if (Versions.compare(latest, currentVersion) <= 0) return null
        val asset = release.assets.firstOrNull { it.name == assetName } ?: return null
        return AvailableUpdate(latest, asset.url, release.body)
    }
}

object Versions {
    /** "1.2.10" 과 "1.2.9" 처럼 점으로 나뉜 숫자 버전을 비교합니다. */
    fun compare(a: String, b: String): Int {
        val pa = parse(a)
        val pb = parse(b)
        for (i in 0 until maxOf(pa.size, pb.size)) {
            val d = (pa.getOrElse(i) { 0 }).compareTo(pb.getOrElse(i) { 0 })
            if (d != 0) return d
        }
        return 0
    }

    private fun parse(v: String) = v.substringBefore('-').split('.').map { it.toIntOrNull() ?: 0 }
}
