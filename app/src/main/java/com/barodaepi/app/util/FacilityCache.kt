package com.barodaepi.app.util

import android.content.Context
import android.util.Log
import com.barodaepi.app.data.model.FacilityItem
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * 시설 마커 데이터를 로컬 파일에 JSON 으로 캐시.
 *
 * - 온라인에서 로드한 시설 데이터를 저장
 * - 오프라인 모드에서 저장된 시설 마커를 복원
 * - 카테고리별 개별 파일 (쉽게 삭제 가능)
 */
object FacilityCache {

    private const val TAG = "FacilityCache"
    private const val DIR_NAME = "facility_cache"
    private val gson = Gson()

    private fun cacheDir(context: Context): File {
        val dir = File(context.filesDir, DIR_NAME)
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    private fun fileFor(context: Context, category: String): File =
        File(cacheDir(context), "facilities_${category}.json")

    /** 카테고리별 시설 데이터 저장 */
    suspend fun save(
        context: Context,
        category: String,
        items: List<FacilityItem>
    ) = withContext(Dispatchers.IO) {
        try {
            val json = gson.toJson(items)
            fileFor(context, category).writeText(json, Charsets.UTF_8)
            Log.d(TAG, "✓ $category ${items.size}개 캐시 저장")
        } catch (e: Exception) {
            Log.e(TAG, "$category 캐시 저장 실패", e)
        }
    }

    /** 카테고리별 시설 데이터 로드 */
    suspend fun load(
        context: Context,
        category: String
    ): List<FacilityItem> = withContext(Dispatchers.IO) {
        try {
            val file = fileFor(context, category)
            if (!file.exists()) return@withContext emptyList()
            val json = file.readText(Charsets.UTF_8)
            val type = object : TypeToken<List<FacilityItem>>() {}.type
            val list: List<FacilityItem> = gson.fromJson(json, type)
            Log.d(TAG, "✓ $category ${list.size}개 캐시 로드")
            list
        } catch (e: Exception) {
            Log.e(TAG, "$category 캐시 로드 실패", e)
            emptyList()
        }
    }

    /** 특정 카테고리 캐시 삭제 */
    fun delete(context: Context, category: String) {
        try {
            fileFor(context, category).delete()
        } catch (_: Exception) { }
    }

    /** 전체 캐시 삭제 */
    fun clearAll(context: Context) {
        try {
            cacheDir(context).listFiles()?.forEach { it.delete() }
        } catch (_: Exception) { }
    }

    /** 캐시된 카테고리 목록 */
    fun getCachedCategories(context: Context): List<String> {
        return try {
            cacheDir(context).listFiles()
                ?.filter { it.name.startsWith("facilities_") && it.name.endsWith(".json") }
                ?.map { it.name.removePrefix("facilities_").removeSuffix(".json") }
                ?: emptyList()
        } catch (_: Exception) { emptyList() }
    }

    /** 전체 캐시 용량 (bytes) */
    fun totalCacheSize(context: Context): Long {
        return try {
            cacheDir(context).listFiles()?.sumOf { it.length() } ?: 0L
        } catch (_: Exception) { 0L }
    }

    /** 가장 최근 캐시 저장 시간 (밀리초, 없으면 0) */
    fun lastSavedTime(context: Context): Long {
        return try {
            cacheDir(context).listFiles()
                ?.filter { it.name.endsWith(".json") }
                ?.maxOfOrNull { it.lastModified() } ?: 0L
        } catch (_: Exception) { 0L }
    }

    /** 캐시 신선도 문자열 (예: "2시간 전 저장") */
    fun freshnessText(context: Context): String {
        val lastTime = lastSavedTime(context)
        if (lastTime == 0L) return "저장된 데이터 없음"
        val diffMs = System.currentTimeMillis() - lastTime
        val diffMin = diffMs / 60_000
        return when {
            diffMin < 1 -> "방금 저장"
            diffMin < 60 -> "${diffMin}분 전 저장"
            diffMin < 1440 -> "${diffMin / 60}시간 전 저장"
            else -> "${diffMin / 1440}일 전 저장"
        }
    }
}
