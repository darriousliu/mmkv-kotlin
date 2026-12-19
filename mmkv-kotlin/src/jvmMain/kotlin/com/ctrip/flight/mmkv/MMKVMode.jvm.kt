package com.ctrip.flight.mmkv

actual enum class MMKVMode {
    SINGLE_PROCESS {
        override val rawValue = 1
    },
    MULTI_PROCESS {
        override val rawValue = 2
    },
    READ_ONLY {
        override val rawValue = 1 shl 5
    };

    abstract val rawValue: Int
}