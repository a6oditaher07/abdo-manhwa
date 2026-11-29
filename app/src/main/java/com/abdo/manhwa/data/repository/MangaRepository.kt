package com.abdo.manhwa.data.repository

import android.content.Context
import android.net.Uri
import com.abdo.manhwa.data.local.AppDatabase
import com.abdo.manhwa.data.local.entity.ChapterEntity
import com.abdo.manhwa.data.local.entity.MangaEntity
import com.abdo.manhwa.util.NaturalOrderComparator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import java.io.File
import kotlinx.coroutines.withContext

/** مفتاح مقارنة موحّد للعناوين (يتجاهل المسافات الزائدة وحالة الأحرف) */
fun normalizeTitleKey(title: String): String =
    title.trim().replace(Regex("\\s+"), " ").lowercase()

/** عنصر وسيط يمثل فصلاً تم اختياره في شاشة الإضافة قبل التأكيد والحفظ النهائي */
data class PickedChapter(
    val uri: Uri,
    val displayName: String,
    val title: String
)

/** عدد صور فصل محمّل من الإنترنت (null = فصل SingleFile قديم لا يمكن عدّ صوره) */
data class ChapterHealth(val title: String, val images: Int?)

class MangaRepository(context: Context) {

    private val db = AppDatabase.getInstance(context)
    private val mangaDao = db.mangaDao()
    private val chapterDao = db.chapterDao()
    private val fileStorage = FileStorageManager(context)

    fun observeLibrary(): Flow<List<MangaEntity>> = mangaDao.observeAll()

    fun observeManga(mangaId: Long): Flow<MangaEntity?> = mangaDao.observeById(mangaId)

    fun observeChapters(mangaId: Long): Flow<List<ChapterEntity>> = chapterDao.observeByManga(mangaId)

    fun observeChapter(chapterId: Long): Flow<ChapterEntity?> = chapterDao.observeById(chapterId)

    suspend fun getManga(mangaId: Long): MangaEntity? = withContext(Dispatchers.IO) { mangaDao.getById(mangaId) }

    suspend fun getChapter(chapterId: Long): ChapterEntity? = withContext(Dispatchers.IO) { chapterDao.getById(chapterId) }

    suspend fun getChapters(mangaId: Long): List<ChapterEntity> = withContext(Dispatchers.IO) { chapterDao.getByManga(mangaId) }

    suspend fun chapterCounts(mangaId: Long): Pair<Int, Int> = withContext(Dispatchers.IO) {
        chapterDao.countForManga(mangaId) to chapterDao.countReadForManga(mangaId)
    }

    /** يرتب قائمة الفصول المختارة ترتيباً طبيعياً حسب الرقم الموجود في اسم الملف */
    fun sortChaptersNaturally(chapters: List<PickedChapter>): List<PickedChapter> {
        return chapters.sortedWith(compareBy(NaturalOrderComparator) { it.displayName })
    }

    /**
     * ينشئ مانهوا جديدة كاملة: ينسخ الغلاف والفصول إلى التخزين الداخلي ثم يحفظ كل شيء في قاعدة البيانات.
     * onProgress يُستدعى بنسبة مئوية من 0 إلى 1 أثناء نسخ الفصول.
     */
    suspend fun createManga(
        title: String,
        description: String,
        coverUri: Uri?,
        chapters: List<PickedChapter>,
        onProgress: (Float) -> Unit
    ): Long = withContext(Dispatchers.IO) {
        val mangaId = mangaDao.insert(
            MangaEntity(title = title, description = description, coverPath = null)
        )
        val folderName = fileStorage.folderNameFor(mangaId)

        val coverPath = coverUri?.let { fileStorage.copyCoverImage(folderName, it) }

        val entities = mutableListOf<ChapterEntity>()
        chapters.forEachIndexed { index, picked ->
            val path = fileStorage.copyChapterFile(folderName, picked.uri, picked.displayName)
            if (path != null) {
                entities.add(
                    ChapterEntity(
                        mangaId = mangaId,
                        title = picked.title,
                        filePath = path,
                        orderIndex = index
                    )
                )
            }
            onProgress((index + 1) / chapters.size.toFloat())
        }
        chapterDao.insertAll(entities)

        if (coverPath != null) {
            mangaDao.update(mangaDao.getById(mangaId)!!.copy(coverPath = coverPath))
        }
        mangaId
    }

    /** يضيف فصولاً جديدة إلى مانهوا موجودة مسبقاً، مستأنفاً الترقيم من آخر فصل محفوظ */
    suspend fun addChaptersToExisting(
        mangaId: Long,
        chapters: List<PickedChapter>,
        onProgress: (Float) -> Unit
    ) = withContext(Dispatchers.IO) {
        val folderName = fileStorage.folderNameFor(mangaId)
        val startIndex = (chapterDao.getMaxOrderIndex(mangaId) ?: -1) + 1
        val entities = mutableListOf<ChapterEntity>()
        chapters.forEachIndexed { i, picked ->
            val path = fileStorage.copyChapterFile(folderName, picked.uri, picked.displayName)
            if (path != null) {
                entities.add(
                    ChapterEntity(
                        mangaId = mangaId,
                        title = picked.title,
                        filePath = path,
                        orderIndex = startIndex + i
                    )
                )
            }
            onProgress((i + 1) / chapters.size.toFloat())
        }
        chapterDao.insertAll(entities)
    }

    suspend fun updateMangaInfo(manga: MangaEntity, newCoverUri: Uri?) = withContext(Dispatchers.IO) {
        var updated = manga
        if (newCoverUri != null) {
            val folderName = fileStorage.folderNameFor(manga.id)
            val newPath = fileStorage.copyCoverImage(folderName, newCoverUri)
            if (newPath != null) updated = updated.copy(coverPath = newPath)
        }
        mangaDao.update(updated)
    }

    suspend fun toggleFavorite(manga: MangaEntity) = withContext(Dispatchers.IO) {
        mangaDao.update(manga.copy(isFavorite = !manga.isFavorite))
    }

    suspend fun deleteManga(manga: MangaEntity) = withContext(Dispatchers.IO) {
        mangaDao.delete(manga)
        fileStorage.deleteMangaFolder(fileStorage.folderNameFor(manga.id))
    }

    suspend fun markChapterRead(chapter: ChapterEntity) = withContext(Dispatchers.IO) {
        chapterDao.update(chapter.copy(isRead = true, scrollPercent = 1f))
    }

    suspend fun saveReadingProgress(mangaId: Long, chapter: ChapterEntity, scrollPercent: Float) = withContext(Dispatchers.IO) {
        val markRead = scrollPercent >= 0.97f
        chapterDao.update(chapter.copy(scrollPercent = scrollPercent, isRead = chapter.isRead || markRead))
        mangaDao.updateLastRead(mangaId, chapter.id, scrollPercent, System.currentTimeMillis())
    }

    suspend fun getNextChapter(mangaId: Long, currentOrder: Int): ChapterEntity? =
        withContext(Dispatchers.IO) { chapterDao.getNextChapter(mangaId, currentOrder) }

    suspend fun getPreviousChapter(mangaId: Long, currentOrder: Int): ChapterEntity? =
        withContext(Dispatchers.IO) { chapterDao.getPreviousChapter(mangaId, currentOrder) }

    suspend fun reorderChapters(chapters: List<ChapterEntity>) = withContext(Dispatchers.IO) {
        chapterDao.updateAll(chapters.mapIndexed { index, c -> c.copy(orderIndex = index) })
    }

    suspend fun deleteChapter(chapter: ChapterEntity) = withContext(Dispatchers.IO) {
        chapterDao.delete(chapter)
    }

    /** يحذف الفصل من المكتبة ومن التخزين (مجلد الفصل المحمّل أو ملف HTML) */
    suspend fun deleteChapterWithFiles(chapter: ChapterEntity) = withContext(Dispatchers.IO) {
        val path: String? = chapter.filePath
        chapterDao.delete(chapter)
        if (!path.isNullOrBlank()) {
            val file = File(path)
            val dir = file.parentFile
            if (file.name == "index.html" && dir != null && dir.name.startsWith("dl_")) {
                dir.deleteRecursively()
            } else {
                file.delete()
            }
        }
    }

    fun chapterFileExists(path: String?) = fileStorage.fileExists(path)

    // ───────────────────────── استيراد الفصول المحمّلة من الإنترنت ─────────────────────────

    suspend fun findMangaByTitle(title: String): MangaEntity? = withContext(Dispatchers.IO) {
        findByTitleInternal(title)
    }

    private suspend fun findByTitleInternal(title: String): MangaEntity? {
        val key = normalizeTitleKey(title)
        return mangaDao.observeAll().first().firstOrNull { normalizeTitleKey(it.title) == key }
    }

    private fun imageCountOf(path: String?): Int? {
        if (path.isNullOrBlank()) return null
        val file = File(path)
        val dir = file.parentFile ?: return null
        if (file.name != "index.html" || !dir.name.startsWith("dl_")) return null
        return dir.listFiles()?.count { it.isFile && it.name != "index.html" && !it.name.endsWith(".part") }
    }

    /** عدد الصور لكل فصل محمّل من المانهوا (للتحقق من الفصول الناقصة) */
    suspend fun chapterHealth(mangaTitle: String): List<ChapterHealth> = withContext(Dispatchers.IO) {
        val manga = findByTitleInternal(mangaTitle) ?: return@withContext emptyList()
        chapterDao.getByManga(manga.id).map { ChapterHealth(it.title, imageCountOf(it.filePath)) }
    }

    /** العدد المعتاد لصور الفصل في هذه المانهوا (الوسيط)، أو null إن لم تتوفر 3 فصول محمّلة على الأقل */
    suspend fun typicalImageCount(mangaTitle: String): Int? {
        val counts = chapterHealth(mangaTitle).mapNotNull { it.images }.filter { it > 0 }.sorted()
        return if (counts.size >= 3) counts[counts.size / 2] else null
    }

    /** عناوين الفصول الموجودة فعلاً في المكتبة لمانهوا بهذا الاسم (فارغة إن لم توجد المانهوا) */
    suspend fun downloadedChapterKeys(mangaTitle: String): Set<String> = withContext(Dispatchers.IO) {
        val manga = findByTitleInternal(mangaTitle) ?: return@withContext emptySet()
        chapterDao.getByManga(manga.id).map { normalizeTitleKey(it.title) }.toSet()
    }

    /**
     * يضيف فصلاً محمّلاً إلى المكتبة: ينشئ المانهوا (بغلافها ونبذتها) إن لم تكن موجودة،
     * وينقل مجلد الفصل إلى مجلد المانهوا، ثم يعيد ترتيب الفصول ترتيباً طبيعياً.
     * يُعيد معرّف المانهوا.
     */
    suspend fun importDownloadedChapter(
        mangaTitle: String,
        description: String,
        coverFile: File?,
        chapterTitle: String,
        stagingDir: File,
        dirName: String
    ): Long = withContext(Dispatchers.IO) {
        val existing = findByTitleInternal(mangaTitle)
        val mangaId = existing?.id ?: mangaDao.insert(
            MangaEntity(title = mangaTitle.trim(), description = description, coverPath = null)
        )
        val folder = fileStorage.folderNameFor(mangaId)

        if (coverFile != null && existing?.coverPath == null) {
            val coverPath = fileStorage.copyCoverFile(folder, coverFile)
            if (coverPath != null) {
                mangaDao.getById(mangaId)?.let { mangaDao.update(it.copy(coverPath = coverPath)) }
            }
        }

        // مانهوا موجودة بلا نبذة (مثلاً أُضيفت سابقاً بدونها): نكمل النبذة الآن
        if (existing != null && existing.description.isBlank() && description.isNotBlank()) {
            mangaDao.getById(mangaId)?.let { mangaDao.update(it.copy(description = description)) }
        }

        val target = fileStorage.importChapterDirectory(folder, stagingDir, dirName)
            ?: throw IllegalStateException("تعذّر حفظ مجلد الفصل")
        val htmlPath = File(target, "index.html").absolutePath

        val chapters = chapterDao.getByManga(mangaId)
        val duplicate = chapters.firstOrNull { normalizeTitleKey(it.title) == normalizeTitleKey(chapterTitle) }
        if (duplicate != null) {
            // الفصل موجود (مثلاً نسخة SingleFile قديمة): نستبدل مساره بالنسخة المحمّلة
            val oldPath: String? = duplicate.filePath
            chapterDao.update(duplicate.copy(filePath = htmlPath))
            // نظّف مجلد النسخة القديمة (محمّلة سابقاً) إن كان مختلفاً عن الجديد
            val oldDir = oldPath?.let { File(it).parentFile }
            if (oldDir != null && oldDir.name.startsWith("dl_") && oldDir.absolutePath != target.absolutePath) {
                oldDir.deleteRecursively()
            }
        } else {
            val nextIndex = (chapters.maxOfOrNull { it.orderIndex } ?: -1) + 1
            chapterDao.insertAll(
                listOf(ChapterEntity(mangaId = mangaId, title = chapterTitle, filePath = htmlPath, orderIndex = nextIndex))
            )
            val sorted = chapterDao.getByManga(mangaId)
                .sortedWith(compareBy(NaturalOrderComparator) { it.title })
            chapterDao.updateAll(sorted.mapIndexed { index, c -> c.copy(orderIndex = index) })
        }
        mangaId
    }
}
