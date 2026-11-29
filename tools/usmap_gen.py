"""Generate UsMapData.java from Natural Earth 1:50m admin-1 boundaries.

Natural Earth is public domain (naturalearthdata.com). This script keeps the
48 contiguous states plus DC, simplifies each ring with Douglas-Peucker in
degrees, drops specks, quantises to 0.02 deg and writes a Java table.
Run:  python tools/usmap_gen.py <ne_50m_admin_1_states_provinces.geojson> src/UsMapData.java
"""
import json, math, sys

SKIP = {"AK", "HI", "PR", "AS", "GU", "MP", "VI", "UM"}
UNITS = 50          # coordinate unit = 1/50 degree = 0.02 deg (~2 km)
TOL = 0.02          # Douglas-Peucker tolerance in degrees
MIN_AREA = 0.008     # drop rings smaller than this (square degrees)


def ring_area(pts):
    a = 0.0
    for i in range(len(pts) - 1):
        x1, y1 = pts[i]
        x2, y2 = pts[i + 1]
        a += x1 * y2 - x2 * y1
    return abs(a) / 2.0


def dp(pts, tol):
    """Douglas-Peucker on an open polyline (list of (lon, lat))."""
    if len(pts) < 3:
        return pts
    keep = [False] * len(pts)
    keep[0] = keep[-1] = True
    stack = [(0, len(pts) - 1)]
    while stack:
        i, j = stack.pop()
        if j <= i + 1:
            continue
        x1, y1 = pts[i]
        x2, y2 = pts[j]
        dx, dy = x2 - x1, y2 - y1
        norm = math.hypot(dx, dy)
        best, bestd = -1, -1.0
        for k in range(i + 1, j):
            px, py = pts[k]
            if norm == 0:
                d = math.hypot(px - x1, py - y1)
            else:
                d = abs(dy * px - dx * py + x2 * y1 - y2 * x1) / norm
            if d > bestd:
                best, bestd = k, d
        if bestd > tol:
            keep[best] = True
            stack.append((i, best))
            stack.append((best, j))
    return [p for p, k in zip(pts, keep) if k]


def rings_of(geom):
    if geom["type"] == "Polygon":
        return [geom["coordinates"][0]]          # outer ring only
    out = []
    for poly in geom["coordinates"]:
        out.append(poly[0])
    return out


def main(src, dst):
    d = json.load(open(src, encoding="utf-8"))
    states = []
    total_raw = total_kept = 0
    for f in d["features"]:
        p = f["properties"]
        if p.get("adm0_a3") != "USA":
            continue
        code = (p.get("postal") or "").strip()
        name = p.get("name") or code
        if code in SKIP or not code:
            continue
        rings = []
        for ring in rings_of(f["geometry"]):
            total_raw += len(ring)
            if ring_area(ring) < MIN_AREA:
                continue
            simp = dp(ring, TOL)
            if len(simp) < 4:
                continue
            rings.append(simp)
            total_kept += len(simp)
        if rings:
            states.append((code, name, rings))
    states.sort(key=lambda s: s[0])

    lines = []
    lines.append("/*")
    lines.append(" * Generated file - do not edit by hand.")
    lines.append(" *")
    lines.append(" * Simplified outlines of the 48 contiguous US states plus DC, derived from")
    lines.append(" * Natural Earth 1:50m 'admin 1 - states and provinces' (naturalearthdata.com),")
    lines.append(" * which is in the public domain. Rings were simplified with Douglas-Peucker")
    lines.append(" * (0.02 deg) and quantised to 1/50 degree, ~2 km, about a third of a pixel on a")
    lines.append(" * 900 px map. Alaska, Hawaii and the territories are omitted by design: the map")
    lines.append(" * covers the contiguous states only.")
    lines.append(" *")
    lines.append(" * Regenerate with tools/usmap_gen.py (Python 3, standard library only).")
    lines.append(" */")
    lines.append("final class UsMapData {")
    lines.append("")
    lines.append("    /** Coordinates are stored in 1/50 degree units, longitude first. */")
    lines.append("    static final int UNITS_PER_DEGREE = %d;" % UNITS)
    lines.append("")
    lines.append("    static final class State {")
    lines.append("        final String code, name;")
    lines.append("        final short[][] rings;   // each ring: lon, lat, lon, lat, ... closed")
    lines.append("")
    lines.append("        State(String code, String name, short[][] rings) {")
    lines.append("            this.code = code; this.name = name; this.rings = rings;")
    lines.append("        }")
    lines.append("    }")
    lines.append("")
    lines.append("    static final State[] STATES = {")
    for code, name, rings in states:
        lines.append('        new State("%s", "%s", new short[][] {' % (code, name.replace('"', '\\"')))
        for ring in rings:
            vals = []
            for lon, lat in ring:
                vals.append(str(int(round(lon * UNITS))))
                vals.append(str(int(round(lat * UNITS))))
            body = ", ".join(vals)
            # wrap at ~92 chars
            out, cur = [], "                "
            for tok in body.split(", "):
                if len(cur) + len(tok) + 2 > 96:
                    out.append(cur.rstrip())
                    cur = "                "
                cur += tok + ", "
            out.append(cur.rstrip().rstrip(","))
            lines.append("            {")
            lines.extend(out)
            lines.append("            },")
        lines.append("        }),")
    lines.append("    };")
    lines.append("}")
    open(dst, "w", encoding="utf-8", newline="\n").write("\n".join(lines) + "\n")
    pts = sum(len(r) for _, _, rs in states for r in rs)
    print("states=%d rings=%d points=%d (raw %d, kept %d)"
          % (len(states), sum(len(rs) for _, _, rs in states), pts, total_raw, total_kept))


if __name__ == "__main__":
    main(sys.argv[1], sys.argv[2])

