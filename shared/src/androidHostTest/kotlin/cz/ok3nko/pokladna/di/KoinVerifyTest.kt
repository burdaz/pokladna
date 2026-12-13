package cz.ok3nko.pokladna.di

import android.content.Context
import co.touchlab.kermit.Logger
import cz.ok3nko.pokladna.SestaveniInfo
import cz.ok3nko.pokladna.core.log.Logovani
import org.koin.core.annotation.KoinExperimentalAPI
import org.koin.dsl.module
import org.koin.test.verify.verify
import kotlin.test.Test

class KoinVerifyTest {

    /** Statická kontrola grafu; typy z platformního modulu (startPokladnaDi) jako extraTypes. */
    @OptIn(KoinExperimentalAPI::class)
    @Test
    fun pokladnaModulyJsouUplne() {
        module { includes(pokladnaModuly) }.verify(
            extraTypes = listOf(SestaveniInfo::class, Context::class, Logovani::class, Logger::class),
        )
    }
}
