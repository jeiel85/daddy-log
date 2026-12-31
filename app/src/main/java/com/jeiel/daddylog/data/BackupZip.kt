package com.jeiel.daddylog.data

import com.jeiel.daddylog.domain.BackupFormatException
import com.jeiel.daddylog.domain.BackupJson
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipException
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/** 기록과 사진을 함께 담는 백업 파일(zip). 첫 항목이 기록이고 그 뒤로 사진이 온다. */
object BackupZip {
    private const val BOOK = "log.json"
    private const val PHOTOS = "photos/"
    private const val MAX_BOOK = 30 * 1024 * 1024
    private const val MAX_PHOTO = 30 * 1024 * 1024

    /** 파일이 사라진 사진은 빼고 담는다. 담지 못한 사진 수를 돌려준다. */
    fun write(out: OutputStream, data: LogData, store: PhotoFileStore, now: Long): Int {
        val kept = data.photos.filter { store.file(it.file).isFile }
        ZipOutputStream(out.buffered()).use { zip ->
            zip.putNextEntry(ZipEntry(BOOK))
            zip.write(BackupJson.write(data.copy(photos = kept), now).toByteArray())
            zip.closeEntry()
            // 사진은 이미 압축돼 있어 다시 줄지 않는다.
            zip.setLevel(0)
            kept.forEach { photo ->
                zip.putNextEntry(ZipEntry(PHOTOS + photo.file))
                store.file(photo.file).inputStream().use { it.copyTo(zip) }
                zip.closeEntry()
            }
        }
        return data.photos.size - kept.size
    }

    /** [folder]에 사진을 풀고 기록을 돌려준다. 기록에 적힌 사진이 하나라도 없으면 받지 않는다. */
    fun read(input: InputStream, folder: File): LogData = try {
        ZipInputStream(input.buffered()).use { zip ->
            if (zip.nextEntry?.name != BOOK) throw BackupFormatException("이 앱에서 만든 백업 파일이 아니에요")
            val data = BackupJson.read(String(zip.bytes(MAX_BOOK), Charsets.UTF_8))
            // 이름은 BackupJson이 확인했다. 목록에 없는 이름은 풀지 않으므로 다른 곳에 파일이 생기지 않는다.
            val waiting = data.photos.map { it.file }.toMutableSet()
            while (true) {
                val name = (zip.nextEntry ?: break).name.removePrefix(PHOTOS)
                if (waiting.remove(name)) File(folder, name).writeBytes(zip.bytes(MAX_PHOTO))
            }
            if (waiting.isNotEmpty()) throw BackupFormatException("백업 파일에 사진 ${waiting.size}장이 빠져 있어요")
            data
        }
    } catch (e: ZipException) {
        throw BackupFormatException("백업 파일이 깨졌거나 다른 파일이에요")
    } catch (e: java.io.EOFException) {
        throw BackupFormatException("백업 파일이 중간에 잘렸어요")
    }

    private fun InputStream.bytes(max: Int): ByteArray {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(16 * 1024)
        while (true) {
            val n = read(buffer)
            if (n < 0) return out.toByteArray()
            out.write(buffer, 0, n)
            if (out.size() > max) throw BackupFormatException("백업 파일의 내용이 너무 커요")
        }
    }
}
