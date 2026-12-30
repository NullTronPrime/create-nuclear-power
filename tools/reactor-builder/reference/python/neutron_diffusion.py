from dataclasses import dataclass, field
from pathlib import Path
from typing import Dict, List, Tuple
import math
import numpy as np
from scipy.sparse import csr_matrix, diags
from scipy.sparse.linalg import spsolve

@dataclass
class Material:
    d1: float
    d2: float
    a1: float
    a2: float
    nf1: float
    nf2: float
    s12: float

    df: Dict[str, float] = field(default_factory=dict)

@dataclass
class Mesh:
    nx: int
    ny: int
    nz: int
    dx: float
    dy: float
    dz: float

    mat: np.ndarray
    materials: List[Material]

def _outside(mat, i, j, k, nx, ny, nz):
    if i < 0 or j < 0 or k < 0 or i >= nx or j >= ny or k >= nz:
        return True
    return mat[i, j, k] == 0

def _assemble(mesh: Mesh, Bz2: float = 0.0, vacuum="vacuum"):
    nx, ny, nz = mesh.nx, mesh.ny, mesh.nz
    n = nx * ny * nz
    ndof = 2 * n
    rows: List[int] = []
    cols: List[int] = []
    vals: List[float] = []
    b_rows: List[int] = []
    b_cols: List[int] = []
    b_vals: List[float] = []

    def idx(i, j, k):
        return i + nx * (j + ny * k)

    def add(r, c, v):
        if v != 0.0:
            rows.append(r)
            cols.append(c)
            vals.append(v)

    for k in range(nz):
        for j in range(ny):
            for i in range(nx):
                p = idx(i, j, k)
                mid = mesh.mat[i, j, k]
                if mid == 0:

                    add(p, p, 1.0)
                    add(p + n, p + n, 1.0)
                    continue
                m = mesh.materials[mid]
                a1 = m.a1 + Bz2 * m.d1
                a2 = m.a2 + Bz2 * m.d2

                add(p, p, a1 + m.s12)
                add(p + n, p + n, a2)

                add(p + n, p, -m.s12)

                if m.nf1:
                    b_rows.append(p); b_cols.append(p); b_vals.append(m.nf1)
                if m.nf2:
                    b_rows.append(p); b_cols.append(p + n); b_vals.append(m.nf2)

                faces = [
                    (1, 0, 0, mesh.dx),
                    (-1, 0, 0, mesh.dx),
                    (0, 1, 0, mesh.dy),
                    (0, -1, 0, mesh.dy),
                ]
                if nz > 1:
                    faces += [(0, 0, 1, mesh.dz), (0, 0, -1, mesh.dz)]
                for di, dj, dk, h in faces:
                    ii, jj, kk = i + di, j + dj, k + dk

                    if (i == 0 and di == -1) or (j == 0 and dj == -1) or (
                        k == 0 and dk == -1
                    ):
                        continue
                    out = _outside(mesh.mat, ii, jj, kk, nx, ny, nz)
                    if out:

                        d1 = 2.1312873 * m.d1
                        d2 = 2.1312873 * m.d2
                        add(p, p, m.d1 / (h * (h / 2.0 + d1)))
                        add(p + n, p + n, m.d2 / (h * (h / 2.0 + d2)))
                        continue
                    q = idx(ii, jj, kk)
                    m2 = mesh.materials[mesh.mat[ii, jj, kk]]
                    D1_face = 0.5 * (m.d1 + m2.d1)
                    D2_face = 0.5 * (m.d2 + m2.d2)

                    coeff1 = D1_face / (h * h)
                    coeff2 = D2_face / (h * h)
                    add(p, q, -coeff1)
                    add(p, p, coeff1)
                    add(p + n, q + n, -coeff2)
                    add(p + n, p + n, coeff2)

    A = csr_matrix((vals, (rows, cols)), shape=(ndof, ndof))
    B = csr_matrix((b_vals, (b_rows, b_cols)), shape=(ndof, ndof))
    return A, B

def _assemble_groups(mesh: Mesh, Bz2: float = 0.0):
    nx, ny, nz = mesh.nx, mesh.ny, mesh.nz
    n = nx * ny * nz
    rows1, cols1, vals1 = [], [], []
    rows2, cols2, vals2 = [], [], []
    f1 = np.zeros(n)
    f2 = np.zeros(n)
    s12 = np.zeros(n)

    def idx(i, j, k):
        return i + nx * (j + ny * k)

    def add(r,c,v):
        if v != 0.0:
            rows1.append(r); cols1.append(c); vals1.append(v)

    def add2(r,c,v):
        if v != 0.0:
            rows2.append(r); cols2.append(c); vals2.append(v)

    for k in range(nz):
        for j in range(ny):
            for i in range(nx):
                p = idx(i, j, k)
                mid = mesh.mat[i, j, k]
                if mid == 0:
                    add(p, p, 1.0)
                    add2(p, p, 1.0)
                    continue
                m = mesh.materials[mid]
                a1 = m.a1 + Bz2 * m.d1
                a2 = m.a2 + Bz2 * m.d2
                add(p, p, a1 + m.s12)
                add2(p, p, a2)
                f1[p] = m.nf1
                f2[p] = m.nf2
                s12[p] = m.s12
                faces = [(1,0,0,mesh.dx),(-1,0,0,mesh.dx),
                         (0,1,0,mesh.dy),(0,-1,0,mesh.dy)]
                if nz > 1:
                    faces += [(0,0,1,mesh.dz),(0,0,-1,mesh.dz)]
                for di,dj,dk,h in faces:
                    if (i == 0 and di == -1) or (j == 0 and dj == -1) or (
                        k == 0 and dk == -1):
                        continue
                    ii,jj,kk = i+di, j+dj, k+dk
                    if _outside(mesh.mat, ii, jj, kk, nx, ny, nz):

                        d1 = 2.1312873 * m.d1
                        d2 = 2.1312873 * m.d2
                        add(p, p, m.d1 / (h * (h/2.0 + d1)))
                        add2(p, p, m.d2 / (h * (h/2.0 + d2)))
                        continue
                    q = idx(ii, jj, kk)
                    m2 = mesh.materials[mesh.mat[ii, jj, kk]]
                    D1f = 0.5 * (m.d1 + m2.d1)
                    D2f = 0.5 * (m.d2 + m2.d2)
                    c1 = D1f / (h*h)
                    c2 = D2f / (h*h)
                    add(p, q, -c1); add(p, p, c1)
                    add2(p, q, -c2); add2(p, p, c2)
    A1 = csr_matrix((vals1,(rows1,cols1)), shape=(n,n))
    A2 = csr_matrix((vals2,(rows2,cols2)), shape=(n,n))
    return A1, A2, diags(f1), diags(f2), diags(s12)

def pcg(A, b, x0=None, tol=1e-10, maxiter=2000, jacobi=True):
    n = A.shape[0]
    x = np.zeros(n) if x0 is None else np.array(x0, dtype=float, copy=True)
    r = b - A @ x
    if jacobi:
        diag = A.diagonal()
        invdiag = np.where(np.abs(diag) > 0, 1.0/diag, 1.0)
    else:
        invdiag = np.ones(n)
    z = invdiag * r
    p = z.copy()
    rz = float(r @ z)
    bnorm = max(np.linalg.norm(b), 1.0)
    for it in range(maxiter):
        Ap = A @ p
        denom = float(p @ Ap)
        if denom <= 0:
            break
        alpha = rz / denom
        x += alpha * p
        r -= alpha * Ap
        if np.linalg.norm(r) < tol * bnorm:
            return x, it+1, True
        z = invdiag * r
        rz_new = float(r @ z)
        beta = rz_new / rz if rz != 0 else 0.0
        p = z + beta * p
        rz = rz_new
    return x, maxiter, False

def solve_k_pcg(mesh: Mesh, Bz2: float = 0.0, max_iter: int = 200,
                tol: float = 1e-10, verbose: bool = False):
    A1, A2, F1, F2, S12 = _assemble_groups(mesh, Bz2)
    n = mesh.nx * mesh.ny * mesh.nz
    phi1 = np.ones(n)
    phi2 = np.ones(n)
    k = 1.0
    total_cg = 0
    for it in range(max_iter):
        q = F1 @ phi1 + F2 @ phi2
        if k <= 1e-15:
            return 0.0, np.concatenate([phi1, phi2]), total_cg
        phi1_new, n1, _ = pcg(A1, q / k, phi1, tol=tol)
        phi2_new, n2, _ = pcg(A2, S12 @ phi1_new, phi2, tol=tol)
        total_cg += n1 + n2
        prod_old = float(q.sum())
        prod_new = float((F1 @ phi1_new + F2 @ phi2_new).sum())
        k_new = k * prod_new / max(prod_old, 1e-300)

        norm = max(float((F1 @ phi1_new + F2 @ phi2_new).sum()), 1e-300)
        phi1_new /= norm
        phi2_new /= norm
        dk = abs(k_new - k)
        if verbose:
            print(f"  iter {it+1:3d} k={k_new:.9f} dk={dk:.3e} "
                  f"cg=({n1},{n2})")
        phi1, phi2, k = phi1_new, phi2_new, k_new
        if dk < tol:
            break

    return k, np.concatenate([phi1, phi2]), total_cg

def solve_k_direct(mesh: Mesh, Bz2: float = 0.0, max_iter: int = 200,
                   tol: float = 1e-10, verbose: bool = False):
    A, B = _assemble(mesh, Bz2)
    ndof = A.shape[0]
    phi = np.ones(ndof)
    k = 1.0
    for it in range(max_iter):
        rhs = B @ phi / k
        new_phi = spsolve(A, rhs)

        prod_old = float((B @ phi).sum())
        prod_new = float((B @ new_phi).sum())
        knew = k * prod_new / prod_old
        new_phi /= np.linalg.norm(new_phi)
        dk = abs(knew - k)
        if verbose:
            print(f"  iter {it+1:3d} k={knew:.9f} dk={dk:.3e}")
        phi, k = new_phi, knew
        if dk < tol:
            break
    return k, phi

def load_iaea_2d(path: str):
    import tomllib
    with open(path, "rb") as f:
        cfg = tomllib.load(f)
    mats = [None]
    for key in sorted(cfg["material"]):
        if key == "total" or key == "Bz_sqr":
            continue
        d = cfg["material"][key]
        mats.append(Material(d["d1"], d["d2"], d["a1"], d["a2"],
                             d["nf1"], d["nf2"], d["s12"]))
    n = cfg["geometry"]["geo_num_x"]
    content = np.fromstring(cfg["geometry"]["content"], dtype=int, sep="\n").reshape(
        cfg["geometry"]["geo_num_x"], cfg["geometry"]["geo_num_y"])

    dx = cfg["geometry"]["geo_length_x"]
    dy = cfg["geometry"]["geo_length_y"]

    mesh = Mesh(n, n, 1, dx, dy, 1.0, content[:, :, None], mats)
    return mesh, cfg.get("material", {}).get("Bz_sqr", 0.0), cfg["solution"]["k_eff"]

def build_game_mesh(enrichment_by_layer=None, control_insertion=0.0,
                    boron_ppm=0.0, control_vol_frac=0.01, reflector=False):
    if enrichment_by_layer is None:
        enrichment_by_layer = [0.04] * 5
    if len(enrichment_by_layer) != 5:
        raise ValueError("enrichment_by_layer must have five entries")
    layout = [
        ["F", "W", "W", "W", "F"],
        ["W", "W", "C", "W", "W"],
        ["W", "C", "F", "C", "W"],
        ["W", "W", "C", "W", "W"],
        ["F", "W", "W", "W", "F"],
    ]

    mats = [None]
    fuel_index = {}
    for iz, x in enumerate(enrichment_by_layer):

        a2 = 0.010 + 0.070 * (x / 0.04)
        nf2 = 0.135 * (x / 0.04)
        mats.append(Material(1.5, 0.4, 0.010, a2, 0.0, nf2, 0.02))
        fuel_index[iz] = len(mats) - 1

    water_a1 = 0.0003685
    water_a2 = 0.010 + 0.0426 * (boron_ppm / 1000.0)
    mats.append(Material(2.0, 0.3, water_a1, water_a2, 0.0, 0.0, 0.04))
    water = len(mats) - 1

    control_a1 = water_a1 + control_vol_frac * 0.0488
    control_a2 = water_a2 + control_vol_frac * 11.3
    mats.append(Material(2.0, 0.3, control_a1, control_a2, 0.0, 0.0, 0.04))
    control = len(mats) - 1
    n = 5
    nz = 5
    core = np.zeros((n, n, nz), dtype=int)
    inserted_layers = int(round(control_insertion * nz))
    for k in range(nz):
        for j in range(n):
            for i in range(n):
                c = layout[j][i]
                if c == "F":
                    core[i, j, k] = fuel_index[k]
                elif c == "C":
                    if k >= nz - inserted_layers:
                        core[i, j, k] = control
                    else:
                        core[i, j, k] = water
                else:
                    core[i, j, k] = water
    if reflector:

        core2 = np.full((n + 2, n + 2, nz), water, dtype=int)
        core2[1:-1, 1:-1, :] = core
        core = core2
        n += 2
    return Mesh(n, n, nz, 20.0, 20.0, 20.0, core, mats)

def refine_mesh(mesh: Mesh, refine: int = 2):
    if refine < 1:
        raise ValueError("refine must be >= 1")
    if refine == 1:
        return mesh
    nx, ny, nz = mesh.nx, mesh.ny, mesh.nz
    mat = np.repeat(np.repeat(np.repeat(mesh.mat, refine, axis=0),
                              refine, axis=1), refine, axis=2)
    return Mesh(nx*refine, ny*refine, nz*refine,
                mesh.dx/refine, mesh.dy/refine, mesh.dz/refine,
                mat, mesh.materials)

def build_pattern_mesh(rows, height: int, materials,
                       reflector: int = 1, refine: int = 2,
                       layer_rows=None):
    if layer_rows is None:
        layer_rows = [rows] * height
    n = len(layer_rows[0])
    if len(layer_rows) != height:
        raise ValueError("layer_rows must contain height layers")
    if any(len(r) != n for layer in layer_rows for r in layer):
        raise ValueError("all rows must be the same length")
    index = {"A": 1, "B": 2, "R": 3, "W": 4, "C": 5, "X": 5, "E": 0}

    ncore = n + 2 * reflector
    nz = height + 2 * reflector
    mat = np.full((ncore, ncore, nz), index["W"], dtype=int)
    for k in range(height):
        for j in range(n):
            for i in range(n):
                mat[i+reflector, j+reflector, k+reflector] = index[
                    layer_rows[k][j][i]
                ]
    mesh = Mesh(ncore, ncore, nz, 20.0, 20.0, 20.0, mat, materials)
    return refine_mesh(mesh, refine)

if __name__ == "__main__":
    cfg_path = Path(__file__).with_name("iaea_pwr_2d.toml")
    mesh, Bz2, ref = load_iaea_2d(str(cfg_path))
    k, phi, cg = solve_k_pcg(mesh, Bz2, verbose=False)
    print(f"IAEA-2D k_eff = {k:.9f}; reference = {ref:.9f}; diff = {k-ref:+.3e}; "
          f"PCG iterations={cg}")
    print()
    for control in (0.0, 1.0):
        gm = build_game_mesh([0.04] * 5, control_insertion=control,
                             boron_ppm=0.0, control_vol_frac=0.01,
                             reflector=False)
        gk, gphi, gcg = solve_k_pcg(gm, 0.0, max_iter=200, tol=1e-9)
        print(f"5x5x5 game, 4% fuel, control insertion={control:.0f}: "
              f"k_eff={gk:.9f}; PCG iterations={gcg}")
    for x in (0.05, 0.10, 0.20):
        gm = build_game_mesh([x] * 5, control_insertion=1.0,
                             boron_ppm=0.0, control_vol_frac=0.01,
                             reflector=False)
        gk, _, gcg = solve_k_pcg(gm, 0.0, max_iter=100, tol=1e-7)
        print(f"5x5x5 game, {100*x:.0f}% fuel, full control: k_eff={gk:.9f}")
