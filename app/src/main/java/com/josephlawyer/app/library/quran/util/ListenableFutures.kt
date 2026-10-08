package com.josephlawyer.app.library.quran.util

import com.google.common.util.concurrent.ListenableFuture
import java.util.concurrent.Executor
import java.util.concurrent.TimeUnit

/**
 * بدائل خفيفة لـ Guava Futures/MoreExecutors — يكفي ListenableFuture فقط (إصلاح 9.5).
 */
object ListenableFutures {

    /** منفّذ يعمل على نفس الخيط فورًا (بديل MoreExecutors.directExecutor). */
    val directExecutor: Executor = Executor { command -> command.run() }

    /** ListenableFuture مكتمل فورًا بالقيمة المعطاة (بديل Futures.immediateFuture). */
    fun <T> immediate(value: T): ListenableFuture<T> = object : ListenableFuture<T> {
        override fun addListener(listener: Runnable, executor: Executor) {
            executor.execute(listener)
        }
        override fun cancel(mayInterruptIfRunning: Boolean): Boolean = false
        override fun isCancelled(): Boolean = false
        override fun isDone(): Boolean = true
        override fun get(): T = value
        override fun get(timeout: Long, unit: TimeUnit): T = value
    }
}
