package cz.ok3nko.pokladna.core.uctenka

/** Kontrakt portu nad fake v paměti (stejnou sadu spustí docs/35 nad DB). */
class FakeEvidenceUctenekKontraktTest : EvidenceUctenekKontrakt() {
    override suspend fun priprava(): PripravaUctenek = FakeEvidenceUctenek()
}
