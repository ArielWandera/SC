package com.sentecheck.v2.data.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index

@Entity(
    tableName = "person_categories",
    primaryKeys = ["person_id", "category_id"],
    foreignKeys = [
        ForeignKey(
            entity        = Person::class,
            parentColumns = ["id"],
            childColumns  = ["person_id"],
            onDelete      = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity        = Category::class,
            parentColumns = ["id"],
            childColumns  = ["category_id"],
            onDelete      = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["person_id"]),
        Index(value = ["category_id"])
    ]
)
data class PersonCategory(
    @ColumnInfo(name = "person_id")   val personId: Long,
    @ColumnInfo(name = "category_id") val categoryId: Long
)
