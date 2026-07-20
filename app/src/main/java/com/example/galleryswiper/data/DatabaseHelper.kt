package com.example.galleryswiper.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

class DatabaseHelper(context: Context) : SQLiteOpenHelper(context, DATABASE_NAME, null, DATABASE_VERSION) {

    companion object {
        private const val DATABASE_NAME = "gallery_swiper.db"
        private const val DATABASE_VERSION = 1

        private const val TABLE_BIN = "recycle_bin"
        private const val KEY_ID = "id"
        private const val KEY_URI = "uri_string"
        private const val KEY_NAME = "name"
        private const val KEY_SIZE = "size"
        private const val KEY_ADDED_AT = "added_at"
    }

    override fun onCreate(db: SQLiteDatabase) {
        val createTable = ("CREATE TABLE $TABLE_BIN ("
                + "$KEY_ID INTEGER PRIMARY KEY,"
                + "$KEY_URI TEXT,"
                + "$KEY_NAME TEXT,"
                + "$KEY_SIZE INTEGER,"
                + "$KEY_ADDED_AT INTEGER)")
        db.execSQL(createTable)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("DROP TABLE IF EXISTS $TABLE_BIN")
        onCreate(db)
    }

    fun insertBinItem(item: BinItem): Boolean {
        val db = this.writableDatabase
        val values = ContentValues().apply {
            put(KEY_ID, item.id)
            put(KEY_URI, item.uriString)
            put(KEY_NAME, item.name)
            put(KEY_SIZE, item.size)
            put(KEY_ADDED_AT, item.addedAt)
        }
        val result = db.insertWithOnConflict(TABLE_BIN, null, values, SQLiteDatabase.CONFLICT_REPLACE)
        return result != -1L
    }

    fun deleteBinItem(id: Long): Boolean {
        val db = this.writableDatabase
        val result = db.delete(TABLE_BIN, "$KEY_ID = ?", arrayOf(id.toString()))
        return result > 0
    }

    fun isItemBinned(id: Long): Boolean {
        val db = this.readableDatabase
        val cursor = db.query(
            TABLE_BIN,
            arrayOf(KEY_ID),
            "$KEY_ID = ?",
            arrayOf(id.toString()),
            null, null, null
        )
        val exists = cursor.count > 0
        cursor.close()
        return exists
    }

    fun getAllBinItems(): List<BinItem> {
        val list = mutableListOf<BinItem>()
        val db = this.readableDatabase
        val cursor = db.query(TABLE_BIN, null, null, null, null, null, "$KEY_ADDED_AT DESC")
        
        if (cursor.moveToFirst()) {
            val idIndex = cursor.getColumnIndexOrThrow(KEY_ID)
            val uriIndex = cursor.getColumnIndexOrThrow(KEY_URI)
            val nameIndex = cursor.getColumnIndexOrThrow(KEY_NAME)
            val sizeIndex = cursor.getColumnIndexOrThrow(KEY_SIZE)
            val addedAtIndex = cursor.getColumnIndexOrThrow(KEY_ADDED_AT)
            
            do {
                list.add(
                    BinItem(
                        id = cursor.getLong(idIndex),
                        uriString = cursor.getString(uriIndex),
                        name = cursor.getString(nameIndex),
                        size = cursor.getLong(sizeIndex),
                        addedAt = cursor.getLong(addedAtIndex)
                    )
                )
            } while (cursor.moveToNext())
        }
        cursor.close()
        return list
    }

    fun getExpiredBinItems(retentionPeriodMs: Long): List<BinItem> {
        val list = mutableListOf<BinItem>()
        val db = this.readableDatabase
        val expirationTime = System.currentTimeMillis() - retentionPeriodMs
        val cursor = db.query(
            TABLE_BIN,
            null,
            "$KEY_ADDED_AT <= ?",
            arrayOf(expirationTime.toString()),
            null, null, null
        )

        if (cursor.moveToFirst()) {
            val idIndex = cursor.getColumnIndexOrThrow(KEY_ID)
            val uriIndex = cursor.getColumnIndexOrThrow(KEY_URI)
            val nameIndex = cursor.getColumnIndexOrThrow(KEY_NAME)
            val sizeIndex = cursor.getColumnIndexOrThrow(KEY_SIZE)
            val addedAtIndex = cursor.getColumnIndexOrThrow(KEY_ADDED_AT)

            do {
                list.add(
                    BinItem(
                        id = cursor.getLong(idIndex),
                        uriString = cursor.getString(uriIndex),
                        name = cursor.getString(nameIndex),
                        size = cursor.getLong(sizeIndex),
                        addedAt = cursor.getLong(addedAtIndex)
                    )
                )
            } while (cursor.moveToNext())
        }
        cursor.close()
        return list
    }

    fun clearAll() {
        val db = this.writableDatabase
        db.delete(TABLE_BIN, null, null)
    }
}
