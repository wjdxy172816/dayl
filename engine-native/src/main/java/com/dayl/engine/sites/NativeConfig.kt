package com.dayl.engine.sites

object NativeConfig {
    const val SAFARI_UA = "Mozilla/5.0 (Macintosh; Intel Mac OS X 15_7_3) " +
        "AppleWebKit/605.1.15 (KHTML, like Gecko) Version/26.0 Safari/605.1.15"

    const val CHROME_UA = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) " +
        "AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

    // YouTube visionOS 指纹；平台更新后可能失效，集中放这里方便替换
    const val YT_CLIENT_NAME = "VISIONOS"
    const val YT_CLIENT_VERSION = "1.02"
    const val YT_CLIENT_ID = "101"
    const val YT_DEVICE_MAKE = "Apple"
    const val YT_DEVICE_MODEL = "RealityDevice17,1"
    const val YT_OS_NAME = "visionOS"
    const val YT_OS_VERSION = "26.5.23O471"
}