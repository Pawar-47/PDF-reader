package com.luciddocs.app

import android.app.Application
import android.content.Context
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader

class LucidApp : Application() {
    lateinit var library: LibraryStore
        private set

    override fun onCreate() {
        super.onCreate()
        System.setProperty("org.apache.poi.javax.xml.stream.XMLInputFactory", "com.fasterxml.aalto.stax.InputFactoryImpl")
        System.setProperty("org.apache.poi.javax.xml.stream.XMLOutputFactory", "com.fasterxml.aalto.stax.OutputFactoryImpl")
        System.setProperty("org.apache.poi.javax.xml.stream.XMLEventFactory", "com.fasterxml.aalto.stax.EventFactoryImpl")
        System.setProperty("org.apache.poi.ss.ignoreMissingFontSystem", "true")
        library = LibraryStore(this)
    }

    companion object {
        @Volatile
        private var pdfBoxReady = false
        private val pdfBoxLock = Any()

        @Volatile
        private var cachedFontBytes: ByteArray? = null
        private val fontLock = Any()

        fun ensurePdfBoxInitialized(context: Context) {
            if (pdfBoxReady) return
            synchronized(pdfBoxLock) {
                if (!pdfBoxReady) {
                    PDFBoxResourceLoader.init(context.applicationContext)
                    pdfBoxReady = true
                }
            }
        }

        fun lucidFontBytes(context: Context): ByteArray {
            cachedFontBytes?.let { return it }
            return synchronized(fontLock) {
                cachedFontBytes ?: context.applicationContext.assets
                    .open("fonts/LucidSans.ttf")
                    .use { it.readBytes() }
                    .also { cachedFontBytes = it }
            }
        }
    }
}
