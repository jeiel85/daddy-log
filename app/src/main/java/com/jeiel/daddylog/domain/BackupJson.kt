package com.jeiel.daddylog.domain

import com.jeiel.daddylog.data.Angle
import com.jeiel.daddylog.data.Care
import com.jeiel.daddylog.data.CareKind
import com.jeiel.daddylog.data.Check
import com.jeiel.daddylog.data.Fit
import com.jeiel.daddylog.data.Gravity
import com.jeiel.daddylog.data.LogData
import com.jeiel.daddylog.data.Note
import com.jeiel.daddylog.data.Photo
import com.jeiel.daddylog.data.Shed
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

class BackupFormatException(message: String) : Exception(message)

/** 백업 파일 안의 기록. 읽을 때 앞뒤가 맞는지 확인해, 깨진 파일로 기록을 덮어쓰지 않게 한다. */
object BackupJson {
    private const val APP = "daddylog"
    private const val VERSION = 1
    private val FILE_NAME = Regex("""[A-Za-z0-9_\-]{1,120}\.jpg""")

    fun write(data: LogData, exportedAt: Long): String = JSONObject()
        .put("app", APP).put("version", VERSION).put("exportedAt", exportedAt)
        .put("photos", data.photos.toJson { p ->
            put("id", p.id).put("date", p.date).put("angle", p.angle.name).put("file", p.file).put("memo", p.memo).put("front", p.front)
                .put("light", p.light?.toDouble() ?: JSONObject.NULL)
                .put("gravity", p.gravity?.let { floats(it.x, it.y, it.z) } ?: JSONObject.NULL)
                .put("fit", p.fit.run { floats(shiftX, shiftY, scale, turn) })
        })
        .put("cares", data.cares.toJson {
            put("id", it.id).put("name", it.name).put("kind", it.kind.name).put("dose", it.dose).put("startDate", it.startDate).put("endDate", it.endDate)
                .put("everyDays", it.everyDays).put("weekdays", it.weekdays).put("perDay", it.perDay).put("times", it.times)
                .put("stock", it.stock ?: JSONObject.NULL).put("stockDate", it.stockDate).put("perTime", it.perTime)
        })
        .put("checks", data.checks.toJson { put("careId", it.careId).put("date", it.date).put("count", it.count) })
        .put("notes", data.notes.toJson {
            put("date", it.date).put("scalp", it.scalp).put("hair", it.hair).put("shed", it.shed?.name ?: JSONObject.NULL).put("stress", it.stress ?: JSONObject.NULL)
                .put("sleep", it.sleep ?: JSONObject.NULL).put("alcohol", it.alcohol).put("exercise", it.exercise).put("memo", it.memo)
        })
        .toString()

    fun read(text: String): LogData = try {
        val root = JSONObject(text)
        if (root.optString("app") != APP) throw BackupFormatException("이 앱에서 만든 백업 파일이 아니에요")
        if (root.getInt("version") > VERSION) throw BackupFormatException("더 새로운 버전에서 만든 백업이에요. 앱을 업데이트해 주세요")
        LogData(
            root.getJSONArray("photos").map {
                val g = if (it.isNull("gravity")) null else it.getJSONArray("gravity").floats(3)
                val f = it.getJSONArray("fit").floats(4)
                Photo(
                    it.getLong("id"), it.getString("date"), Angle.valueOf(it.getString("angle")), it.getString("file"), it.getString("memo"),
                    g?.let { (x, y, z) -> Gravity(x, y, z) }, if (it.isNull("light")) null else it.getDouble("light").toFloat(), it.getBoolean("front"), Fit(f[0], f[1], f[2], f[3]),
                )
            },
            root.getJSONArray("cares").map {
                Care(
                    it.getLong("id"), it.getString("name"), CareKind.valueOf(it.getString("kind")), it.getString("dose"), it.getString("startDate"), it.getString("endDate"),
                    it.getInt("everyDays"), it.getInt("weekdays"), it.getInt("perDay"), it.getString("times"), it.intOrNull("stock"), it.getString("stockDate"), it.getInt("perTime"),
                )
            },
            root.getJSONArray("checks").map { Check(it.getLong("careId"), it.getString("date"), it.getInt("count")) },
            root.getJSONArray("notes").map {
                Note(
                    it.getString("date"), it.getString("scalp"), it.getString("hair"), if (it.isNull("shed")) null else Shed.valueOf(it.getString("shed")), it.intOrNull("stress"),
                    if (it.isNull("sleep")) null else it.getDouble("sleep"), it.getBoolean("alcohol"), it.getBoolean("exercise"), it.getString("memo"),
                )
            },
        ).also(::check)
    } catch (e: JSONException) {
        throw BackupFormatException("백업 파일이 깨졌거나 다른 파일이에요")
    } catch (e: IllegalArgumentException) {
        throw BackupFormatException("백업 파일의 내용이 올바르지 않아요")
    }

    private fun check(data: LogData) {
        fun distinct(keys: List<Any>) = require(keys.toSet().size == keys.size)
        fun blankOrDate(date: String) = date.isEmpty() || DateInput.isValid(date)
        distinct(data.photos.map { it.id }); distinct(data.photos.map { it.file }); distinct(data.cares.map { it.id })
        distinct(data.checks.map { it.careId to it.date }); distinct(data.notes.map { it.date })
        val cares = data.cares.map { it.id }.toSet()
        // 파일 이름에 경로가 섞이면 사진 폴더 밖에 쓰게 된다.
        require(data.photos.all { it.id > 0 && DateInput.isValid(it.date) && FILE_NAME.matches(it.file) && it.fit.scale in 0.1f..10f })
        require(data.cares.all { c ->
            c.id > 0 && c.name.isNotBlank() && blankOrDate(c.startDate) && blankOrDate(c.endDate) && blankOrDate(c.stockDate) && c.everyDays in 0..366 && c.weekdays in 0..127 &&
                c.perDay in 1..9 && c.perTime in 1..99 && (c.stock ?: 0) >= 0 && (c.stock == null || c.stockDate.isNotEmpty()) && c.timeList.all { Times.isValid(it) }
        })
        require(data.checks.all { it.careId in cares && DateInput.isValid(it.date) && it.count > 0 })
        require(data.notes.all { DateInput.isValid(it.date) && (it.stress ?: 1) in 1..5 && (it.sleep ?: 0.0) in 0.0..24.0 })
    }

    private fun floats(vararg values: Float) = JSONArray().also { a -> values.forEach { a.put(it.toDouble()) } }
    private fun JSONArray.floats(size: Int): List<Float> { require(length() == size); return List(size) { getDouble(it).toFloat() } }
    private fun <T> List<T>.toJson(fill: JSONObject.(T) -> JSONObject): JSONArray = JSONArray().also { array -> forEach { array.put(JSONObject().fill(it)) } }
    private fun <T> JSONArray.map(read: (JSONObject) -> T): List<T> = List(length()) { read(getJSONObject(it)) }
    private fun JSONObject.intOrNull(key: String): Int? = if (isNull(key)) null else getInt(key)
}
