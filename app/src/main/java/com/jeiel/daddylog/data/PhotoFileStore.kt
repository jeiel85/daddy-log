package com.jeiel.daddylog.data

import java.io.File
import java.io.IOException
import java.io.InputStream
import java.util.UUID

/**
 * 앱 전용 내부 저장소(filesDir/hair_photos)에 있는 사진 파일을 다룬다.
 *
 * - 쓰기는 같은 폴더의 임시 파일에 끝까지 쓴 뒤 이름을 바꿔, 중간에 실패해도 잘린 사진이 기록에 연결되지 않게 한다.
 * - 지우기는 이 폴더 안의 파일만 허용해, 잘못된 경로가 기록에 들어가도 다른 파일을 지우지 않는다.
 */
class PhotoFileStore(private val directory: File) {

    private fun ensureDirectory() {
        if (!directory.isDirectory && !directory.mkdirs() && !directory.isDirectory) {
            throw IOException("사진 폴더를 만들 수 없습니다: ${directory.absolutePath}")
        }
    }

    private fun newPhotoFile(): File =
        File(directory, "photo_${System.currentTimeMillis()}_${UUID.randomUUID()}.jpg")

    /** 카메라가 결과를 쓸 임시 파일. 사진 폴더 안에 두어 캐시 정리로 사라지지 않게 한다. */
    fun newCaptureFile(): File {
        ensureDirectory()
        return File(directory, "$TEMP_PREFIX${UUID.randomUUID()}$TEMP_SUFFIX")
    }

    /** 스트림을 끝까지 읽어 사진 파일로 저장한다. 실패하면 부분 파일을 남기지 않고 IOException을 던진다. */
    fun importStream(input: InputStream): File {
        ensureDirectory()
        val temp = File(directory, "$TEMP_PREFIX${UUID.randomUUID()}$TEMP_SUFFIX")
        try {
            temp.outputStream().use { output -> input.copyTo(output) }
            if (temp.length() == 0L) throw IOException("빈 이미지입니다.")
            return commit(temp)
        } finally {
            if (temp.exists()) temp.delete()
        }
    }

    /** 촬영으로 만들어진 파일을 사진 파일로 확정한다. 원본(임시 파일)은 성공·실패와 관계없이 남기지 않는다. */
    fun importFile(source: File): File {
        ensureDirectory()
        try {
            if (!source.isFile || source.length() == 0L) {
                throw IOException("촬영 파일이 없거나 비어 있습니다: ${source.name}")
            }
            if (source.parentFile?.canonicalFile == directory.canonicalFile) {
                return commit(source)
            }
            val temp = File(directory, "$TEMP_PREFIX${UUID.randomUUID()}$TEMP_SUFFIX")
            try {
                source.copyTo(temp, overwrite = true)
                return commit(temp)
            } finally {
                if (temp.exists()) temp.delete()
            }
        } finally {
            if (source.exists()) source.delete()
        }
    }

    private fun commit(temp: File): File {
        val dest = newPhotoFile()
        if (!temp.renameTo(dest)) {
            throw IOException("사진 파일 이름을 바꾸지 못했습니다: ${dest.name}")
        }
        return dest
    }

    /** 이 저장소 폴더 안의 파일일 때만 지운다. 지웠거나 이미 없으면 true. */
    fun deleteOwned(path: String): Boolean {
        val file = File(path)
        if (!isOwned(file)) return false
        return !file.exists() || file.delete()
    }

    fun isOwned(file: File): Boolean =
        file.canonicalFile.parentFile == directory.canonicalFile

    fun file(name: String): File = File(directory, name)

    /** 기록에 없는 사진 파일을 지운다. 되살리거나 지우다 앱이 죽으면 남을 수 있다. 지운 개수를 돌려준다. */
    fun deleteUnused(used: Set<String>): Int =
        directory.listFiles { f -> f.isFile && f.name.endsWith(".jpg") && f.name !in used }?.count { it.delete() } ?: 0

    /** 폴더 안의 사진을 모두 지운다. 모두 지웠으면 true. */
    fun deleteAll(): Boolean = !directory.exists() || directory.deleteRecursively()

    /** 앱이 촬영·가져오기 중간에 죽어 남은 임시 파일을 지운다. 지운 개수를 돌려준다. */
    fun cleanupTempFiles(): Int {
        val temps = directory.listFiles { f ->
            f.isFile && f.name.startsWith(TEMP_PREFIX) && f.name.endsWith(TEMP_SUFFIX)
        } ?: return 0
        return temps.count { it.delete() }
    }

    companion object {
        private const val TEMP_PREFIX = ".pending_"
        private const val TEMP_SUFFIX = ".tmp"
    }
}
