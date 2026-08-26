package com.metrolist.shared.utils

public object LogBridge {
    public var sink: (
        (level: String, tag: String, message: String, throwable: Throwable?) -> Unit
    )? = null
}
