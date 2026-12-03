package com.qrsafepro.app.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Une ligne de l'historique. Les listes (redirections, constats) sont stockées en texte
 * (voir FindingsCodec) pour éviter une table de plus pour des données toujours lues ensemble.
 */
@Entity(tableName = "scans", indices = [Index("scannedAt")])
data class ScanEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val content: String,
    val kind: String,
    val source: String,
    val finalUrl: String?,
    val redirectChain: String,
    val findings: String,
    val score: Int,
    val verdict: String,
    val checkedOnline: Boolean,
    val scannedAt: Long,
    val lastCheckedAt: Long,
    /** Rempli quand une nouvelle vérification fait passer le lien à « dangereux ». */
    val becameDangerousAt: Long? = null,
)
