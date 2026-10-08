package com.josephlawyer.app.core.data

import android.content.Context
import androidx.room.withTransaction

class Repository(context: Context) {
    private val db = AppDatabase.get(context)
    val clientDao = db.clientDao()
    val caseDao = db.caseDao()
    val sessionDao = db.sessionDao()
    val judgmentDao = db.judgmentDao()
    val executionDao = db.executionDao()
    val attachmentDao = db.attachmentDao()
    val alertDao = db.alertDao()
    val adminTaskDao = db.adminTaskDao()
    val officeFileDao = db.officeFileDao()
    val savedLawyerDao = db.savedLawyerDao()
    val savedCassationDao = db.savedCassationDao()
    val savedNoticeDao = db.savedNoticeDao()
    val savedAdenCassationDao = db.savedAdenCassationDao()
    val savedJudicialRuleDao = db.savedJudicialRuleDao()
    val savedLawArticleDao = db.savedLawArticleDao()
    val encyclopediaLawArticleDao = db.encyclopediaLawArticleDao()
    val savedAlraayaArticleDao = db.savedAlraayaArticleDao()

    /** تنفيذ مجموعة عمليات قاعدة البيانات كمعاملة واحدة (Transaction) ذرية.
     *  إذا فشلت أي عملية بداخلها، تتراجع جميع التغييرات تلقائيًا (Rollback). */
    suspend fun <R> withTransaction(block: suspend () -> R): R = db.withTransaction { block() }
}