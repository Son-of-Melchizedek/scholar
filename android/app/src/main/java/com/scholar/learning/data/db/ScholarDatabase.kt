package com.scholar.learning.data.db

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.Update
import com.scholar.learning.data.model.ChatMessageEntity
import com.scholar.learning.data.model.CourseEntity
import com.scholar.learning.data.model.LessonEntity
import com.scholar.learning.data.model.NoteEntity
import com.scholar.learning.data.model.ReviewItemEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CourseDao {
    @Query("SELECT * FROM courses ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<CourseEntity>>

    @Query("SELECT * FROM courses WHERE id = :id")
    fun observeById(id: Long): Flow<CourseEntity?>

    @Query("SELECT * FROM courses WHERE id = :id")
    suspend fun getById(id: Long): CourseEntity?

    @Query("SELECT * FROM courses WHERE status = 'COMPLETED' ORDER BY updatedAt DESC")
    fun observeCompleted(): Flow<List<CourseEntity>>

    @Query("SELECT COUNT(*) FROM courses")
    suspend fun count(): Int

    @Query("SELECT COUNT(*) FROM courses WHERE status = 'COMPLETED'")
    suspend fun completedCount(): Int

    @Query("UPDATE courses SET completedLessons = :completed, totalLessons = :total, updatedAt = :ts WHERE id = :id")
    suspend fun updateProgress(id: Long, completed: Int, total: Int, ts: Long = System.currentTimeMillis())

    @Query("UPDATE courses SET status = 'COMPLETED', updatedAt = :ts WHERE id = :id")
    suspend fun markCompleted(id: Long, ts: Long = System.currentTimeMillis())

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(course: CourseEntity): Long

    @Delete
    suspend fun delete(course: CourseEntity)
}

@Dao
interface LessonDao {
    @Query("SELECT * FROM lessons WHERE courseId = :courseId ORDER BY moduleIndex ASC, lessonIndex ASC")
    fun observeForCourse(courseId: Long): Flow<List<LessonEntity>>

    @Query("SELECT * FROM lessons WHERE courseId = :courseId ORDER BY moduleIndex ASC, lessonIndex ASC")
    suspend fun listForCourse(courseId: Long): List<LessonEntity>

    @Query("SELECT * FROM lessons WHERE id = :id")
    suspend fun getById(id: Long): LessonEntity?

    @Query("SELECT * FROM lessons WHERE courseId = :courseId AND state != 'COMPLETED' ORDER BY moduleIndex ASC, lessonIndex ASC LIMIT 1")
    suspend fun nextIncomplete(courseId: Long): LessonEntity?

    @Query("SELECT COUNT(*) FROM lessons WHERE courseId = :courseId AND state = 'COMPLETED'")
    suspend fun completedCount(courseId: Long): Int

    @Query("SELECT COUNT(*) FROM lessons WHERE courseId = :courseId")
    suspend fun totalCount(courseId: Long): Int

    @Query("UPDATE lessons SET state = :state WHERE id = :id")
    suspend fun setState(id: Long, state: com.scholar.learning.data.model.NodeState)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(lessons: List<LessonEntity>)

    @Query("DELETE FROM lessons WHERE courseId = :courseId")
    suspend fun deleteForCourse(courseId: Long)
}

@Dao
interface ReviewDao {
    @Query("SELECT * FROM review_items WHERE id = :id")
    suspend fun getById(id: Long): ReviewItemEntity?

    @Query("SELECT * FROM review_items WHERE dueAt <= :now ORDER BY dueAt ASC")
    fun observeDue(now: Long): Flow<List<ReviewItemEntity>>

    @Query("SELECT * FROM review_items WHERE dueAt <= :now ORDER BY dueAt ASC")
    suspend fun due(now: Long): List<ReviewItemEntity>

    @Query("SELECT * FROM review_items WHERE confidence <= 1 ORDER BY dueAt ASC")
    fun observeWeak(): Flow<List<ReviewItemEntity>>

    @Query("SELECT * FROM review_items WHERE cardType = 'saved' OR lessonId = :lessonId ORDER BY createdAt DESC")
    fun observeSaved(lessonId: Long = 0): Flow<List<ReviewItemEntity>>

    @Query("SELECT * FROM review_items WHERE confidence = 3 ORDER BY lastReviewedAt DESC")
    fun observeMastered(): Flow<List<ReviewItemEntity>>

    @Query("UPDATE review_items SET confidence = :confidence, intervalDays = :intervalDays, dueAt = :dueAt, lastReviewedAt = :now WHERE id = :id")
    suspend fun grade(id: Long, confidence: Int, intervalDays: Int, dueAt: Long, now: Long = System.currentTimeMillis())

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: ReviewItemEntity): Long

    @Delete
    suspend fun delete(item: ReviewItemEntity)
}

@Dao
interface NoteDao {
    @Query("SELECT * FROM notes WHERE courseId = :courseId ORDER BY createdAt DESC")
    fun observeForCourse(courseId: Long): Flow<List<NoteEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(note: NoteEntity): Long

    @Delete
    suspend fun delete(note: NoteEntity)
}

@Dao
interface ChatDao {
    /**
     * Newest 200 messages, oldest→newest for display. Ordered by id (monotonic,
     * unique) so tied timestamps can never flip the user/assistant order.
     */
    @Query("SELECT * FROM chat_messages WHERE id IN (SELECT id FROM chat_messages ORDER BY id DESC LIMIT 200) ORDER BY id ASC")
    fun observeRecent(): Flow<List<ChatMessageEntity>>

    @Insert
    suspend fun insert(message: ChatMessageEntity): Long

    /** Drop rows beyond the newest 200 so history can't grow unbounded. */
    @Query("DELETE FROM chat_messages WHERE id NOT IN (SELECT id FROM chat_messages ORDER BY id DESC LIMIT 200)")
    suspend fun prune()

    @Query("DELETE FROM chat_messages")
    suspend fun clear()
}

@Database(
    entities = [
        CourseEntity::class,
        LessonEntity::class,
        ReviewItemEntity::class,
        NoteEntity::class,
        ChatMessageEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class ScholarDatabase : RoomDatabase() {
    abstract fun courseDao(): CourseDao
    abstract fun lessonDao(): LessonDao
    abstract fun reviewDao(): ReviewDao
    abstract fun noteDao(): NoteDao
    abstract fun chatDao(): ChatDao

    companion object {
        const val NAME = "scholar.db"

        @Volatile
        private var instance: ScholarDatabase? = null

        fun get(context: android.content.Context): ScholarDatabase =
            instance ?: synchronized(this) {
                instance ?: androidx.room.Room.databaseBuilder(
                    context.applicationContext,
                    ScholarDatabase::class.java,
                    NAME
                ).build().also { instance = it }
            }
    }
}
