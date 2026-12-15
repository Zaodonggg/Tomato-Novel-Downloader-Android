package com.caspion.tomato

import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.attribute.BasicFileAttributes

internal object BookExport {
    fun snapshot(root: File): Map<String, BasicFileAttributes> = root.walkTopDown()
        .onEnter { !Files.isSymbolicLink(it.toPath()) }
        .filter { it.isFile && !Files.isSymbolicLink(it.toPath()) && it.extension.lowercase() in setOf("txt", "epub") }
        .associate { it.relativeTo(root).path to Files.readAttributes(it.toPath(), BasicFileAttributes::class.java) }

    fun changed(root: File, before: Map<String, BasicFileAttributes>): List<String> =
        snapshot(root).filter { (path, now) ->
            val old = before[path]
            now.size() > 0 && (old == null || old.size() != now.size() ||
                old.lastModifiedTime() != now.lastModifiedTime() || old.fileKey() != now.fileKey())
        }.keys.toList()

    /** 只發布書籍檔案，封面留在私有區；保留相對路徑供歷史分享及刪除使用。 */
    fun publish(root: File, paths: List<String>, dest: File): List<String> = paths.map { name ->
        val src = File(root, name)
        require(src.canonicalFile.toPath().startsWith(root.canonicalFile.toPath()) &&
            src.isFile && src.extension.lowercase() in setOf("txt", "epub"))
        val parent = File(dest, name).parentFile!!
        require(parent.canonicalFile.toPath().startsWith(dest.canonicalFile.toPath()))
        if (!parent.isDirectory && !parent.mkdirs()) throw IOException(parent.path)
        if (root.canonicalFile == dest.canonicalFile) return@map name
        val tmp = File.createTempFile(".tomato-", ".part", parent)
        try {
            src.inputStream().use { input -> tmp.outputStream().use { out ->
                if (input.copyTo(out) != src.length()) throw IOException(src.name)
            } }
            var target = File(parent, src.name)
            var n = 1
            while (target.exists()) {
                target = File(parent, "${src.nameWithoutExtension} ($n).${src.extension}")
                n++
            }
            Files.move(tmp.toPath(), target.toPath())
            target.relativeTo(dest).path
        } finally {
            if (tmp.exists()) tmp.delete()
        }
    }
}
