package cz.ok3nko.pokladna.core.db

import java.io.File
import java.nio.channels.FileChannel
import java.nio.file.StandardOpenOption
import java.sql.Connection
import java.sql.DriverManager
import java.util.Properties

/**
 * Čtení jen pro čtení přes JDBC (xerial): `open_mode` = `SQLITE_OPEN_READONLY` (= `SQLiteConfig.setReadOnly`,
 * `SQLiteConfig` je jen v runtime scope), bez pragmat a správy schématu.
 */
internal class CteciSpojeniJdbc(cesta: String) : CteciSpojeni {
    private val c: Connection = DriverManager.getConnection(
        "jdbc:sqlite:$cesta",
        Properties().apply {
            put("open_mode", "1")
        },
    )

    override fun dotaz(sql: String): List<List<String?>> = c.createStatement().use { st ->
        st.executeQuery(sql).use { rs ->
            val n = rs.metaData.columnCount
            buildList { while (rs.next()) add((1..n).map { rs.getString(it) }) }
        }
    }

    override fun close() = c.close()
}

/** JVM: fsync adresáře přes `FileChannel.force` (Linux i macOS otevřou adresář `O_RDONLY`). */
internal fun fsyncAdresareJvm(adresar: File) {
    FileChannel.open(adresar.toPath(), StandardOpenOption.READ).use { it.force(true) }
}
