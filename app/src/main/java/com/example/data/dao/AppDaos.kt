package com.example.data.dao

import androidx.room.*
import com.example.data.model.*
import kotlinx.coroutines.flow.Flow

@Dao
interface StudyResourceDao {
    @Query("SELECT * FROM study_resources ORDER BY subject, title")
    fun getAllResources(): Flow<List<StudyResource>>

    @Query("SELECT * FROM study_resources WHERE grade = :grade ORDER BY subject")
    fun getResourcesForGrade(grade: String): Flow<List<StudyResource>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertResource(resource: StudyResource)

    @Update
    suspend fun updateResource(resource: StudyResource)

    @Query("UPDATE study_resources SET isDownloaded = :isDownloaded WHERE id = :id")
    suspend fun updateDownloadStatus(id: Int, isDownloaded: Boolean)
}

@Dao
interface QuizDao {
    @Query("SELECT * FROM quizzes")
    fun getAllQuizzes(): Flow<List<Quiz>>

    @Query("SELECT * FROM quizzes WHERE grade = :grade")
    fun getQuizzesForGrade(grade: String): Flow<List<Quiz>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertQuiz(quiz: Quiz): Long

    @Update
    suspend fun updateQuiz(quiz: Quiz)

    @Delete
    suspend fun deleteQuiz(quiz: Quiz)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertQuestion(question: QuizQuestion)

    @Update
    suspend fun updateQuestion(question: QuizQuestion)

    @Delete
    suspend fun deleteQuestion(question: QuizQuestion)

    @Query("DELETE FROM quiz_questions WHERE quizId = :quizId")
    suspend fun deleteQuestionsForQuiz(quizId: Int)

    @Query("SELECT * FROM quiz_questions WHERE quizId = :quizId")
    fun getQuestionsForQuiz(quizId: Int): Flow<List<QuizQuestion>>

    @Query("SELECT * FROM quiz_questions WHERE quizId = :quizId")
    suspend fun getQuestionsForQuizDirect(quizId: Int): List<QuizQuestion>
}

@Dao
interface QuizAttemptDao {
    @Query("SELECT * FROM quiz_attempts ORDER BY timestamp DESC")
    fun getAllAttempts(): Flow<List<QuizAttempt>>

    @Query("SELECT * FROM quiz_attempts WHERE studentName = :studentName ORDER BY timestamp DESC")
    fun getAttemptsForStudent(studentName: String): Flow<List<QuizAttempt>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAttempt(attempt: QuizAttempt)
}

@Dao
interface HomeworkDao {
    @Query("SELECT * FROM homeworks ORDER BY timestamp DESC")
    fun getAllHomeworks(): Flow<List<Homework>>

    @Query("SELECT * FROM homeworks WHERE grade = :grade ORDER BY timestamp DESC")
    fun getHomeworksForGrade(grade: String): Flow<List<Homework>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHomework(homework: Homework)
}

@Dao
interface ParentAlertDao {
    @Query("SELECT * FROM parent_alerts ORDER BY timestamp DESC")
    fun getAllAlerts(): Flow<List<ParentAlert>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAlert(alert: ParentAlert)
}

@Dao
interface ClassMessageDao {
    @Query("SELECT * FROM classroom_messages WHERE subject = :subject AND grade = :grade ORDER BY timestamp ASC")
    fun getMessagesForClass(subject: String, grade: String): Flow<List<ClassMessage>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: ClassMessage)
}

@Dao
interface GalleryDao {
    @Query("SELECT * FROM gallery_media ORDER BY timestamp DESC")
    fun getAllMedia(): Flow<List<GalleryMedia>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMedia(media: GalleryMedia)

    @Delete
    suspend fun deleteMedia(media: GalleryMedia)
}
