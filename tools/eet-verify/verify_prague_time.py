"""Doslovný přepis PragueTime.kt do Pythonu a porovnání s IANA tz Europe/Prague (zoneinfo).
Spuštění: .venv/bin/python tools/eet-verify/verify_prague_time.py"""
import datetime, random
from zoneinfo import ZoneInfo

def fdiv(a, b): return a // b  # Python // je floor (stejně jako floorDiv v Kotlinu)
def tdiv(a, b):  # celočíselné dělení s ořezem k nule (Kotlin Long /)
    q = abs(a) // abs(b); return q if (a >= 0) == (b >= 0) else -q

def civil_from_days(days):
    z = days + 719468
    era = tdiv(z if z >= 0 else z - 146096, 146097)
    doe = z - era * 146097
    yoe = tdiv(doe - tdiv(doe, 1460) + tdiv(doe, 36524) - tdiv(doe, 146096), 365)
    y = yoe + era * 400
    doy = doe - (365 * yoe + tdiv(yoe, 4) - tdiv(yoe, 100))
    mp = tdiv(5 * doy + 2, 153)
    d = doy - tdiv(153 * mp + 2, 5) + 1
    m = mp + 3 if mp < 10 else mp - 9
    if m <= 2: y += 1
    return y, m, d

def days_from_civil(year, month, day):
    y = year - 1 if month <= 2 else year
    era = tdiv(y if y >= 0 else y - 399, 400)
    yoe = y - era * 400
    mp = month - 3 if month > 2 else month + 9
    doy = tdiv(153 * mp + 2, 5) + day - 1
    doe = yoe * 365 + tdiv(yoe, 4) - tdiv(yoe, 100) + doy
    return era * 146097 + doe - 719468

def last_sunday(year, month):
    last = days_from_civil(year, month, 31)
    return last - ((last + 4) % 7)

def offset(epoch):
    year = civil_from_days(fdiv(epoch, 86400))[0]
    start = last_sunday(year, 3) * 86400 + 3600
    end = last_sunday(year, 10) * 86400 + 3600
    return 7200 if start <= epoch < end else 3600

def fmt(epoch):
    off = offset(epoch); local = epoch + off
    days = fdiv(local, 86400); sod = local - days * 86400
    y, m, d = civil_from_days(days)
    return f"{y:04d}-{m:02d}-{d:02d}T{sod//3600:02d}:{sod//60%60:02d}:{sod%60:02d}" + ("+02:00" if off == 7200 else "+01:00")

tz = ZoneInfo("Europe/Prague")
def ref(epoch): return datetime.datetime.fromtimestamp(epoch, tz).isoformat()

samples = [random.randint(946684800, 2524608000) for _ in range(200000)]  # 2000–2050
for y in range(2000, 2051):  # hrany přechodů
    for mth in (3, 10):
        t = last_sunday(y, mth) * 86400 + 3600
        samples += [t - 1, t, t + 1]
bad = [e for e in samples if fmt(e) != ref(e)]
print("vzorků:", len(samples), "rozdílů:", len(bad), bad[:5])
for e in (1799465128, 1812597928, 1806195600, 1824944400):
    print(e, fmt(e), ref(e))

# E8 (docs/24 kap. 6.1): PragueTime.rok – doslovný přepis, stejná cesta jako fmt
def rok(epoch):
    return civil_from_days(fdiv(epoch + offset(epoch), 86400))[0]

def ref_rok(epoch): return datetime.datetime.fromtimestamp(epoch, tz).year

rok_vzorky = list(samples)
for y in range(2026, 2100):  # silvestr SEČ: 31. 12. 22:59:59 a 23:00:00 UTC
    t = days_from_civil(y + 1, 1, 1) * 86400 - 3600
    rok_vzorky += [t - 1, t, t + 1]
    for mth in (3, 10):
        t = last_sunday(y, mth) * 86400 + 3600
        rok_vzorky += [t - 1, t, t + 1]
spatne_rok = [e for e in rok_vzorky if rok(e) != ref_rok(e) or rok(e) != int(fmt(e)[:4])]
print("rok – vzorků:", len(rok_vzorky), "rozdílů:", len(spatne_rok), spatne_rok[:5])
for e in (1798757999, 1798758000, 4102441199, 4102441200):
    print(e, rok(e), ref_rok(e))
if bad or spatne_rok:
    raise SystemExit(1)
