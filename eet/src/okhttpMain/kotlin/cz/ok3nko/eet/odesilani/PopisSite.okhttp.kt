package cz.ok3nko.eet.odesilani

/** OkHttp (Android, JVM): výjimky jsou `java.io`, stačí povolený seznam v [popisSite]. */
internal actual fun popisPlatformniChyby(e: Throwable): String? = null
