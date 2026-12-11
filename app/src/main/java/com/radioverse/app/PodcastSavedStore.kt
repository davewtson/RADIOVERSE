package com.radioverse.app

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/** Durable local store for podcast favourites. SQLite is the single source of truth. */
class PodcastSavedStore(context: Context) : SQLiteOpenHelper(context, "radioverse_podcasts.db", null, 1) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("""CREATE TABLE saved_shows (
            id TEXT PRIMARY KEY NOT NULL,
            title TEXT NOT NULL,
            publisher TEXT NOT NULL,
            artwork_url TEXT NOT NULL,
            feed_url TEXT NOT NULL,
            country TEXT NOT NULL
        )""")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

    @Synchronized
    fun all(): List<PodcastShow> {
        val result = mutableListOf<PodcastShow>()
        readableDatabase.query("saved_shows", null, null, null, null, null, "title COLLATE NOCASE").use { cursor ->
            while (cursor.moveToNext()) {
                result += PodcastShow(
                    cursor.getString(cursor.getColumnIndexOrThrow("id")),
                    cursor.getString(cursor.getColumnIndexOrThrow("title")),
                    cursor.getString(cursor.getColumnIndexOrThrow("publisher")),
                    cursor.getString(cursor.getColumnIndexOrThrow("artwork_url")),
                    cursor.getString(cursor.getColumnIndexOrThrow("feed_url")),
                    cursor.getString(cursor.getColumnIndexOrThrow("country"))
                )
            }
        }
        return result
    }

    @Synchronized
    fun save(show: PodcastShow) {
        val values = ContentValues().apply {
            put("id", show.id); put("title", show.title); put("publisher", show.publisher)
            put("artwork_url", show.artworkUrl); put("feed_url", show.feedUrl); put("country", show.country)
        }
        writableDatabase.insertWithOnConflict("saved_shows", null, values, SQLiteDatabase.CONFLICT_REPLACE)
    }

    @Synchronized
    fun remove(id: String) {
        writableDatabase.delete("saved_shows", "id = ?", arrayOf(id))
    }

    @Synchronized
    fun replaceAll(shows: List<PodcastShow>) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete("saved_shows", null, null)
            shows.forEach { show ->
                val values = ContentValues().apply {
                    put("id", show.id); put("title", show.title); put("publisher", show.publisher)
                    put("artwork_url", show.artworkUrl); put("feed_url", show.feedUrl); put("country", show.country)
                }
                db.insertWithOnConflict("saved_shows", null, values, SQLiteDatabase.CONFLICT_REPLACE)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }
}
