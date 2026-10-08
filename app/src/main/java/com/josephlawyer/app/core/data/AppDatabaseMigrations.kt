package com.josephlawyer.app.core.data

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * ترحيلات Room لتطبيق المكتب (إصلاح 1.1).
 * نُقلت من [AppDatabase] لتصغير الملف العملاق وتسهيل المراجعة والاختبار.
 */
internal object AppDatabaseMigrations {
    val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE cases ADD COLUMN judgeName TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE sessions ADD COLUMN judgeName TEXT NOT NULL DEFAULT ''")
            }
        }

    val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE judgments ADD COLUMN judgeName TEXT NOT NULL DEFAULT ''")
            }
        }

    val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE cases ADD COLUMN caseYear TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE cases ADD COLUMN criminalType TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE judgments ADD COLUMN judgmentNumber TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE judgments ADD COLUMN judgmentYear TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE executions ADD COLUMN fileYear TEXT NOT NULL DEFAULT ''")
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS admin_tasks (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        title TEXT NOT NULL,
                        description TEXT NOT NULL,
                        dueDate INTEGER NOT NULL,
                        priority TEXT NOT NULL,
                        category TEXT NOT NULL,
                        done INTEGER NOT NULL,
                        createdAt INTEGER NOT NULL
                    )
                """.trimIndent())
            }
        }

        /**
         * الترحيل من الإصدار 4 إلى 5: إضافة المفاتيح الأجنبية والفهارس.
         *
         * التغييرات:
         * - cases.clientId أصبح nullable (Long?) مع مفتاح أجنبي SET_NULL إلى clients
         * - sessions, judgments, executions, attachments: مفتاح أجنبي CASCADE إلى cases
         * - alerts.caseId أصبح nullable مع مفتاح أجنبي SET_NULL إلى cases
         * - إضافة فهارس على جميع المفاتيح الأجنبية والأعمدة المستخدمة في الفلترة
         *
         * يتم إعادة إنشاء الجداول لأن SQLite لا يدعم ALTER TABLE لإضافة قيود المفاتيح الأجنبية.
         * البيانات المرجعية غير الصالحة (clientId/caseId تشير لسجلات محذوفة) تُفرّغ إلى NULL.
         */
    val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // === 1. إعادة إنشاء جدول cases مع مفتاح أجنبي و clientId nullable ===
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS cases_new (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        caseNumber TEXT NOT NULL,
                        caseYear TEXT NOT NULL DEFAULT '',
                        title TEXT NOT NULL,
                        clientId INTEGER,
                        court TEXT NOT NULL DEFAULT '',
                        judgeName TEXT NOT NULL DEFAULT '',
                        caseType TEXT NOT NULL DEFAULT 'مدنية',
                        criminalType TEXT NOT NULL DEFAULT '',
                        opponent TEXT NOT NULL DEFAULT '',
                        capacity TEXT NOT NULL DEFAULT 'مدعي',
                        status TEXT NOT NULL DEFAULT 'منظورة',
                        fees REAL NOT NULL DEFAULT 0.0,
                        paid REAL NOT NULL DEFAULT 0.0,
                        description TEXT NOT NULL DEFAULT '',
                        createdAt INTEGER NOT NULL,
                        FOREIGN KEY(clientId) REFERENCES clients(id) ON DELETE SET NULL
                    )
                """.trimIndent())
                // نسخ البيانات مع تفريغ clientId غير الصالح إلى NULL
                db.execSQL("""
                    INSERT INTO cases_new (id, caseNumber, caseYear, title, clientId, court, judgeName, caseType, criminalType, opponent, capacity, status, fees, paid, description, createdAt)
                    SELECT id, caseNumber, caseYear, title,
                        CASE WHEN clientId IN (SELECT id FROM clients) THEN clientId ELSE NULL END,
                        court, judgeName, caseType, criminalType, opponent, capacity, status, fees, paid, description, createdAt
                    FROM cases
                """.trimIndent())
                db.execSQL("DROP TABLE cases")
                db.execSQL("ALTER TABLE cases_new RENAME TO cases")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_cases_clientId ON cases(clientId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_cases_caseNumber_caseYear ON cases(caseNumber, caseYear)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_cases_status ON cases(status)")

                // === 2. إعادة إنشاء جدول sessions مع مفتاح أجنبي CASCADE ===
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS sessions_new (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        caseId INTEGER NOT NULL,
                        date INTEGER NOT NULL,
                        court TEXT NOT NULL DEFAULT '',
                        judgeName TEXT NOT NULL DEFAULT '',
                        purpose TEXT NOT NULL DEFAULT '',
                        decision TEXT NOT NULL DEFAULT '',
                        nextDate INTEGER NOT NULL DEFAULT 0,
                        done INTEGER NOT NULL DEFAULT 0,
                        notes TEXT NOT NULL DEFAULT '',
                        FOREIGN KEY(caseId) REFERENCES cases(id) ON DELETE CASCADE
                    )
                """.trimIndent())
                // نسخ الجلسات المرتبطة بقضايا موجودة فقط
                db.execSQL("""
                    INSERT INTO sessions_new (id, caseId, date, court, judgeName, purpose, decision, nextDate, done, notes)
                    SELECT id, caseId, date, court, judgeName, purpose, decision, nextDate, done, notes
                    FROM sessions WHERE caseId IN (SELECT id FROM cases)
                """.trimIndent())
                db.execSQL("DROP TABLE sessions")
                db.execSQL("ALTER TABLE sessions_new RENAME TO sessions")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_sessions_caseId ON sessions(caseId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_sessions_date ON sessions(date)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_sessions_done_date ON sessions(done, date)")

                // === 3. إعادة إنشاء جدول judgments مع مفتاح أجنبي CASCADE ===
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS judgments_new (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        caseId INTEGER NOT NULL,
                        judgmentNumber TEXT NOT NULL DEFAULT '',
                        judgmentYear TEXT NOT NULL DEFAULT '',
                        date INTEGER NOT NULL,
                        court TEXT NOT NULL DEFAULT '',
                        judgeName TEXT NOT NULL DEFAULT '',
                        summary TEXT NOT NULL DEFAULT '',
                        inFavor INTEGER NOT NULL DEFAULT 1,
                        appealable INTEGER NOT NULL DEFAULT 0,
                        appealDeadline INTEGER NOT NULL DEFAULT 0,
                        notes TEXT NOT NULL DEFAULT '',
                        FOREIGN KEY(caseId) REFERENCES cases(id) ON DELETE CASCADE
                    )
                """.trimIndent())
                db.execSQL("""
                    INSERT INTO judgments_new (id, caseId, judgmentNumber, judgmentYear, date, court, judgeName, summary, inFavor, appealable, appealDeadline, notes)
                    SELECT id, caseId, judgmentNumber, judgmentYear, date, court, judgeName, summary, inFavor, appealable, appealDeadline, notes
                    FROM judgments WHERE caseId IN (SELECT id FROM cases)
                """.trimIndent())
                db.execSQL("DROP TABLE judgments")
                db.execSQL("ALTER TABLE judgments_new RENAME TO judgments")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_judgments_caseId ON judgments(caseId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_judgments_date ON judgments(date)")

                // === 4. إعادة إنشاء جدول executions مع مفتاح أجنبي CASCADE ===
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS executions_new (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        caseId INTEGER NOT NULL,
                        fileNumber TEXT NOT NULL DEFAULT '',
                        fileYear TEXT NOT NULL DEFAULT '',
                        date INTEGER NOT NULL,
                        amount REAL NOT NULL DEFAULT 0.0,
                        collected REAL NOT NULL DEFAULT 0.0,
                        status TEXT NOT NULL DEFAULT 'قيد التنفيذ',
                        notes TEXT NOT NULL DEFAULT '',
                        FOREIGN KEY(caseId) REFERENCES cases(id) ON DELETE CASCADE
                    )
                """.trimIndent())
                db.execSQL("""
                    INSERT INTO executions_new (id, caseId, fileNumber, fileYear, date, amount, collected, status, notes)
                    SELECT id, caseId, fileNumber, fileYear, date, amount, collected, status, notes
                    FROM executions WHERE caseId IN (SELECT id FROM cases)
                """.trimIndent())
                db.execSQL("DROP TABLE executions")
                db.execSQL("ALTER TABLE executions_new RENAME TO executions")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_executions_caseId ON executions(caseId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_executions_date ON executions(date)")

                // === 5. إعادة إنشاء جدول attachments مع مفتاح أجنبي CASCADE ===
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS attachments_new (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        caseId INTEGER NOT NULL,
                        name TEXT NOT NULL,
                        uri TEXT NOT NULL,
                        mime TEXT NOT NULL DEFAULT '',
                        addedAt INTEGER NOT NULL,
                        FOREIGN KEY(caseId) REFERENCES cases(id) ON DELETE CASCADE
                    )
                """.trimIndent())
                db.execSQL("""
                    INSERT INTO attachments_new (id, caseId, name, uri, mime, addedAt)
                    SELECT id, caseId, name, uri, mime, addedAt
                    FROM attachments WHERE caseId IN (SELECT id FROM cases)
                """.trimIndent())
                db.execSQL("DROP TABLE attachments")
                db.execSQL("ALTER TABLE attachments_new RENAME TO attachments")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_attachments_caseId ON attachments(caseId)")

                // === 6. إعادة إنشاء جدول alerts مع مفتاح أجنبي SET_NULL و caseId nullable ===
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS alerts_new (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        title TEXT NOT NULL,
                        description TEXT NOT NULL DEFAULT '',
                        date INTEGER NOT NULL,
                        caseId INTEGER,
                        type TEXT NOT NULL DEFAULT 'عام',
                        done INTEGER NOT NULL DEFAULT 0,
                        FOREIGN KEY(caseId) REFERENCES cases(id) ON DELETE SET NULL
                    )
                """.trimIndent())
                // نسخ التنبيهات مع تفريغ caseId غير الصالح إلى NULL
                db.execSQL("""
                    INSERT INTO alerts_new (id, title, description, date, caseId, type, done)
                    SELECT id, title, description, date,
                        CASE WHEN caseId > 0 AND caseId IN (SELECT id FROM cases) THEN caseId ELSE NULL END,
                        type, done
                    FROM alerts
                """.trimIndent())
                db.execSQL("DROP TABLE alerts")
                db.execSQL("ALTER TABLE alerts_new RENAME TO alerts")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_alerts_caseId ON alerts(caseId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_alerts_date ON alerts(date)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_alerts_done_date ON alerts(done, date)")
            }
        }

        /**
         * الترحيل من الإصدار 5 إلى 6:
         * - إضافة عمود admin_tasks.caseId مع مفتاح أجنبي SET_NULL إلى cases
         * - إضافة عمود alerts.adminTaskId مع مفتاح أجنبي CASCADE إلى admin_tasks
         * - إضافة عمود alerts.createdAt (تاريخ إضافة التنبيه)
         *
         * ملاحظة مهمة: SQLite لا يدعم إضافة قيود المفتاح الأجنبي (FOREIGN KEY) عبر
         * ALTER TABLE. لذلك يجب إعادة إنشاء الجدولين (admin_tasks و alerts) بالكامل
         * بدلاً من الاكتفاء بإضافة الأعمدة، وإلا فإن Room سيفشل في التحقق من تطابق
         * المخطط (schema validation) عند فتح قاعدة البيانات ويتسبب في تعطّل التطبيق
         * فور فتحه بعد التحديث.
         */
    val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // === 1. إعادة إنشاء admin_tasks مع مفتاح أجنبي إلى cases ===
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS admin_tasks_new (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        title TEXT NOT NULL,
                        description TEXT NOT NULL DEFAULT '',
                        dueDate INTEGER NOT NULL DEFAULT 0,
                        priority TEXT NOT NULL DEFAULT 'متوسطة',
                        category TEXT NOT NULL DEFAULT 'أخرى',
                        done INTEGER NOT NULL DEFAULT 0,
                        createdAt INTEGER NOT NULL,
                        caseId INTEGER,
                        FOREIGN KEY(caseId) REFERENCES cases(id) ON DELETE SET NULL
                    )
                """.trimIndent())
                db.execSQL("""
                    INSERT INTO admin_tasks_new (id, title, description, dueDate, priority, category, done, createdAt, caseId)
                    SELECT id, title, description, dueDate, priority, category, done, createdAt, NULL
                    FROM admin_tasks
                """.trimIndent())
                db.execSQL("DROP TABLE admin_tasks")
                db.execSQL("ALTER TABLE admin_tasks_new RENAME TO admin_tasks")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_admin_tasks_caseId ON admin_tasks(caseId)")

                // === 2. إعادة إنشاء alerts مع مفتاح أجنبي إلى admin_tasks (بالإضافة إلى cases) ===
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS alerts_new (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        title TEXT NOT NULL,
                        description TEXT NOT NULL DEFAULT '',
                        date INTEGER NOT NULL,
                        caseId INTEGER,
                        type TEXT NOT NULL DEFAULT 'عام',
                        done INTEGER NOT NULL DEFAULT 0,
                        createdAt INTEGER NOT NULL DEFAULT 0,
                        adminTaskId INTEGER,
                        FOREIGN KEY(caseId) REFERENCES cases(id) ON DELETE SET NULL,
                        FOREIGN KEY(adminTaskId) REFERENCES admin_tasks(id) ON DELETE CASCADE
                    )
                """.trimIndent())
                // للتنبيهات الموجودة مسبقًا، نستخدم تاريخ التنبيه نفسه كتاريخ إضافة تقريبي
                db.execSQL("""
                    INSERT INTO alerts_new (id, title, description, date, caseId, type, done, createdAt, adminTaskId)
                    SELECT id, title, description, date, caseId, type, done, date, NULL
                    FROM alerts
                """.trimIndent())
                db.execSQL("DROP TABLE alerts")
                db.execSQL("ALTER TABLE alerts_new RENAME TO alerts")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_alerts_caseId ON alerts(caseId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_alerts_date ON alerts(date)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_alerts_done_date ON alerts(done, date)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_alerts_adminTaskId ON alerts(adminTaskId)")
            }
        }

        /**
         * الترحيل من الإصدار 6 إلى 7: ترحيل إصلاحي (Repair Migration).
         *
         * بعض الأجهزة قد تكون طبّقت نسخة سابقة معطوبة من MIGRATION_5_6 التي كانت
         * تستخدم ALTER TABLE ADD COLUMN فقط دون إعادة إنشاء الجداول بمفاتيح أجنبية
         * صحيحة. هذا كان يتسبب في فشل Room بالتحقق من تطابق المخطط عند فتح قاعدة
         * البيانات، مما يؤدي إلى تعطّل التطبيق فور فتحه (يفتح لثانية ثم يُغلق).
         *
         * هذا الترحيل يُعيد إنشاء الجدولين admin_tasks و alerts بمفاتيح أجنبية صحيحة
         * بغض النظر عن الحالة السابقة (سواء كانت صحيحة أو معطوبة)، مع الحفاظ الكامل
         * على البيانات الموجودة — عملية آمنة تمامًا ولا تفقد أي بيانات.
         */
    val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // === 1. إعادة إنشاء admin_tasks بمفتاح أجنبي صحيح إلى cases ===
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS admin_tasks_new (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        title TEXT NOT NULL,
                        description TEXT NOT NULL DEFAULT '',
                        dueDate INTEGER NOT NULL DEFAULT 0,
                        priority TEXT NOT NULL DEFAULT 'متوسطة',
                        category TEXT NOT NULL DEFAULT 'أخرى',
                        done INTEGER NOT NULL DEFAULT 0,
                        createdAt INTEGER NOT NULL,
                        caseId INTEGER,
                        FOREIGN KEY(caseId) REFERENCES cases(id) ON DELETE SET NULL
                    )
                """.trimIndent())
                db.execSQL("""
                    INSERT INTO admin_tasks_new (id, title, description, dueDate, priority, category, done, createdAt, caseId)
                    SELECT id, title, description, dueDate, priority, category, done, createdAt,
                        CASE WHEN caseId IS NOT NULL AND caseId IN (SELECT id FROM cases) THEN caseId ELSE NULL END
                    FROM admin_tasks
                """.trimIndent())
                db.execSQL("DROP TABLE admin_tasks")
                db.execSQL("ALTER TABLE admin_tasks_new RENAME TO admin_tasks")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_admin_tasks_caseId ON admin_tasks(caseId)")

                // === 2. إعادة إنشاء alerts بمفاتيح أجنبية صحيحة إلى cases و admin_tasks ===
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS alerts_new (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        title TEXT NOT NULL,
                        description TEXT NOT NULL DEFAULT '',
                        date INTEGER NOT NULL,
                        caseId INTEGER,
                        type TEXT NOT NULL DEFAULT 'عام',
                        done INTEGER NOT NULL DEFAULT 0,
                        createdAt INTEGER NOT NULL DEFAULT 0,
                        adminTaskId INTEGER,
                        FOREIGN KEY(caseId) REFERENCES cases(id) ON DELETE SET NULL,
                        FOREIGN KEY(adminTaskId) REFERENCES admin_tasks(id) ON DELETE CASCADE
                    )
                """.trimIndent())
                db.execSQL("""
                    INSERT INTO alerts_new (id, title, description, date, caseId, type, done, createdAt, adminTaskId)
                    SELECT id, title, description, date,
                        CASE WHEN caseId IS NOT NULL AND caseId IN (SELECT id FROM cases) THEN caseId ELSE NULL END,
                        type, done,
                        CASE WHEN createdAt > 0 THEN createdAt ELSE date END,
                        CASE WHEN adminTaskId IS NOT NULL AND adminTaskId IN (SELECT id FROM admin_tasks) THEN adminTaskId ELSE NULL END
                    FROM alerts
                """.trimIndent())
                db.execSQL("DROP TABLE alerts")
                db.execSQL("ALTER TABLE alerts_new RENAME TO alerts")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_alerts_caseId ON alerts(caseId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_alerts_date ON alerts(date)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_alerts_done_date ON alerts(done, date)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_alerts_adminTaskId ON alerts(adminTaskId)")
            }
        }

        /**
         * الترحيل من الإصدار 7 إلى 8: إضافة عمود وقت الإنجاز (completedAt).
         *
         * يُضاف عمود جديد للجدولين alerts و admin_tasks لتخزين اللحظة التي عُلّم فيها
         * التنبيه أو المهمة كمنجز. يُستخدم هذا العمود لترتيب العناصر المنجزة تنازليًا
         * بحيث يظهر أحدث ما تم إنجازه في أعلى القائمة.
         *
         * للسجلات المنجزة الموجودة مسبقًا (التي لا نعرف وقت إنجازها الفعلي)، نضع قيمة
         * تقريبية معقولة: تاريخ الاستحقاق/الميعاد إن وُجد، وإلا تاريخ الإنشاء.
         */
    val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // إضافة العمود للجدولين مع قيمة افتراضية 0
                db.execSQL("ALTER TABLE alerts ADD COLUMN completedAt INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE admin_tasks ADD COLUMN completedAt INTEGER NOT NULL DEFAULT 0")

                // تعبئة قيمة تقريبية للسجلات المنجزة سابقًا حتى تُرتّب بشكل منطقي
                db.execSQL("UPDATE alerts SET completedAt = CASE WHEN date > 0 THEN date ELSE createdAt END WHERE done = 1")
                db.execSQL("UPDATE admin_tasks SET completedAt = CASE WHEN dueDate > 0 THEN dueDate ELSE createdAt END WHERE done = 1")
            }
        }

        /**
         * الترحيل من الإصدار 8 إلى 9: إضافة جدولَي حفظ نتائج الخدمات الأونلاين.
         *
         * - saved_lawyers    : ملفات المحامين المحفوظة من دليل نقابة المحامين.
         * - saved_cassations : قضايا النقض المحفوظة من موقع المحكمة العليا.
         *
         * جدولان جديدان تمامًا لا يمسّان أي بيانات قائمة، لذا الترحيل آمن بالكامل.
         * الفهارس الفريدة تمنع حفظ السجل نفسه مرتين.
         */
    val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // ملاحظة: تُطابق هذه الجمل حرفيًا ما يولّده Room للكيانين،
                // حتى ينجح تحقق Room من تطابق المخطط بعد الترحيل دون أي اختلاف.
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `saved_lawyers` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`registryNo` TEXT NOT NULL, `name` TEXT NOT NULL, `degree` TEXT NOT NULL, " +
                        "`branch` TEXT NOT NULL, `mobile` TEXT NOT NULL, `mobile2` TEXT NOT NULL, " +
                        "`yo` TEXT NOT NULL, `sabafon` TEXT NOT NULL, `why` TEXT NOT NULL, " +
                        "`office` TEXT NOT NULL, `home` TEXT NOT NULL, `fax` TEXT NOT NULL, " +
                        "`address` TEXT NOT NULL, `email` TEXT NOT NULL, `note` TEXT NOT NULL, " +
                        "`savedAt` INTEGER NOT NULL)",
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_saved_lawyers_registryNo_name` " +
                        "ON `saved_lawyers` (`registryNo`, `name`)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_saved_lawyers_savedAt` " +
                        "ON `saved_lawyers` (`savedAt`)",
                )

                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `saved_cassations` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`smsCode` TEXT NOT NULL, `appellant` TEXT NOT NULL, " +
                        "`respondent` TEXT NOT NULL, `caseType` TEXT NOT NULL, " +
                        "`receivedDate` TEXT NOT NULL, `status` TEXT NOT NULL, " +
                        "`note` TEXT NOT NULL, `savedAt` INTEGER NOT NULL)",
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_saved_cassations_smsCode` " +
                        "ON `saved_cassations` (`smsCode`)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_saved_cassations_savedAt` " +
                        "ON `saved_cassations` (`savedAt`)",
                )
            }
        }

    val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `saved_notices` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`reportNo` TEXT NOT NULL, `decisionNo` TEXT NOT NULL, `name` TEXT NOT NULL, " +
                        "`date` TEXT NOT NULL, `decision` TEXT NOT NULL, `note` TEXT NOT NULL, " +
                        "`savedAt` INTEGER NOT NULL)",
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_saved_notices_reportNo_decisionNo_name` " +
                        "ON `saved_notices` (`reportNo`, `decisionNo`, `name`)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_saved_notices_savedAt` " +
                        "ON `saved_notices` (`savedAt`)",
                )
            }
        }

    val MIGRATION_10_11 = object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `saved_amina` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`name` TEXT NOT NULL, `governorate` TEXT NOT NULL, `district` TEXT NOT NULL, " +
                        "`area` TEXT NOT NULL, `phone` TEXT NOT NULL, `licenseStatus` TEXT NOT NULL, " +
                        "`licenseNo` TEXT NOT NULL, `photoUrl` TEXT NOT NULL, `note` TEXT NOT NULL, " +
                        "`savedAt` INTEGER NOT NULL)",
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_saved_amina_name_governorate_district` " +
                        "ON `saved_amina` (`name`, `governorate`, `district`)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_saved_amina_savedAt` " +
                        "ON `saved_amina` (`savedAt`)",
                )
            }
        }

        /**
         * الترحيل من الإصدار 11 إلى 12: حذف جدول الأمناء الشرعيين المحفوظين
         * (saved_amina) بعد إزالة دليل الأمناء الشرعيين ودليل الجلسات من التطبيق.
         */
    val MIGRATION_11_12 = object : Migration(11, 12) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("DROP TABLE IF EXISTS `saved_amina`")
            }
        }

        /**
         * الترحيل من الإصدار 12 إلى 13: جدول قضايا النقض المحفوظة من
         * دليل المحكمة العليا - العاصمة المؤقتة عدن (sc-yemen.com).
         */
    val MIGRATION_12_13 = object : Migration(12, 13) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `saved_aden_cassations` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`remoteId` INTEGER NOT NULL, " +
                        "`issueNumber` TEXT NOT NULL, `issueType` TEXT NOT NULL, " +
                        "`arrivalDateM` TEXT NOT NULL, `arrivalDateH` TEXT NOT NULL, " +
                        "`arrivalSide` TEXT NOT NULL, " +
                        "`appellantName` TEXT NOT NULL, `againstAppellantName` TEXT NOT NULL, " +
                        "`releaseDateM` TEXT NOT NULL, `releaseDateH` TEXT NOT NULL, " +
                        "`sentTo` TEXT NOT NULL, `note` TEXT NOT NULL, " +
                        "`savedAt` INTEGER NOT NULL)",
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_saved_aden_cassations_remoteId` " +
                        "ON `saved_aden_cassations` (`remoteId`)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_saved_aden_cassations_savedAt` " +
                        "ON `saved_aden_cassations` (`savedAt`)",
                )
            }
        }

        /**
         * الترحيل من الإصدار 13 إلى 14: جدول القواعد القضائية المحفوظة محليًا.
         */
    val MIGRATION_13_14 = object : Migration(13, 14) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `saved_judicial_rules` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`serial` TEXT NOT NULL, `typeNumber` TEXT NOT NULL, " +
                        "`issue` TEXT NOT NULL, `page` TEXT NOT NULL, `appeal` TEXT NOT NULL, " +
                        "`summary` TEXT NOT NULL, `subject` TEXT NOT NULL, " +
                        "`note` TEXT NOT NULL, `savedAt` INTEGER NOT NULL)",
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_saved_judicial_rules_serial` " +
                        "ON `saved_judicial_rules` (`serial`)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_saved_judicial_rules_savedAt` " +
                        "ON `saved_judicial_rules` (`savedAt`)",
                )
            }
        }

        /**
         * الترحيل من الإصدار 14 إلى 15: جدول مواد القوانين المحفوظة من صفحة الموسوعة/القوانين.
         */
    val MIGRATION_14_15 = object : Migration(14, 15) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `saved_law_articles` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`serial` TEXT NOT NULL, `law` TEXT NOT NULL, `info` TEXT NOT NULL, " +
                        "`book` TEXT NOT NULL, `section` TEXT NOT NULL, `chapter` TEXT NOT NULL, " +
                        "`part` TEXT NOT NULL, `subheading` TEXT NOT NULL, `amendment` TEXT NOT NULL, " +
                        "`articleNumber` TEXT NOT NULL, `articleLabel` TEXT NOT NULL, " +
                        "`body` TEXT NOT NULL, `note` TEXT NOT NULL, `savedAt` INTEGER NOT NULL)",
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_saved_law_articles_serial` " +
                        "ON `saved_law_articles` (`serial`)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_saved_law_articles_savedAt` " +
                        "ON `saved_law_articles` (`savedAt`)",
                )
            }
        }

        /**
         * الترحيل من الإصدار 15 إلى 16: تحويل موسوعة القوانين إلى جدول Room مفهرس.
         * يتم ملء الجدول عند أول فتح لكل ملف بيانات من ملفات assets القديمة، ثم تصبح
         * القراءة اللاحقة من SQLite بدل تحليل JSON كامل في كل مرة.
         */
    val MIGRATION_15_16 = object : Migration(15, 16) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `encyclopedia_law_articles` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`sourceAsset` TEXT NOT NULL, `serial` TEXT NOT NULL, " +
                        "`serialNumber` INTEGER NOT NULL, `law` TEXT NOT NULL, `info` TEXT NOT NULL, " +
                        "`book` TEXT NOT NULL, `section` TEXT NOT NULL, `chapter` TEXT NOT NULL, " +
                        "`part` TEXT NOT NULL, `subheading` TEXT NOT NULL, `amendment` TEXT NOT NULL, " +
                        "`amendmentHeading` TEXT NOT NULL, `articleNumber` TEXT NOT NULL, " +
                        "`articleNumberInt` INTEGER NOT NULL, `articleLabel` TEXT NOT NULL, " +
                        "`body` TEXT NOT NULL, `paragraphsJson` TEXT NOT NULL, `levelsJson` TEXT NOT NULL, " +
                        "`modified` INTEGER NOT NULL, `amended` INTEGER NOT NULL, `hasRedText` INTEGER NOT NULL, " +
                        "`isDeletedText` INTEGER NOT NULL, `documentKey` TEXT NOT NULL, " +
                        "`documentTitle` TEXT NOT NULL, `documentInfo` TEXT NOT NULL, " +
                        "`hierarchyLabel` TEXT NOT NULL, `pathLabel` TEXT NOT NULL, `searchText` TEXT NOT NULL)"
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_encyclopedia_law_articles_sourceAsset_serial` ON `encyclopedia_law_articles` (`sourceAsset`, `serial`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_encyclopedia_law_articles_sourceAsset_documentKey_serialNumber` ON `encyclopedia_law_articles` (`sourceAsset`, `documentKey`, `serialNumber`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_encyclopedia_law_articles_sourceAsset_articleNumberInt` ON `encyclopedia_law_articles` (`sourceAsset`, `articleNumberInt`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_encyclopedia_law_articles_sourceAsset_searchText` ON `encyclopedia_law_articles` (`sourceAsset`, `searchText`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_encyclopedia_law_articles_sourceAsset_documentTitle` ON `encyclopedia_law_articles` (`sourceAsset`, `documentTitle`)")
            }
        }

        /**
         * الترحيل 16→17: إضافة بحث FTS4 وحالة استيراد ثابتة وحقول عرض مجهزة.
         * تبقى المواد القديمة آمنة، لكن المستودع يعيد استيراد كل مصدر مضغوط مرة واحدة
         * لأن schemaVersion الجديد لا يطابق حالة استيراد سابقة.
         */
        private fun repairAttachmentSessionSchema(db: SupportSQLiteDatabase) {
            // بعض الحزم التجريبية حملت العمود مسبقًا مع بقاء رقم مخطط أقدم؛
            // نفحص وجوده حتى يكون الإصلاح قابلًا للتكرار وآمنًا على جميع الفروع.
            val hasSessionId = db.query("PRAGMA table_info(`attachments`)").use { cursor ->
                val nameIndex = cursor.getColumnIndex("name")
                var found = false
                while (cursor.moveToNext()) {
                    if (nameIndex >= 0 && cursor.getString(nameIndex) == "sessionId") {
                        found = true
                        break
                    }
                }
                found
            }
            if (!hasSessionId) {
                db.execSQL("ALTER TABLE attachments ADD COLUMN sessionId INTEGER NOT NULL DEFAULT 0")
            }

            // كيان Attachment لا يعلن فهرس sessionId. وجود هذا الفهرس في إحدى
            // الحزم السابقة جعل مخطط القاعدة المُرحّلة مختلفًا عن التثبيت الجديد.
            db.execSQL("DROP INDEX IF EXISTS index_attachments_sessionId")
        }

    val MIGRATION_17_18 = object : Migration(17, 18) {
            override fun migrate(db: SupportSQLiteDatabase) {
                repairAttachmentSessionSchema(db)
            }
        }

        /**
         * ترحيل إصلاحي لكل قواعد الإصدار 18 الموجودة بالفعل: يحافظ على جميع الصفوف
         * ويزيل اختلاف المخطط الذي كان يمنع Room من فتح التطبيق بعد الاستبدال.
         */
    val MIGRATION_18_19 = object : Migration(18, 19) {
            override fun migrate(db: SupportSQLiteDatabase) {
                repairAttachmentSessionSchema(db)
            }
        }

    val MIGRATION_16_17 = object : Migration(16, 17) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `encyclopedia_law_articles` ADD COLUMN `displayLabel` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `encyclopedia_law_articles` ADD COLUMN `markedModified` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `encyclopedia_law_articles` ADD COLUMN `indexText` TEXT NOT NULL DEFAULT ''")
                db.execSQL("DROP INDEX IF EXISTS `index_encyclopedia_law_articles_sourceAsset_searchText`")
                db.execSQL(
                    "CREATE VIRTUAL TABLE IF NOT EXISTS `encyclopedia_law_articles_fts` " +
                        "USING FTS4(`searchText` TEXT NOT NULL, tokenize=unicode61)",
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `encyclopedia_import_state` (" +
                        "`sourceAsset` TEXT NOT NULL, `articleCount` INTEGER NOT NULL, " +
                        "`schemaVersion` INTEGER NOT NULL, `importedAt` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`sourceAsset`))",
                )
            }
        }

        /** الترحيل 19→20: إضافة جداول موسوعة الراية */
    val MIGRATION_19_20 = object : Migration(19, 20) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `alrayh_articles` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`sourceFile` TEXT NOT NULL, `category` TEXT NOT NULL, " +
                        "`lawName` TEXT NOT NULL, `articleNumber` TEXT NOT NULL, " +
                        "`articleNumberInt` INTEGER NOT NULL, `articleText` TEXT NOT NULL, " +
                        "`sectionsJson` TEXT NOT NULL, `searchText` TEXT NOT NULL)"
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_alrayh_articles_sourceFile_lawName_articleNumber` ON `alrayh_articles` (`sourceFile`, `lawName`, `articleNumber`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_alrayh_articles_sourceFile_lawName` ON `alrayh_articles` (`sourceFile`, `lawName`)")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `alrayh_import_state` (" +
                        "`sourceFile` TEXT NOT NULL, `articleCount` INTEGER NOT NULL, " +
                        "`schemaVersion` INTEGER NOT NULL, `importedAt` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`sourceFile`))"
                )
            }
        }

        /**
         * الترحيل 20 → 21: إضافة عمود orderIndex إلى alrayh_articles لحفظ ترتيب
         * المستند القانوني الصحيح للمواد (تظهر المواد المكررة بعد أصلها مباشرةً).
         * القيمة الافتراضية 0؛ ويُعاد استيراد بيانات الراية تلقائيًا بعد رفع
         * SCHEMA_VERSION في AlraayaRepository فتُعبّأ القيم الصحيحة.
         */
    val MIGRATION_20_21 = object : Migration(20, 21) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE alrayh_articles ADD COLUMN orderIndex INTEGER NOT NULL DEFAULT 0")
            }
        }

        /**
         * الترحيل 21 → 22: إضافة عمود sectionNames (أسماء أقسام المادة الخفيفة)
         * لعرض الشروح المتوفّرة في بطاقة القائمة دون تحميل نصوصها. يُعبّأ تلقائيًا
         * بإعادة استيراد بيانات الراية بعد رفع SCHEMA_VERSION.
         */
    val MIGRATION_21_22 = object : Migration(21, 22) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE alrayh_articles ADD COLUMN sectionNames TEXT NOT NULL DEFAULT ''")
            }
        }

        /**
         * الترحيل 22 → 23: إزالة فهرس FTS4 من الموسوعة القانونية (`encyclopedia_law_articles_fts`).
         * البحث النصي أصبح يعتمد الطريقة المتعارف عليها (مطابقة احتوائية instr() مباشرة على
         * عمود searchText الموجود أصلًا في الجدول الرئيسي) بدل جدول افتراضي منفصل يتطلب
         * مزامنة يدوية (إدراج/حذف) عند كل استيراد أو تحديث بيانات — تبسيط دون أي فقدان بيانات:
         * لا شيء يُحذف من `encyclopedia_law_articles` نفسه، فقط الفهرس الفرعي غير المُستخدم بعد الآن.
         */
    val MIGRATION_22_23 = object : Migration(22, 23) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("DROP TABLE IF EXISTS `encyclopedia_law_articles_fts`")
                db.execSQL("DROP TABLE IF EXISTS `encyclopedia_law_articles_fts_content`")
                db.execSQL("DROP TABLE IF EXISTS `encyclopedia_law_articles_fts_segments`")
                db.execSQL("DROP TABLE IF EXISTS `encyclopedia_law_articles_fts_segdir`")
                db.execSQL("DROP TABLE IF EXISTS `encyclopedia_law_articles_fts_docsize`")
                db.execSQL("DROP TABLE IF EXISTS `encyclopedia_law_articles_fts_stat`")
            }
        }

        /**
         * الترحيل 23 → 24: حفظ مواد وملاحظات موسوعة الراية بصورة دائمة.
         * `internal` (بدل `private`) لتتمكن اختبارات الترحيل في androidTest/MigrationTest.kt
         * من استدعاء migrate() مباشرة — نفس السبب في الترحيلات الأربعة التالية.
         */
    val MIGRATION_23_24 = object : Migration(23, 24) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `saved_alrayh_articles` (" +
                        "`key` TEXT NOT NULL, `lawName` TEXT NOT NULL, " +
                        "`articleNumber` TEXT NOT NULL, `articleText` TEXT NOT NULL, " +
                        "`sectionsJson` TEXT NOT NULL, `note` TEXT NOT NULL, " +
                        "`savedAt` INTEGER NOT NULL, PRIMARY KEY(`key`))",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_saved_alrayh_articles_lawName` " +
                        "ON `saved_alrayh_articles` (`lawName`)",
                )
            }
        }

        /** الترحيل 27 → 28: إضافة تصنيف لوني لملفات المكتب. `internal` لأغراض الاختبار. */
    val MIGRATION_27_28 = object : Migration(27, 28) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `office_files` ADD COLUMN `color` TEXT NOT NULL DEFAULT 'general'")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_office_files_color` ON `office_files` (`color`)")
            }
        }

        /** الترحيل 26 → 27: إنشاء جدول ملفات المكتب. `internal` لأغراض الاختبار. */
    val MIGRATION_26_27 = object : Migration(26, 27) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `office_files` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `fileNumber` TEXT NOT NULL,
                        `caseId` INTEGER,
                        `caseNumber` TEXT NOT NULL DEFAULT '',
                        `caseYear` TEXT NOT NULL DEFAULT '',
                        `title` TEXT NOT NULL DEFAULT '',
                        `caseType` TEXT NOT NULL DEFAULT 'مدنية',
                        `court` TEXT NOT NULL DEFAULT '',
                        `clientId` INTEGER,
                        `clientName` TEXT NOT NULL DEFAULT '',
                        `clientPhone` TEXT NOT NULL DEFAULT '',
                        `capacity` TEXT NOT NULL DEFAULT 'مدعي',
                        `opponent` TEXT NOT NULL DEFAULT '',
                        `details` TEXT NOT NULL DEFAULT '',
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL DEFAULT 0,
                        FOREIGN KEY(`caseId`) REFERENCES `cases`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL,
                        FOREIGN KEY(`clientId`) REFERENCES `clients`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL
                    )
                    """.trimIndent(),
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_office_files_fileNumber` ON `office_files` (`fileNumber`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_office_files_caseId` ON `office_files` (`caseId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_office_files_clientId` ON `office_files` (`clientId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_office_files_createdAt` ON `office_files` (`createdAt`)")
            }
        }

        /** الترحيل 25 → 26: عمود ترتيب مرفقات مستقل عن تاريخ الإضافة. `internal` لأغراض الاختبار. */
    val MIGRATION_25_26 = object : Migration(25, 26) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `attachments` ADD COLUMN `sortOrder` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("UPDATE `attachments` SET `sortOrder` = `addedAt` WHERE `sortOrder` = 0")
            }
        }

        /** الترحيل 24 → 25: تتبع آخر تعديل مستقل للبيانات الأساسية للقضية والموكل. `internal` لأغراض الاختبار. */
    val MIGRATION_24_25 = object : Migration(24, 25) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `clients` ADD COLUMN `updatedAt` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("UPDATE `clients` SET `updatedAt` = `createdAt` WHERE `updatedAt` = 0")
                db.execSQL("ALTER TABLE `cases` ADD COLUMN `updatedAt` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("UPDATE `cases` SET `updatedAt` = `createdAt` WHERE `updatedAt` = 0")
            }
        }

    val ALL: Array<Migration> = arrayOf(
        MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5,
        MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9, MIGRATION_9_10,
        MIGRATION_10_11, MIGRATION_11_12, MIGRATION_12_13, MIGRATION_13_14, MIGRATION_14_15,
        MIGRATION_15_16, MIGRATION_16_17, MIGRATION_17_18, MIGRATION_18_19, MIGRATION_19_20,
        MIGRATION_20_21, MIGRATION_21_22, MIGRATION_22_23, MIGRATION_23_24,
        MIGRATION_24_25, MIGRATION_25_26, MIGRATION_26_27, MIGRATION_27_28,
    )
}
