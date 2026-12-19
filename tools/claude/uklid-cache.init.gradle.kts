// Kratší životnost build cache a logů démonů v ~/.gradle (výchozí 7 a 14 dní bez použití; docs/11).
// Načítá jen tools/claude/gradle.sh přes --init-script. Nedávat do ~/.gradle/init.d: build-release.sh to odmítne.
beforeSettings {
    caches {
        buildCache.setRemoveUnusedEntriesAfterDays(2)
        daemonLogs.setRemoveUnusedEntriesAfterDays(2)
    }
}
