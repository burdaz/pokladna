package cz.ok3nko.pokladna.core.platform

/** Trezor iOS pro `shared` (do „iOS release“ náhrada [NepodporovanyTrezor]; PRODUKCE se s ním neotevře). */
fun zarizeniTrezor(): ZarizeniTrezor = NepodporovanyTrezor
