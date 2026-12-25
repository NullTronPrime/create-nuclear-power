from pathlib import Path
import itertools
import math
import time
import sys

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parent))
import neutron_diffusion as nd

def materials():
    return {
        0: None,
        1: nd.Material(1.5, 0.4, 0.010, 0.080, 0.0, 0.135, 0.02),
        2: nd.Material(1.5, 0.4, 0.010, 0.085, 0.0, 0.135, 0.02),
        3: nd.Material(1.5, 0.4, 0.010, 0.130, 0.0, 0.135, 0.02),
        4: nd.Material(2.0, 0.3, 0.0, 0.010, 0.0, 0.0, 0.04),

        5: nd.Material(2.0, 0.3, 0.0, 0.055, 0.0, 0.0, 0.04),
    }

def circle_rows(n):
    rows = []
    c = n // 2
    for j in range(n):
        row = []
        for i in range(n):
            r = math.hypot(i - c, j - c)
            if r > 0.5 * n:
                row.append("W")
            elif r > 0.5 * n - 1.3:
                row.append("A")
            else:
                row.append("B")
        rows.append("".join(row))
    return rows

def d4_orbits(n):
    seen = {}
    orbits = []
    for j in range(n):
        for i in range(n):
            if (i, j) in seen:
                continue
            pts = set()
            for r in range(4):
                x, y = i, j
                for _ in range(r):
                    x, y = y, n - 1 - x
                pts.add((x, y))
                pts.add((n - 1 - x, y))
                pts.add((x, n - 1 - y))
                pts.add((n - 1 - x, n - 1 - y))
            oid = len(orbits)
            orbits.append(sorted(pts))
            for p in pts:
                seen[p] = oid
    return orbits

def rows_from_orbit_values(n, values, orbits):
    grid = [["?"] * n for _ in range(n)]
    for value, pts in zip(values, orbits):
        for i, j in pts:
            grid[j][i] = value
    return ["".join(r) for r in grid]

def evaluate(rows, height=8, reflector=1, refine=1):
    mesh = nd.build_pattern_mesh(rows, height, materials(),
                                 reflector=reflector, refine=refine)
    k, phi, _ = nd.solve_k_pcg(mesh, 0.0, max_iter=35, tol=1e-6)
    return k

def search_5x5_all_types(limit=0.005, refine=1):
    n = 5
    orbits = d4_orbits(n)
    results = []
    t0 = time.time()
    for idx, values in enumerate(itertools.product("ABRW", repeat=len(orbits))):
        rows = rows_from_orbit_values(n, values, orbits)
        k = evaluate(rows, height=8, reflector=1, refine=refine)
        if abs(k - 1.0) <= limit:
            results.append((abs(k - 1.0), k, rows))
            if len(results) <= 20:
                print(f"hit {len(results)} k={k:.6f} {rows}")
        if idx % 512 == 0:
            print(f"  scanned {idx+1}/4096 elapsed {time.time()-t0:.1f}s", flush=True)
    results.sort(key=lambda x: x[0])
    print(f"5x5 all D4 patterns: {len(results)} hits within {limit}")
    for d, k, rows in results[:30]:
        print(f"  k={k:.9f} d={d:.2e} {'/'.join(rows)}")
    return results

def search_control_on_normal(n, base_rows, limit=0.005, max_patterns=None):
    orbits = d4_orbits(n)
    base = [list(r) for r in base_rows]

    options = []
    for pts in orbits:
        vals = {base[j][i] for i, j in pts}
        if vals == {"B"}:
            options.append(pts)
    print(f"{n}x{n}: {len(options)} normal-fuel orbits, "
          f"2^{len(options)} control patterns")
    if max_patterns is not None and 2 ** len(options) > max_patterns:
        print("  skipped: too many for exhaustive control subset search")
        return []
    results = []
    for bits in itertools.product("BR", repeat=len(options)):
        rows = [r[:] for r in base]
        for val, pts in zip(bits, options):
            for i, j in pts:
                rows[j][i] = val
        rows = ["".join(r) for r in rows]
        k = evaluate(rows, height=8, reflector=1, refine=1)
        if abs(k - 1.0) <= limit:
            results.append((abs(k - 1.0), k, rows))
    results.sort(key=lambda x: x[0])
    print(f"  {len(results)} hits; best {results[0][1] if results else None}")
    return results

def main():
    print("circle 13 pattern (matches the builder image):")
    for r in circle_rows(13):
        print(" ", r)
    print()
    print("base criticality (coarse, 20 cm blocks):")
    for n in (5, 7, 9, 11, 13):
        rows = circle_rows(n)
        k = evaluate(rows, height=8, reflector=1, refine=1)
        print(f"  {n}x{n}: k={k:.9f}")
    print()
    search_5x5_all_types()
    print()
    for n, maxp in ((7, 2048), (9, 8192), (11, 32768),
                    (13, 65536)):
        search_control_on_normal(n, circle_rows(n), max_patterns=maxp)

if __name__ == "__main__":
    main()
