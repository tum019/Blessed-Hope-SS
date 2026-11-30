package com.example.data.database

import androidx.room.Database
import androidx.room.RoomDatabase
import com.example.data.model.*
import com.example.data.dao.*

@Database(
    entities = [
        StudyResource::class,
        Quiz::class,
        QuizQuestion::class,
        QuizAttempt::class,
        Homework::class,
        ParentAlert::class,
        ClassMessage::class,
        GalleryMedia::class
    ],
    version = 2,
    exportSchema = false
)
abstract class SchoolDatabase : RoomDatabase() {
    abstract fun studyResourceDao(): StudyResourceDao
    abstract fun quizDao(): QuizDao
    abstract fun quizAttemptDao(): QuizAttemptDao
    abstract fun homeworkDao(): HomeworkDao
    abstract fun parentAlertDao(): ParentAlertDao
    abstract fun classMessageDao(): ClassMessageDao
    abstract fun galleryDao(): GalleryDao
}
