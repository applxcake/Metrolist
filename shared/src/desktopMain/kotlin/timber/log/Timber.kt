package timber.log

object Timber {
    fun e(
        t: Throwable,
        message: String,
    ) {
        System.err.println("$message: ${t.message}")
        t.printStackTrace()
    }
}
