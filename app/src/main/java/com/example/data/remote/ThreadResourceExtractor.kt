package com.example.data.remote

import com.example.data.model.ExtractedResource
import com.example.data.model.PostBlock
import com.example.data.model.ResourceKind
import com.example.data.model.ThreadDetail

object ThreadResourceExtractor {

    private val URL_REGEX = Regex(
        """https?://[^\s<>"')\]\u3002\uff0c\uff1b\uff09]+""",
        RegexOption.IGNORE_CASE,
    )

    private val CODE_REGEX = Regex(
        """(?:提取码|密码|访问码|提取密码|解压密码|code|pwd)\s*[:：=]?\s*([A-Za-z0-9]{3,16})""",
        RegexOption.IGNORE_CASE,
    )

    private val FIRMWARE_EXT_REGEX = Regex(
        """\.(?:bin|img|img\.gz|itb|ipk|apk|tar\.gz|tgz|zip|7z|rar|trx|chk|factory|sysupgrade)(?:[?#]|$)""",
        RegexOption.IGNORE_CASE,
    )

    fun extract(detail: ThreadDetail?): List<ExtractedResource> {
        if (detail == null) return emptyList()
        val seenUrls = HashSet<String>()
        val results = mutableListOf<ExtractedResource>()

        detail.posts.forEach { floor ->
            floor.blocks.forEach { block ->
                when (block) {
                    is PostBlock.Attachment -> {
                        val abs = DiscuzUrls.resolveAbsolute(block.url)
                        if (abs.isNotBlank() && seenUrls.add(abs)) {
                            results.add(
                                ExtractedResource(
                                    id = "att_${results.size}",
                                    label = block.name.ifBlank { "论坛附件" },
                                    url = abs,
                                    kind = ResourceKind.ATTACHMENT,
                                    sourceTag = "论坛附件",
                                    floorLabel = floor.floorLabel,
                                ),
                            )
                        }
                    }

                    is PostBlock.Paragraph -> scanTextForResources(
                        text = block.text,
                        floorLabel = floor.floorLabel,
                        seenUrls = seenUrls,
                        results = results,
                    )

                    is PostBlock.Quote -> scanTextForResources(
                        text = block.text,
                        floorLabel = floor.floorLabel,
                        seenUrls = seenUrls,
                        results = results,
                    )

                    is PostBlock.Code -> scanTextForResources(
                        text = block.content,
                        floorLabel = floor.floorLabel,
                        seenUrls = seenUrls,
                        results = results,
                    )

                    else -> Unit
                }
            }
        }
        return results
    }

    private fun scanTextForResources(
        text: String,
        floorLabel: String,
        seenUrls: MutableSet<String>,
        results: MutableList<ExtractedResource>,
    ) {
        if (!text.contains("http", ignoreCase = true)) return
        for (match in URL_REGEX.findAll(text)) {
            val rawUrl = match.value.trimEnd('.', ',', ';', ')', ']', '，', '。', '；')
            val classified = classifyUrl(rawUrl) ?: continue
            if (!seenUrls.add(rawUrl)) continue

            // Look for extraction code near the URL (up to 64 chars after, or 24 chars before)
            val tailWindow = text.substring(
                match.range.last + 1,
                (match.range.last + 65).coerceAtMost(text.length),
            )
            val headWindow = text.substring(
                (match.range.first - 24).coerceAtLeast(0),
                match.range.first,
            )
            val code = CODE_REGEX.find(tailWindow)?.groupValues?.getOrNull(1)
                ?: CODE_REGEX.find(headWindow)?.groupValues?.getOrNull(1)
                ?: ""

            // Try to derive a human label from the line before the URL
            val lineStart = text.lastIndexOf('\n', (match.range.first - 1).coerceAtLeast(0)).let {
                if (it < 0) 0 else it + 1
            }
            val linePrefix = text.substring(lineStart, match.range.first)
                .replace(Regex("""[（(\[]+$"""), "")
                .trim()
                .takeLast(32)
            val label = when {
                linePrefix.length >= 2 && !linePrefix.startsWith("http", ignoreCase = true) ->
                    linePrefix.trimEnd(':', '：', ' ', '-')
                else -> rawUrl.substringAfter("://").substringBefore('/')
            }.ifBlank { classified.second }

            results.add(
                ExtractedResource(
                    id = "res_${results.size}",
                    label = label,
                    url = rawUrl,
                    kind = classified.first,
                    sourceTag = classified.second,
                    code = code,
                    floorLabel = floorLabel,
                ),
            )
        }
    }

    private fun classifyUrl(url: String): Pair<ResourceKind, String>? {
        val low = url.lowercase()
        return when {
            low.contains("pan.baidu.com") -> ResourceKind.CLOUD_DRIVE to "百度网盘"
            low.contains("lanzou") -> ResourceKind.CLOUD_DRIVE to "蓝奏云"
            low.contains("123pan.com") || low.contains("123684.com") || low.contains("123865.com") ->
                ResourceKind.CLOUD_DRIVE to "123云盘"
            low.contains("alipan.com") || low.contains("aliyundrive.com") ->
                ResourceKind.CLOUD_DRIVE to "阿里云盘"
            low.contains("pan.quark.cn") -> ResourceKind.CLOUD_DRIVE to "夸克网盘"
            low.contains("cloud.189.cn") -> ResourceKind.CLOUD_DRIVE to "天翼云盘"
            low.contains("mega.nz") -> ResourceKind.CLOUD_DRIVE to "MEGA"
            low.contains("drive.google.com") -> ResourceKind.CLOUD_DRIVE to "Google Drive"
            low.contains("github.com") -> ResourceKind.FIRMWARE_LINK to "GitHub"
            low.contains("gitee.com") -> ResourceKind.FIRMWARE_LINK to "Gitee"
            low.contains("openwrt.org") || low.contains("immortalwrt.org") ->
                ResourceKind.FIRMWARE_LINK to "OpenWrt"
            low.contains("mod=attachment") -> ResourceKind.ATTACHMENT to "论坛附件"
            FIRMWARE_EXT_REGEX.containsMatchIn(low) -> ResourceKind.FIRMWARE_LINK to "文件直链"
            else -> null
        }
    }
}
