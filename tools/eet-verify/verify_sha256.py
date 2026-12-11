"""Kontrola Sha256.kt: konstanty K a H0 přečtené ze zdrojáku vs. definice FIPS 180-4
a doslovný přepis algoritmu (32bit aritmetika) vs. hashlib.
Spuštění: .venv/bin/python tools/eet-verify/verify_sha256.py eet/src/commonMain/kotlin/cz/ok3nko/eet/crypto/Sha256.kt"""
import sys, re, hashlib, os
src = open(sys.argv[1]).read()
def arr(name):
    m = re.search(rf"val {name} = longArrayOf\((.*?)\)", src, re.S)
    return [int(x, 16) for x in re.findall(r"0x([0-9a-fA-F]+)", m.group(1))]
K, H0 = arr("K"), arr("H0")
primes = [p for p in range(2, 400) if all(p % q for q in range(2, int(p ** .5) + 1))]
def frac_root(p, r):
    # celočíselně přesně: floor(frac(p^(1/r)) * 2^32)
    lo, hi = 0, 1 << 64
    target = p << (32 * r)
    x = int(round(p ** (1 / r) * (1 << 32)))
    while (x + 1) ** r <= target: x += 1
    while x ** r > target: x -= 1
    return x & 0xffffffff
assert K == [frac_root(p, 3) for p in primes[:64]], "K nesouhlasí"
assert H0 == [frac_root(p, 2) for p in primes[:8]], "H0 nesouhlasí"
M = 0xffffffff
rotr = lambda x, n: ((x >> n) | (x << (32 - n))) & M
def digest(msg):
    bitlen = len(msg) * 8
    plen = ((len(msg) + 9 + 63) // 64) * 64
    p = bytearray(plen); p[:len(msg)] = msg; p[len(msg)] = 0x80
    for i in range(8): p[plen - 1 - i] = (bitlen >> (8 * i)) & 0xff
    h = H0[:]; w = [0] * 64
    for b in range(plen // 64):
        base = b * 64
        for t in range(16): w[t] = int.from_bytes(p[base + 4 * t: base + 4 * t + 4], "big")
        for t in range(16, 64):
            s0 = rotr(w[t-15], 7) ^ rotr(w[t-15], 18) ^ (w[t-15] >> 3)
            s1 = rotr(w[t-2], 17) ^ rotr(w[t-2], 19) ^ (w[t-2] >> 10)
            w[t] = (w[t-16] + s0 + w[t-7] + s1) & M
        a, bb, c, d, e, f, g, hh = h
        for t in range(64):
            S1 = rotr(e, 6) ^ rotr(e, 11) ^ rotr(e, 25)
            ch = (e & f) ^ (~e & M & g)
            t1 = (hh + S1 + ch + K[t] + w[t]) & M
            S0 = rotr(a, 2) ^ rotr(a, 13) ^ rotr(a, 22)
            maj = (a & bb) ^ (a & c) ^ (bb & c)
            t2 = (S0 + maj) & M
            hh, g, f, e, d, c, bb, a = g, f, e, (d + t1) & M, c, bb, a, (t1 + t2) & M
        h = [(x + y) & M for x, y in zip(h, [a, bb, c, d, e, f, g, hh])]
    return b"".join(x.to_bytes(4, "big") for x in h)
for n in list(range(0, 200)) + [1000, 4511, 65536]:
    m = os.urandom(n)
    assert digest(m) == hashlib.sha256(m).digest(), n
print("Sha256.kt: konstanty OK, algoritmus (přepis) OK pro", 203, "délek")
